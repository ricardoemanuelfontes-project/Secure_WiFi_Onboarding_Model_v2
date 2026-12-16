"""
Modelo de linguagem neural pequeno como mais um adversário do detetor: quantos bits custa cada verso
a um modelo pré-treinado (Qwen2.5-0.5B, multilingue, exportado para ONNX em int8), com o que vem
antes no poema como contexto. Não conhece a app nem foi treinado com estes poemas.

    venv/bin/python -I neural.py <pasta-do-modelo> corpus <corpus.jsonl> <saida.jsonl> [--por-obra 40] [--max-versos 160]
    venv/bin/python -I neural.py <pasta-do-modelo> poemas <poemas.txt> <saida.jsonl> [--max 600]

Precisa de onnxruntime, tokenizers (<1.0) e numpy, e da pasta do modelo com model_int8.onnx e
tokenizer.json (huggingface.co/onnx-community/Qwen2.5-0.5B).

Cada linha da saída: {"h": sha256 do poema, "bits": [...], "letras": [...]}, um valor por verso (0
nas quebras de estrofe). No modo corpus escreve também <saida sem .jsonl>.corpus.jsonl com os poemas
medidos (cortados a --max-versos): o detetor corre nesse subconjunto (detetor.py --neural).
Poemas que já estão na saída não se medem outra vez.
"""
import argparse
import hashlib
import json
import os
import random
import sys
import time

import numpy as np

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from detetor import ler_corpus, ler_disfarces  # noqa: E402

PREFIXO = "Poema\n\n"
BLOCO = 512   # fichas por chamada
LOTE = 8      # poemas curtos por chamada


def chave(versos):
    return hashlib.sha256("\n".join(versos).encode("utf-8")).hexdigest()


