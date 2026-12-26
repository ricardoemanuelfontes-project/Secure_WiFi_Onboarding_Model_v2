#!/usr/bin/env python3
"""
Ideia B do ponto 17 (fase 1, ensaio em Python; não mexe na app): ler uma conversa sem saber como
foi escrita.

Quem lê:
  1. tira das linhas os prefixos que as apps põem ao copiar ("[24/12/26, 15:04] Nome: ");
  2. parte o texto em linhas e as linhas em frases (no fim de . ! ? …, seguido de espaço ou do fim
     da linha). Quem lê não conhece abreviaturas: o gerador não as escreve, e uma lista delas confunde
     palavras sem acento ("pé." sem acento é "pe.", que é "Pe." de padre);
  3. normaliza cada frase: sem acentos, minúsculas, só letras, espaços simples;
  4. levam k bits (os primeiros k do HMAC-SHA256(chave, DOMINIO + frase normalizada)) as frases com
     MIN_PALAVRAS palavras ou mais que não são perguntas e não começam por "E" ou "Mas". As outras
     ("Que giro!", "Como estão os teus?", "E a receita é da minha avó.") não levam nada, e quem
     escreve pode pô-las onde quiser: é com elas que a conversa segura o fio;
  5. junta os bits e procura a janela (onde começa e que tamanho tem) cuja etiqueta bate.

Quem escreve pede frases ao gerador até uma dar os k bits seguintes: é a amostragem com rejeição de
Hopper, Langford e von Ahn (CRYPTO 2002). Ver escrever().

A cifra compacta (ideia A) não existe. Aqui esconde-se um corpo de bytes ao acaso, fechado por uma
etiqueta de ensaio de 8 bytes (HMAC-SHA256 truncado), só para medir o tamanho, as tentativas e a
procura da janela. Os bytes de uma cifra a sério também parecem ao acaso, por isso as contas de
tamanho e de tentativas valem para ela.
"""
import hashlib
import hmac
import math
import re
import unicodedata

MIN_PALAVRAS = 3
LIVRES = ("e", "mas")  # primeira palavra (normalizada) das continuações que não levam bits
DOMINIO = b"conversa-ensaio/frase\x00"
ETIQUETA = 8
INICIO_DEGRAUS = 16  # os degraus do esboço da compacta (contas.py)

# ---------------------------------------------------------------------------------------------
# Linhas, frases e normalização (a mesma porta para o gerador, para o corpus e para o detetor)

# WhatsApp (Android: "24/12/26, 15:04 - Nome: "; iPhone: "[24/12/26, 15:04:33] Nome: "), Signal e
# outros parecidos, com datas por / . ou -, e AM/PM.
_PREFIXO = re.compile(
    r"^\[?\d{1,4}[./-]\d{1,2}[./-]\d{1,4},?\s+\d{1,2}:\d{2}(?::\d{2})?(?:\s?[AaPp]\.?\s?[Mm]\.?)?\]?"
    r"\s*(?:-\s*)?([^:\n]{1,40}):\s")
# Telegram, ao copiar várias mensagens: uma linha "Nome, [24.12.26 15:04]" antes do texto.
_CABECALHO = re.compile(r"^([^\[\]\n]{1,40}),\s*\[\d{1,4}[./-]\d{1,2}[./-]\d{1,4},?\s+\d{1,2}:\d{2}(?::\d{2})?\]\s*$")

_FIM = re.compile(r"[.!?…]+(?=\s|$)")
# Só para o corpus de referência (legendas escritas por pessoas). Sem "pe" (pé), "sta" (está) e outras
# que, sem acentos, são palavras.
ABREVIATURAS = frozenset("sr sra srs sras dr dra drs dras exmo exma prof profa eng arq".split())


def linhas(texto):
    """As linhas com texto, cada uma como (quem mandou, se a cópia o disser; o texto sem o prefixo)."""
    out, quem = [], None
    for linha in texto.replace("\r\n", "\n").replace("\r", "\n").split("\n"):
        m = _CABECALHO.match(linha.strip())
        if m:
            quem = m.group(1).strip()
            continue
        m = _PREFIXO.match(linha.strip())
        if m:
            quem = m.group(1).strip()
            linha = linha.strip()[m.end():]
        if linha.strip():
            out.append((quem, linha.strip()))
    return out


def frases(linha, abreviaturas=()):
    """As frases de uma linha, como estão escritas (com a pontuação). Quem lê chama sem abreviaturas;
    o corpus de referência passa ABREVIATURAS."""
    out, ini = [], 0
    for m in _FIM.finditer(linha):
        if abreviaturas and m.group() == ".":
            antes = re.findall(r"[^\W\d_]+", linha[ini:m.start()])
            if antes and antes[-1].lower() in abreviaturas:
                continue
        out.append(linha[ini:m.end()].strip())
        ini = m.end()
    resto = linha[ini:].strip()
    if resto:
        out.append(resto)
    return [f for f in out if f]


def normalizar(frase):
    """Sem acentos, minúsculas, só as letras de a a z, espaços simples."""
    s = unicodedata.normalize("NFKD", frase)
    s = "".join(c for c in s if not unicodedata.combining(c)).lower()
    return " ".join(re.sub(r"[^a-z]+", " ", s).split())


def leva_bits(frase):
    """Se uma frase, tal como está escrita, leva bits: tem MIN_PALAVRAS palavras ou mais, não é uma
    pergunta (o sinal de fim de frase não tem "?") e não começa por "E" nem por "Mas"."""
    ws = normalizar(frase).split()
    if len(ws) < MIN_PALAVRAS or ws[0] in LIVRES:
        return False
    fim = re.search(r"[.!?…]+\s*$", frase)
    return not (fim and "?" in fim.group())


