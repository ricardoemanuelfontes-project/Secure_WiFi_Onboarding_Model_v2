#!/usr/bin/env python3
"""
Contas de tamanho para um disfarce de conversa (pesquisa de dezembro de 2026; não mexe na app).

Lê as constantes no código e nos testes, e pára se não as encontrar. Refaz a função dos degraus e
confere-a contra os valores que o ConversaPrivadaTest prende. Depois escreve, em Markdown:
  1. para onde vão os bytes de "Chego às 8." na conversa privada de hoje (1.8 a 1.11);
  2. o tamanho de um formato compacto, que é só um esboço para decidir e não existe;
  3. quantas palavras de conversa isso pede, a vários bits por palavra;
  4. com o método do hash com chave, quantas frases e quantas tentativas.

Uso, na pasta reczi-cypher:
    python3 -I pesquisa/conversa_disfarce/contas.py                 escreve as tabelas
    python3 -I pesquisa/conversa_disfarce/contas.py --colar F.md    substitui o bloco gerado em F.md
"""
import argparse
import math
import pathlib
import re
import sys

RAIZ = pathlib.Path(__file__).resolve().parents[2]  # a pasta reczi-cypher

CP = "core/src/main/kotlin/app/reczi/pgp/core/ConversaPrivada.kt"
DG = "core/src/main/kotlin/app/reczi/pgp/core/Disguise.kt"
QN = "core/src/main/kotlin/app/reczi/pgp/core/Quinas.kt"
TS = "core/src/test/kotlin/app/reczi/pgp/core/ConversaPrivadaTest.kt"

INICIO = "<!-- início: gerado por pesquisa/conversa_disfarce/contas.py; não editar à mão -->"
FIM = "<!-- fim: gerado por pesquisa/conversa_disfarce/contas.py -->"

TEXTO = "Chego às 8."

# Bits por palavra, cada um com a sua origem (ver PESQUISA.md, secção "Quanto cabe numa palavra").
TAXAS = [
    (1.0, "engana pessoas (Ziegler e outros, 2019, GPT-2 em inglês)"),
    (1.95, "conversa da 1.6, medida (TAMANHO.md)"),
    (3.0, "plausível em mais de metade das vezes (Ziegler e outros)"),
    (4.8, "poema da 1.6, medido (TAMANHO.md); denso de mais para conversa"),
]

# Uma mensagem "comprida" de WhatsApp: menos de 4% passam das 20 palavras (Rosenfeld e outros).
COMPRIDA = 20


def dec(x, casas=1):
    """Número com vírgula decimal, como se escreve em português."""
    return f"{x:.{casas}f}".replace(".", ",")


def milhares(n):
    return f"{n:,}".replace(",", " ")


def ler(rel):
    return (RAIZ / rel).read_text(encoding="utf-8")


def achar(padrao, texto, onde):
    m = re.search(padrao, texto)
    if not m:
        sys.exit(f"Não encontrei {padrao!r} em {onde}: o código mudou. Confere as contas à mão.")
    return m


cp, dg, qn, ts = ler(CP), ler(DG), ler(QN), ler(TS)

PARTES = [int(x) for x in achar(r"private const val HEADER = ([0-9 +]+)\n", cp, CP).group(1).split("+")]
HEADER = sum(PARTES)
POLY = int(achar(r"AEADParameters\(KeyParameter\(key\), (\d+),", cp, CP).group(1)) // 8
QTAG = int(achar(r"const val TAG = (\d+)", qn, QN).group(1))
NONCE = int(achar(r"private const val NONCE_V4 = (\d+)", dg, DG).group(1))
OTAG = int(achar(r"private const val TAG = (\d+)", dg, DG).group(1))
CHAT_START = int(achar(r"private const val CHAT_START = (\d+)", dg, DG).group(1))
achar(r"val b = k \+ k \* j / 8", dg, DG)  # a fórmula que degrau() copia


def degrau(n, inicio):
    """Cópia de Disguise.bucket: oito degraus por cada duplicação, a começar em [inicio]."""
    k = inicio
    while True:
        for j in range(8):
            b = k + k * j // 8
            if n <= b:
                return b
        k *= 2