class Modelo:
    def __init__(self, pasta, fios):
        import onnxruntime as ort
        from tokenizers import Tokenizer
        self.tok = Tokenizer.from_file(os.path.join(pasta, "tokenizer.json"))
        so = ort.SessionOptions()
        so.intra_op_num_threads = fios
        self.s = ort.InferenceSession(os.path.join(pasta, "model_int8.onnx"), so, providers=["CPUExecutionProvider"])
        self.past = [i.name for i in self.s.get_inputs() if i.name.startswith("past_key_values")]
        self.saidas = ["logits"] + [n.replace("past_key_values", "present") for n in self.past]

    def _corre(self, ids, mask, pos, past):
        feed = {"input_ids": ids, "attention_mask": mask, "position_ids": pos}
        feed.update(past)
        r = self.s.run(self.saidas, feed)
        return r[0], dict(zip(self.past, r[1:]))

    @staticmethod
    def _lse(lg):
        m = lg.max(-1, keepdims=True)
        return (m[..., 0] + np.log(np.exp(lg - m).sum(-1))).astype(np.float64)

    def _vazio(self, b):
        return {p: np.zeros((b, 2, 0, 64), np.float32) for p in self.past}

    def logp_longo(self, ids):
        """log p (nats) de cada ficha dada a anterior; a primeira fica a 0. Por blocos, com a cache."""
        out = np.zeros(len(ids))
        past = self._vazio(1)
        ultimo = None
        for ini in range(0, len(ids), BLOCO):
            parte = ids[ini:ini + BLOCO]
            n = len(parte)
            lg, past = self._corre(np.array([parte], np.int64), np.ones((1, ini + n), np.int64),
                                   np.arange(ini, ini + n, dtype=np.int64)[None], past)
            lg = lg[0]
            lse = self._lse(lg)
            if ultimo is not None:
                out[ini] = ultimo[0][parte[0]] - ultimo[1]
            out[ini + 1:ini + n] = lg[np.arange(n - 1), parte[1:]] - lse[:-1]
            ultimo = (lg[-1].astype(np.float64), lse[-1])
        return out

    def logp_lote(self, lista):
        """O mesmo para vários textos curtos (cada um com no máximo BLOCO fichas), num só lote."""
        b, L = len(lista), max(len(x) for x in lista)
        ids = np.zeros((b, L), np.int64)
        mask = np.zeros((b, L), np.int64)
        for j, x in enumerate(lista):
            ids[j, :len(x)] = x
            mask[j, :len(x)] = 1
        pos = np.tile(np.arange(L, dtype=np.int64), (b, 1))
        lg, _ = self._corre(ids, mask, pos, self._vazio(b))
        out = []
        for j, x in enumerate(lista):
            n = len(x)
            g = lg[j, :n]
            lse = self._lse(g)
            v = np.zeros(n)
            v[1:] = g[np.arange(n - 1), x[1:]] - lse[:-1]
            out.append(v)
        return out

    def preparar(self, versos):
        """Fichas do poema e, para cada ficha, o verso a que pertence (-1 = prefixo ou quebra)."""
        texto = PREFIXO
        inicio = []
        for v in versos:
            inicio.append(len(texto))
            texto += v + "\n"
        enc = self.tok.encode(texto, add_special_tokens=False)
        dono = []
        k = -1
        for a, _ in enc.offsets:
            while k + 1 < len(inicio) and a >= inicio[k + 1]:
                k += 1
            dono.append(k if k >= 0 and versos[k] else -1)
        return enc.ids, dono

    @staticmethod
    def por_verso(versos, lp, dono):
        bits = [0.0] * len(versos)
        for x, d in zip(lp, dono):
            if d >= 0:
                bits[d] -= x / np.log(2)
        return [round(b, 3) for b in bits], [len(v) + 1 if v else 0 for v in versos]

    def medir(self, poemas, escrever):
        prep = [(p, *self.preparar(p)) for p in poemas]
        curtos = sorted((x for x in prep if len(x[1]) <= BLOCO), key=lambda x: len(x[1]))
        longos = [x for x in prep if len(x[1]) > BLOCO]
        t0, fichas = time.time(), 0
        for i in range(0, len(curtos), LOTE):
            grupo = curtos[i:i + LOTE]
            for (p, ids, dono), lp in zip(grupo, self.logp_lote([g[1] for g in grupo])):
                escrever(p, *self.por_verso(p, lp, dono))
                fichas += len(ids)
        for n, (p, ids, dono) in enumerate(longos):
            escrever(p, *self.por_verso(p, self.logp_longo(ids), dono))
            fichas += len(ids)
            if n % 20 == 0:
                print(f"  longos {n}/{len(longos)}, {fichas / (time.time() - t0):.0f} fichas/s", file=sys.stderr, flush=True)
        return fichas, time.time() - t0


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("modelo")
    ap.add_argument("modo", choices=["corpus", "poemas"])
    ap.add_argument("entrada")
    ap.add_argument("saida")
    ap.add_argument("--por-obra", type=int, default=40)
    ap.add_argument("--max-versos", type=int, default=160)
    ap.add_argument("--max", type=int, default=0)
    ap.add_argument("--fios", type=int, default=3)
    ap.add_argument("--semente", type=int, default=2026)
    a = ap.parse_args()

    feitos = set()
    if os.path.exists(a.saida):
        feitos = {json.loads(x)["h"] for x in open(a.saida, encoding="utf-8")}
    if a.modo == "corpus":
        rng = random.Random(a.semente)
        obras = ler_corpus(a.entrada)
        sub = []
        for o in sorted(obras):
            ps = obras[o]["poemas"]
            esc = sorted(rng.sample(range(len(ps)), min(a.por_obra, len(ps))))
            for i in esc:
                v = ps[i][:a.max_versos]
                while v and not v[-1]:
                    v.pop()
                if any(v):
                    sub.append((o, obras[o]["epoca"], v))
        base = a.saida[:-6] if a.saida.endswith(".jsonl") else a.saida
        with open(base + ".corpus.jsonl", "w", encoding="utf-8") as f:
            for o, e, v in sub:
                f.write(json.dumps({"obra": o, "epoca": e, "versos": v}, ensure_ascii=False) + "\n")
        poemas = [v for _, _, v in sub]
    else:
        poemas = ler_disfarces(a.entrada)
        if a.max:
            poemas = poemas[:a.max]
    falta = []
    vistos = set(feitos)
    for p in poemas:
        h = chave(p)
        if h not in vistos:
            vistos.add(h)
            falta.append(p)
    print(f"{len(poemas)} poemas, {len(falta)} por medir", file=sys.stderr, flush=True)
    if not falta:
        return
    m = Modelo(a.modelo, a.fios)
    with open(a.saida, "a", encoding="utf-8") as f:
        def escrever(p, bits, letras):
            f.write(json.dumps({"h": chave(p), "bits": bits, "letras": letras}) + "\n")
            f.flush()
        fichas, dt = m.medir(falta, escrever)
    print(f"{fichas} fichas em {dt:.0f}s ({fichas / dt:.0f}/s)", file=sys.stderr)


if __name__ == "__main__":
    main()
