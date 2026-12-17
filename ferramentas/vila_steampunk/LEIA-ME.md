# Vila Steampunk (1.21.1)

Vila em 7 ilhas flutuantes, com 3 dirigíveis (118 mil blocos).

| Arquivo | Para quê |
|---|---|
| `world/datapacks/vila_steampunk.zip` | Constrói a vila por comando, sem plugin |
| `config/worldedit/schematics/vila_steampunk.schem` | A mesma vila para o WorldEdit |

Use só um dos dois. Faça backup do mundo antes.

## Data pack

1. Reinicie o servidor ou use `/minecraft:reload`.
2. Voe até o lugar, com o céu livre, perto de Y 150. Onde você estiver vira a praça da oficina.
3. `/function vila:construir` e fique por perto até a mensagem de pronto.

- `/function vila:desfazer` (perto da praça): apaga os blocos da vila. Não devolve o que havia ali antes.
- `/function vila:folhas_claras` (no mesmo ponto da construção): muda o bioma da área para selva. Opcional.

## WorldEdit

`//schem load vila_steampunk` e depois `//paste -a`. Para desfazer, `//undo`.

## Tamanho

199 x 156 blocos. Desce 41 e sobe 60 a partir dos pés de quem constrói. As cachoeiras caem até o chão.

A vila não usa o `lobby.sk`: ela não é protegida nem ligada ao `/lobby`.