# O instrumento primeiro: a cópia tem de dar o que os testes da app prendem.
m = achar(r"assertEquals\(listOf\(([\d, ]+)\), listOf\(([\d, ]+)\)\.map \{ Disguise\.bucket\(it, (\d+)\) \}\)", ts, TS)
esperado = [int(x) for x in m.group(1).split(",")]
entradas = [int(x) for x in m.group(2).split(",")]
if [degrau(n, int(m.group(3))) for n in entradas] != esperado:
    sys.exit("A cópia da função dos degraus não dá o que o ConversaPrivadaTest prende.")
if int(m.group(3)) != CHAT_START:
    sys.exit("O início dos degraus no Disguise.kt não é o que o ConversaPrivadaTest usa.")
m = achar(r'assertEquals\((\d+) \+ "Chego às 8\."\.toByteArray\(\)\.size \+ Quinas\.TAG \+ (\d+), m\.size', ts, TS)
if (int(m.group(1)), int(m.group(2))) != (HEADER, POLY):
    sys.exit("O tamanho da mensagem por dentro não bate com o ConversaPrivadaTest.")


def hoje(n):
    """Selo da conversa privada para um texto de n bytes: (bytes no fim, corpo, por dentro)."""
    dentro = HEADER + n + QTAG + POLY
    corpo = degrau(2 + dentro, CHAT_START)
    return NONCE + OTAG + corpo, corpo, dentro


# Esboço do formato compacto (não existe): texto, 1 byte de marca, uma etiqueta de 8 bytes, e o mesmo
# arredondamento aos degraus, a começar em 16. A chave nova da catraca (32 bytes) vai inteira quando a
# catraca anda, ou aos bocados de 8 (uma chave a cada 4 mensagens de quem escreve), ou não vai.
MARCA, ETIQUETA, CHAVE, BOCADO, INICIO_COMPACTA = 1, 8, 32, 8, 16


def compacta(n, chave):
    return degrau(n + MARCA + ETIQUETA + chave, INICIO_COMPACTA)