def contar_palavras(texto):
    """Palavras como as conta quem lê uma mensagem: pedaços entre espaços com pelo menos uma letra."""
    return len(re.findall(r"\S*[^\W\d_]\S*", texto))


# ---------------------------------------------------------------------------------------------
# Bits

def bits_da_frase(chave, norm, k):
    """Os primeiros k bits (1 a 32) do HMAC-SHA256 da frase normalizada, como um inteiro."""
    d = hmac.new(chave, DOMINIO + norm.encode("ascii"), hashlib.sha256).digest()
    return int.from_bytes(d[:4], "big") >> (32 - k)


def degrau(n, inicio=INICIO_DEGRAUS):
    """Cópia da função dos degraus (Disguise.bucket, e contas.degrau): oito por cada duplicação."""
    k = inicio
    while True:
        for j in range(8):
            b = k + k * j // 8
            if n <= b:
                return b
        k *= 2


def degraus_ate(maximo, inicio=INICIO_DEGRAUS):
    out, n = [], inicio
    while n <= maximo:
        out.append(n)
        n = degrau(n + 1, inicio)
    return out


def etiqueta(chave_etiqueta, corpo):
    return hmac.new(chave_etiqueta, b"conversa-ensaio/etiqueta\x00" + corpo, hashlib.sha256).digest()[:ETIQUETA]


def _para_bytes(valores, k, nbytes):
    """Os primeiros 8 * nbytes bits de uma lista de valores de k bits."""
    x, nbits = 0, 0
    for v in valores:
        x = (x << k) | v
        nbits += k
    x >>= nbits - 8 * nbytes
    return x.to_bytes(nbytes, "big")


def _para_valores(dados, k, rng):
    """Os bits dos dados em valores de k bits; o último completa-se com bits ao acaso."""
    nbits = 8 * len(dados)
    n = math.ceil(nbits / k)
    sobra = n * k - nbits
    x = (int.from_bytes(dados, "big") << sobra) | (rng.getrandbits(sobra) if sobra else 0)
    return [(x >> (k * (n - 1 - i))) & ((1 << k) - 1) for i in range(n)]


# ---------------------------------------------------------------------------------------------
# Quem lê

def sequencias(texto):
    """As sequências de frases a experimentar: o texto todo e, se a cópia disser quem mandou cada
    linha, as linhas de cada pessoa (a resposta do outro a meio não estraga a mensagem)."""
    ls = linhas(texto)
    seqs = [[f for _, l in ls for f in frases(l)]]
    quem = sorted({q for q, _ in ls if q})
    if len(quem) > 1:
        for q in quem:
            seqs.append([f for p, l in ls if p == q for f in frases(l)])
    return seqs


def ler(texto, chave, chave_etiqueta, k, max_bytes=256):
    """O corpo escondido no texto, ou None. Experimenta cada início e cada degrau de tamanho."""
    for seq in sequencias(texto):
        vals = [bits_da_frase(chave, normalizar(f), k) for f in seq if leva_bits(f)]
        for s in range(len(vals)):
            for tam in degraus_ate(min(max_bytes, (len(vals) - s) * k // 8)):
                if tam <= ETIQUETA:
                    continue
                dados = _para_bytes(vals[s:s + math.ceil(8 * tam / k)], k, tam)
                corpo, tag = dados[:-ETIQUETA], dados[-ETIQUETA:]
                if hmac.compare_digest(etiqueta(chave_etiqueta, corpo), tag):
                    return corpo
    return None


# ---------------------------------------------------------------------------------------------
# Quem escreve

class SemFrase(Exception):
    """Nenhuma candidata deu os bits pedidos dentro do limite de tentativas."""


class Escritor:
    """Faz de "escolher" para o gerador: para cada frase que leva bits, pede candidatas até uma dar
    os k bits seguintes. As frases que não levam bits passam sem conta."""

    def __init__(self, dados, chave, k, rng, max_tentativas):
        self.valores = _para_valores(dados, k, rng)
        self.chave, self.k, self.max = chave, k, max_tentativas
        self.i = 0
        self.usadas = set()
        self.tentativas = []

    def faltam(self):
        return len(self.valores) - self.i

    def __call__(self, amostrar):
        alvo = self.valores[self.i]
        for t in range(1, self.max + 1):
            cand = amostrar()
            norm = normalizar(cand[0])
            if not leva_bits(cand[0]):
                raise ValueError(f"o gerador deu uma frase sem bits onde era preciso uma com bits: {cand[0]!r}")
            if norm in self.usadas:
                continue
            if bits_da_frase(self.chave, norm, self.k) == alvo:
                self.usadas.add(norm)
                self.i += 1
                self.tentativas.append(t)
                return cand
        raise SemFrase(f"frase {self.i}: {self.max} tentativas sem acertar")


def escrever(corpo, chave, chave_etiqueta, k, escrever_mensagem, rng, max_tentativas=None):
    """O texto que esconde corpo + etiqueta. escrever_mensagem(n, escolher) é o gerador: tem de pôr n
    frases com bits, cada uma escolhida por escolher(amostrar)."""
    dados = corpo + etiqueta(chave_etiqueta, corpo)
    esc = Escritor(dados, chave, k, rng, max_tentativas or (1 << k) * 64)
    texto = escrever_mensagem(len(esc.valores), esc)
    if esc.faltam():
        raise AssertionError(f"o gerador pôs {esc.i} frases com bits, e eram precisas {len(esc.valores)}")
    return texto, esc.tentativas
