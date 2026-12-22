| Experiência | palavras, 16 versos | com custo das raras, 16 | palavras, dois lados, 16 | todos juntos, 16 | todos juntos, dois lados, 16 | palavras, poema inteiro | com custo das raras, inteiro | palavras raras | bits por palavra de dados | bytes por verso |
|---|---|---|---|---|---|---|---|---|---|---|
| E0: o poema da 1.8 (pesos do wordfreq) | 22% [3–39] (0.79) | 6% [0–14] (0.76) | 18% [1–32] (0.69) | 1% [0–2] (0.64) | 0% [0–0] (0.41) | 58% [1–94] (0.89) | 24% [0–55] (0.84) | 17.7% (poesia 18.4%) | 7.64 | 3.14 |
| E1: pesos da poesia de H1 | 32% [8–49] (0.88) | 4% [0–7] (0.71) | 21% [6–36] (0.78) | 3% [0–6] (0.66) | 0% [0–0] (0.45) | 67% [17–98] (0.97) | 15% [0–33] (0.78) | 14.4% (poesia 18.2%) | 7.75 | 3.22 |
| E2: contexto, alfa 0,6 | 34% [10–60] (0.89) | 1% [0–4] (0.63) | 24% [4–43] (0.79) | 2% [0–3] (0.64) | 0% [0–0] (0.45) | 73% [22–99] (0.99) | 6% [0–18] (0.69) | 12.9% (poesia 18.3%) | 7.26 | 3.00 |
| E2: contexto, alfa 0,3 | 25% [2–50] (0.86) | 2% [0–5] (0.68) | 22% [2–45] (0.75) | 3% [0–4] (0.63) | 0% [0–0] (0.40) | 66% [12–98] (0.97) | 7% [0–18] (0.72) | 14.3% (poesia 17.7%) | 7.41 | 3.04 |
| E2: contexto, alfa 0 | 14% [2–26] (0.78) | 2% [0–6] (0.67) | 8% [1–14] (0.64) | 2% [0–3] (0.58) | 0% [0–0] (0.35) | 42% [1–90] (0.90) | 10% [0–29] (0.74) | 16.1% (poesia 18.3%) | 7.46 | 3.01 |
| E2: contexto, alfa 0, mu 60 | 13% [1–23] (0.76) | 4% [0–8] (0.70) | 7% [0–13] (0.63) | 1% [0–2] (0.60) | 0% [0–0] (0.35) | 42% [0–74] (0.86) | 13% [0–35] (0.76) | 17.0% (poesia 17.9%) | 7.76 | 3.11 |

Em cada célula: a parte apanhada com o alarme afinado para 1% de falsos alarmes (média das 3 voltas), entre parênteses retos o intervalo entre voltas, e entre parênteses a AUC.

Volta a volta, 16 versos (parte apanhada em cada uma das 3 voltas):

| Experiência | palavras | palavras_raras | palavras± |
|---|---|---|---|
| E0: o poema da 1.8 (pesos do wordfreq) | 39/3/24 | 0/14/3 | 32/1/20 |
| E1: pesos da poesia de H1 | 49/8/38 | 0/7/4 | 36/6/22 |
| E2: contexto, alfa 0,6 | 60/10/32 | 0/4/0 | 43/4/25 |
| E2: contexto, alfa 0,3 | 50/2/23 | 0/5/0 | 45/2/18 |
| E2: contexto, alfa 0 | 26/2/13 | 0/6/1 | 14/1/10 |
| E2: contexto, alfa 0, mu 60 | 23/1/15 | 0/8/5 | 13/0/7 |
