# Vila Steampunk · Altos do Relógio

Mapa para **Minecraft Java 1.21.1** com 222.595 blocos distribuídos por dez ilhas. A expansão liga o cais à torre do relógio, à oficina com roda d’água e à casa do lago. A praça da oficina original continua sendo o ponto de referência.

Escolha **um** dos métodos abaixo. Faça uma cópia do mundo antes de construir. Instalar os arquivos por si só não altera a vila que já estiver no mundo.

| Método | Arquivo no servidor |
| --- | --- |
| Pacote de dados | [world/datapacks/vila_steampunk.zip](../../world/datapacks/vila_steampunk.zip) |
| WorldEdit | [config/worldedit/schematics/vila_steampunk.schem](../../config/worldedit/schematics/vila_steampunk.schem) |

## Onde construir

Em modo criativo, voe até uma área livre perto de **Y 150**. A posição dos seus pés marca o centro da praça. Reserve o espaço abaixo e confira o terreno embaixo das cachoeiras, pois a água continua caindo até encontrar o chão.

| Eixo | Limites em relação à praça | Total |
| --- | --- | --- |
| X | −95 a +143 | 239 blocos |
| Y | −41 a +77 | 119 blocos |
| Z | −89 a +89 | 179 blocos |

## Pacote de dados

1. Mantenha o ZIP fechado em `world/datapacks`. Reinicie o servidor ou execute `/minecraft:reload`. Confira se `vila_steampunk.zip` aparece em `/datapack list enabled`.
2. No mundo principal (Overworld), use `/function vila:construir` no ponto escolhido. Aguarde a mensagem de conclusão antes de sair da região.
3. Para deixar a vegetação mais clara, execute `/function vila:folhas_claras` **no mesmo ponto**. É opcional e troca o bioma da área para selva.

Para remover a vila gerada pelo pacote, fique a até 32 blocos da praça e use `/function vila:desfazer`. O comando apaga as posições da construção, inclusive alterações posteriores nesses pontos. Ele não restaura o terreno nem o bioma anterior.

Se já houver uma vila da versão anterior, salve uma cópia do mundo e retire os itens guardados antes de substituí-la. O comando de remoção reconhece o marcador antigo e usa o tamanho da vila anterior. Aguarde o fim da remoção e construa a nova vila a partir da mesma praça.

## WorldEdit

1. Use `//schem load vila_steampunk`.
2. Na posição escolhida, use `//paste -a` para ignorar o ar.
3. Para reverter a colagem, use `//undo` no histórico da mesma sessão.

O arquivo usa o formato Sponge v2 e a versão de dados 3955. Na adaptação da 26.1, correntes, lanternas, grades e para-raios usam blocos disponíveis na 1.21.1. As engrenagens, o relógio e a roda d’água são decorativos. A vila não depende de `lobby.sk` e não altera o comando `/lobby`.