def tabelas():
    n = len(TEXTO.encode("utf-8"))
    total, corpo, dentro = hoje(n)
    s = []
    s.append(f"Constantes lidas no código: cabeçalho {HEADER} bytes ({' + '.join(map(str, PARTES))}), "
             f"etiqueta da Quinas {QTAG}, Poly1305 {POLY}, nonce de fora {NONCE}, etiqueta de fora {OTAG}, "
             f"degraus da conversa a partir de {CHAT_START}. A cópia dos degraus deu os valores que o "
             f"`ConversaPrivadaTest` prende, e o tamanho por dentro bate com o dele.")
    s.append("")
    s.append(f'**1. Para onde vão os {total} bytes de "{TEXTO}" ({n} bytes de texto) na conversa privada de hoje**')
    s.append("")
    s.append("| Parte | Bytes |")
    s.append("|---|---|")
    linhas = [
        ("Nonce do selo de fora", NONCE),
        ("Etiqueta do selo de fora", OTAG),
        ("Tamanho (2 bytes)", 2),
        (f"Cabeçalho: versão ({PARTES[0]}), chave da catraca ({PARTES[1]}), contadores ({PARTES[2]} + {PARTES[3]})", HEADER),
        ("Texto", n),
        ("Etiqueta da Quinas", QTAG),
        ("Etiqueta do Poly1305", POLY),
        ("Enchimento até ao degrau", corpo - 2 - dentro),
    ]
    for nome, b in linhas:
        s.append(f"| {nome} | {b} |")
    s.append(f"| **Total** | **{total}** ({total * 8} bits) |")
    assert sum(b for _, b in linhas) == total
    s.append("")
    s.append(f"O texto é {dec(100 * n / total)}% do que vai. Só a chave da catraca é {dec(100 * PARTES[1] / total)}%.")
    s.append("")
    s.append("**2. Tamanho em bytes, por comprimento do texto** (a compacta é um esboço e não existe)")
    s.append("")
    s.append("| Texto | Conversa privada de hoje | Compacta, com a chave inteira | Compacta, com um bocado de chave | Compacta, sem chave |")
    s.append("|---|---|---|---|---|")
    for t in (1, n, 40, 100):
        s.append(f"| {t} {'byte' if t == 1 else 'bytes'} | {hoje(t)[0]} | {compacta(t, CHAVE)} | {compacta(t, BOCADO)} | {compacta(t, 0)} |")
    s.append("")
    s.append(f"Esboço da compacta: texto + {MARCA} byte de marca + uma etiqueta de {ETIQUETA} bytes "
             f"(+ os {CHAVE} bytes da chave nova da catraca quando ela anda, ou um bocado de {BOCADO} "
             f"se a chave for aos bocados), arredondado aos degraus a partir de "
             f"{INICIO_COMPACTA} (16, 18, 20... 32, 36...). Sem nonce e sem contadores: quem recebe "
             f"experimenta as chaves seguintes da conversa.")
    s.append("")
    s.append(f'**3. Palavras de conversa para "{TEXTO}"**, a vários bits por palavra')
    s.append("")
    tamanhos = [
        ("Conversa privada de hoje", total),
        ("Compacta, chave inteira", compacta(n, CHAVE)),
        ("Compacta, um bocado", compacta(n, BOCADO)),
        ("Compacta, sem chave", compacta(n, 0)),
    ]
    cab = "| Bits por palavra | " + " | ".join(f"{nome} ({b} B)" for nome, b in tamanhos) + " |"
    s.append(cab)
    s.append("|---" * (len(tamanhos) + 1) + "|")
    for r, origem in TAXAS:
        cel = []
        for _, b in tamanhos:
            p = math.ceil(8 * b / r)
            cel.append(f"{p} palavras (≈ {round(p / COMPRIDA)} × {COMPRIDA})")
        s.append(f"| {dec(r, 2).rstrip('0').rstrip(',')}: {origem} | " + " | ".join(cel) + " |")
    s.append("")
    s.append(f"Entre parênteses: quantas mensagens de {COMPRIDA} palavras isso faz. Menos de 4% das "
             f"mensagens de WhatsApp passam das {COMPRIDA} palavras, e dois terços têm 5 ou menos.")
    s.append("")
    s.append(f'**4. Hash com chave: k bits por frase, para "{TEXTO}"**')
    s.append("")
    s.append("| k (bits por frase) | " + " | ".join(f"{nome} ({b} B)" for nome, b in tamanhos) + " |")
    s.append("|---" * (len(tamanhos) + 1) + "|")
    for k in (8, 12, 16):
        cel = []
        for _, b in tamanhos:
            f = math.ceil(8 * b / k)
            cel.append(f"{f} frases, ~{milhares(f * 2 ** k)} tentativas")
        s.append(f"| {k} | " + " | ".join(cel) + " |")
    s.append("")
    s.append("Tentativas: em média 2^k frases candidatas por cada frase escrita, porque cada uma acerta "
             "nos k bits com probabilidade 1/2^k. O tempo de cada tentativa no telemóvel está por medir.")
    s.append("")
    s.append("**5. Quantos bits leva uma mensagem de tamanho normal**")
    s.append("")
    s.append("| Palavras (média de Rosenfeld e outros) | A 3 bits por palavra | A 4,8 bits por palavra |")
    s.append("|---|---|---|")
    maximo = 0.0
    for w, quem in ((5.2, "homens"), (6.5, "mulheres")):
        a, b = w * 3.0, w * 4.8
        maximo = max(maximo, a, b)
        s.append(f"| {dec(w)} ({quem}) | {dec(a)} bits | {dec(b)} bits |")
    s.append("")
    menor = 4 * 8
    if maximo < menor:
        s.append(f"O máximo é {dec(maximo)} bits, abaixo dos {menor} bits de uma etiqueta de 4 bytes: "
                 f"não chega sequer para a etiqueta.")
    else:
        s.append(f"O máximo é {dec(maximo)} bits, e chega aos {menor} bits de uma etiqueta de 4 bytes.")
    return "\n".join(s)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--colar", help="ficheiro .md onde substituir o bloco entre os marcadores")
    a = ap.parse_args()
    t = tabelas()
    if not a.colar:
        print(t)
        return
    p = pathlib.Path(a.colar)
    doc = p.read_text(encoding="utf-8")
    if doc.count(INICIO) != 1 or doc.count(FIM) != 1:
        sys.exit(f"{p}: os marcadores têm de aparecer uma vez cada.")
    antes, resto = doc.split(INICIO)
    _, depois = resto.split(FIM)
    p.write_text(antes + INICIO + "\n" + t + "\n" + FIM + depois, encoding="utf-8")
    print(f"Bloco substituído em {p}.")


if __name__ == "__main__":
    main()
