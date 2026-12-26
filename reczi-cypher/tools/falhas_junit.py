#!/usr/bin/env python3
# Uso: python3 tools/falhas_junit.py core/build/test-results/test/TEST-*.xml
"""Lista as funções de teste que falharam num XML do JUnit, com a primeira linha de cada mensagem."""
import sys
import xml.etree.ElementTree as ET

for caminho in sys.argv[1:]:
    raiz = ET.parse(caminho).getroot()
    casos = raiz.findall("testcase")
    falhas = [(c.get("name"), (c.find("failure") if c.find("failure") is not None else c.find("error"))) for c in casos
              if c.find("failure") is not None or c.find("error") is not None]
    print(f"{raiz.get('name')}: {len(casos)} funções de teste, {len(falhas)} falharam")
    for nome, f in falhas:
        msg = (f.get("message") or "").strip()
        print(f"- {nome}: {f.get('type')}: {msg}")
