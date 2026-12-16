#!/usr/bin/env python3
"""
Gera a estrutura do Lobby Steampunk no céu e grava os dados dentro de
plugins/Skript/scripts/lobby.sk (entre as marcas >>> DADOS / <<< DADOS).

Uso:
    python3 ferramentas/lobby/gerar_lobby.py            # atualiza o lobby.sk
    python3 ferramentas/lobby/gerar_lobby.py --preview saida.png

Coordenadas relativas ao centro do lobby:
    x = leste, z = sul, y = cima. O piso do convés fica em y = 0.
"""
import math
import sys
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[2]
SK = RAIZ / "plugins" / "Skript" / "scripts" / "lobby.sk"

blocos = {}      # (x, y, z) -> id do bloco
extras = {}      # blocos que precisam de apoio (lanternas, placas): colocados por último


def put(x, y, z, b):
    blocos[(x, y, z)] = b
    extras.pop((x, y, z), None)


def put_extra(x, y, z, b):
    extras[(x, y, z)] = b
    blocos.pop((x, y, z), None)


def apagar(x, y, z):
    blocos.pop((x, y, z), None)
    extras.pop((x, y, z), None)


def disco(r):
    """Posições (x, z) dentro de um círculo de raio r."""
    n = int(math.ceil(r))
    return [(x, z) for x in range(-n, n + 1) for z in range(-n, n + 1)
            if math.hypot(x, z) <= r]


def borda(r):
    """Anel fechado (sem buracos na diagonal) na beirada de um disco."""
    dentro = set(disco(r))
    res = []
    for (x, z) in dentro:
        if any((x + dx, z + dz) not in dentro
               for dx in (-1, 0, 1) for dz in (-1, 0, 1)):
            res.append((x, z))
    return res


def angulo(x, z):
    return math.degrees(math.atan2(z, x)) % 360


def mais_perto(posicoes, ang):
    return min(posicoes, key=lambda p: (min(abs(angulo(*p) - ang), 360 - abs(angulo(*p) - ang)),
                                       -math.hypot(*p)))


COBRE = "waxed_cut_copper"
COBRE_BLOCO = "waxed_copper_block"
COBRE_VELHO = "waxed_exposed_cut_copper"
COBRE_VERDE = "waxed_weathered_cut_copper"
MADEIRA = "dark_oak_planks"
MADEIRA_CLARA = "spruce_planks"

R_CONVES = 16.5

# ---------------------------------------------------------------- casco (embaixo do convés)
casco_solido = set()
for d in range(1, 12):
    r = R_CONVES - 0.6 - d * 1.3
    if r < 1.5:
        break
    for (x, z) in disco(r):
        casco_solido.add((x, -d, z))
for (x, y, z) in casco_solido:
    # só a casca: blocos com algum lado virado para fora
    if all((x + dx, y + dy, z + dz) in casco_solido
           for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))
           if not (dy == 1 and y == -1)):
        continue
    d = -y
    if d in (1, 5, 9):
        b = COBRE
    elif d <= 4:
        b = MADEIRA
    elif d <= 8:
        b = "polished_deepslate"
    else:
        b = COBRE_VELHO
    put(x, y, z, b)
fundo = min(y for (_, y, _) in casco_solido)
# quilha: corrente com lanterna pendurada
for y in range(fundo - 1, fundo - 4, -1):
    put(0, y, 0, "chain")
put_extra(0, fundo - 4, 0, "lantern[hanging=true]")

# ---------------------------------------------------------------- convés
for (x, z) in disco(R_CONVES):
    r = math.hypot(x, z)
    if r > R_CONVES - 1.2:
        b = COBRE
    elif r <= 5.5:
        b = "polished_blackstone_bricks"
    elif x == 0 or z == 0 or abs(x) == abs(z):
        b = COBRE_VELHO          # raios da rosa dos ventos
    elif 9.5 < r <= 10.5:
        b = COBRE_VERDE
    elif int(r) % 2 == 0:
        b = MADEIRA
    else:
        b = MADEIRA_CLARA
    put(x, 0, z, b)

# engrenagem no piso do salão
for (x, z) in disco(1.5):
    put(x, 0, z, COBRE_BLOCO)
for (x, z) in disco(3.5):
    r = math.hypot(x, z)
    if 2.5 < r <= 3.5:
        put(x, 0, z, "gold_block" if int(angulo(x, z) // 30) % 2 == 0 else COBRE)

# ---------------------------------------------------------------- docas de embarque (norte e sul)
DOCAS = []
for s in (-1, 1):
    for dist in range(15, 22):
        for o in range(-2, 3):
            x, z = o, s * dist
            if (x, z) in disco(R_CONVES - 1.2):
                continue
            b = COBRE if abs(o) == 2 or dist == 21 else MADEIRA_CLARA
            put(x, 0, z, b)
    # placa de embarque
    pz = s * 19
    put(0, 0, pz, "gold_block")
    put_extra(0, 1, pz, "light_weighted_pressure_plate")
    DOCAS.append((0, 1, pz))
    # arco de cobre
    for y in range(1, 5):
        put(-2, y, pz, COBRE_BLOCO)
        put(2, y, pz, COBRE_BLOCO)
    for o in range(-2, 3):
        put(o, 5, pz, COBRE)
    put(0, 6, pz, "lightning_rod")
    put_extra(0, 4, pz, "lantern[hanging=true]")
    # suportes embaixo da doca
    for dist in range(17, 22, 2):
        for o in (-2, 2):
            put(o, -1, s * dist, "stripped_dark_oak_log")

# ---------------------------------------------------------------- grade (cerca) em volta
grade = borda(R_CONVES)
for (x, z) in grade:
    put(x, 1, z, "CERCA")
# aberturas para as docas
for s in (-1, 1):
    for dist in range(14, 23):
        for o in range(-1, 2):
            if blocos.get((o, 1, s * dist)) == "CERCA":
                apagar(o, 1, s * dist)
# cerca nas laterais das docas
for s in (-1, 1):
    for dist in range(16, 22):
        for o in (-2, 2):
            if (o, 1, s * dist) not in blocos and dist != 19:
                put(o, 1, s * dist, "CERCA")
    for o in (-1, 0, 1):
        put(o, 1, s * 21, "CERCA")
# postes de cobre com lanterna
for i in range(16):
    ang = i * 22.5 + 11.25
    x, z = mais_perto(grade, ang)
    if (x, 1, z) in blocos:
        put(x, 1, z, COBRE_BLOCO)
        put_extra(x, 2, z, "lantern")
# lanternas penduradas embaixo da beirada
for i in range(12):
    ang = i * 30 + 15
    x, z = mais_perto(borda(R_CONVES), ang)
    if (x, -1, z) not in blocos:
        put_extra(x, -1, z, "lantern[hanging=true]")

# ---------------------------------------------------------------- salão central com cúpula
R_SALAO = 5.5
parede = borda(R_SALAO)
pilares = set(mais_perto(parede, a * 45 + 22.5) for a in range(8))
for (x, z) in parede:
    porta = (x == 0 or z == 0 or abs(x) <= 1 and abs(z) >= 4 or abs(z) <= 1 and abs(x) >= 4)
    for y in range(1, 7):
        if (x, z) in pilares:
            b = COBRE_BLOCO
        elif y == 6:
            b = COBRE
        elif porta and y <= 3:
            continue
        elif porta and y == 4:
            b = COBRE
        elif y in (3, 4):
            b = "orange_stained_glass"
        else:
            b = "bricks"
        put(x, y, z, b)
# anel do teto
for (x, z) in disco(R_SALAO):
    if math.hypot(x, z) > 3.5:
        put(x, 7, z, COBRE)
# cúpula de vidro com nervuras de cobre
R_CUP = 5.5
for x in range(-6, 7):
    for z in range(-6, 7):
        for y in range(0, 7):
            d = math.sqrt(x * x + z * z + y * y)
            if R_CUP - 1 < d <= R_CUP:
                nerv = x == 0 or z == 0
                put(x, 7 + y, z, COBRE if nerv else "glass")
topo = max(y for (x, y, z) in blocos if x == 0 and z == 0)
put(0, topo + 1, 0, COBRE_BLOCO)
put(0, topo + 2, 0, "lightning_rod")
# lustre
for y in range(topo - 1, 7, -1):
    if (0, y, 0) not in blocos:
        put(0, y, 0, "chain")
put_extra(0, 7, 0, "lantern[hanging=true]")
# caldeiras dentro do salão
for (x, z) in ((3, 2), (-3, 2), (3, -2), (-3, -2)):
    put(x, 1, z, "blast_furnace[facing=%s,lit=true]" % ("west" if x > 0 else "east"))
    put(x, 2, z, COBRE)
    put_extra(x, 3, z, "lantern")

# ---------------------------------------------------------------- chaminés
for (cx, cz) in ((8, 8), (-8, 8), (8, -8), (-8, -8)):
    for y in range(1, 11):
        for (dx, dz) in disco(1.5):
            if y == 10 and dx == 0 and dz == 0:
                continue
            put(cx + dx, y, cz + dz, "bricks")
        if y in (3, 7):
            for (dx, dz) in borda(2.3):
                if max(abs(dx), abs(dz)) == 2:
                    put(cx + dx, y, cz + dz, COBRE)
    put(cx, 9, cz, "hay_block")
    put(cx, 10, cz, "campfire[signal_fire=true]")

# ---------------------------------------------------------------- balão (dirigível) por cima
BY, BRX, BRY = 25, 10.5, 7.5
for x in range(-11, 12):
    for z in range(-11, 12):
        for y in range(-8, 9):
            e = (x * x + z * z) / BRX ** 2 + (y * y) / BRY ** 2
            ei = (x * x + z * z) / (BRX - 1.2) ** 2 + (y * y) / (BRY - 1.2) ** 2
            if e <= 1 and ei > 1:
                if abs(y) <= 0:
                    b = COBRE
                elif y == 4 or y == -4:
                    b = COBRE_BLOCO if int(angulo(x, z) // 15) % 2 == 0 else COBRE
                elif any(abs(x * math.sin(math.radians(a)) - z * math.cos(math.radians(a))) < 0.55
                         and x * math.cos(math.radians(a)) + z * math.sin(math.radians(a)) > 0
                         for a in range(0, 360, 45)):
                    b = COBRE          # costelas de cobre
                else:
                    b = "brown_wool"
                put(x, BY + y, z, b)
# cordas (correntes) do balão até o convés
for (cx, cz) in ((6, 6), (-6, 6), (6, -6), (-6, -6), (8, 0), (-8, 0)):
    put(cx, 1, cz, COBRE_BLOCO)
    y = 2
    while (cx, y, cz) not in blocos:
        put(cx, y, cz, "chain")
        y += 1
# hélices no alto (decorativas)
for s in (-1, 1):
    hx = s * 12
    for y in range(BY - 1, BY + 2):
        put(hx - s, y, 0, COBRE_BLOCO)
    put(hx, BY, 0, "stripped_dark_oak_log[axis=x]")
    for k in range(1, 4):
        put(hx + s, BY + k, 0, MADEIRA_CLARA)
        put(hx + s, BY - k, 0, MADEIRA_CLARA)
        put(hx + s, BY, k, MADEIRA_CLARA)
        put(hx + s, BY, -k, MADEIRA_CLARA)

# ---------------------------------------------------------------- rodas de pás (engrenagens) nas laterais
for s in (-1, 1):
    gx, gy = s * 18, -3
    for dy in range(-7, 8):
        for dz in range(-7, 8):
            r = math.hypot(dy, dz)
            a = angulo(dy, dz)
            b = None
            if r <= 1.5:
                b = "stripped_dark_oak_log[axis=x]"
            elif 3.5 < r <= 4.6:
                b = COBRE_BLOCO
            elif 4.6 < r <= 5.8 and int(a // 22.5) % 2 == 0:
                b = COBRE
            elif r <= 3.5 and (dy == 0 or dz == 0 or abs(dy) == abs(dz)):
                b = MADEIRA
            if b:
                put(gx, gy + dy, dz, b)
    # eixo até o casco
    x = gx - s
    while (x, gy, 0) not in blocos and abs(x) > 5:
        put(x, gy, 0, "stripped_dark_oak_log[axis=x]")
        x -= s

# ---------------------------------------------------------------- cercas: calcula as ligações
CHEIOS_NAO = ("chain", "lantern", "lightning_rod", "campfire", "light_weighted_pressure_plate", "CERCA")


def liga(p):
    b = blocos.get(p) or extras.get(p)
    if b is None:
        return False
    if b == "CERCA":
        return True
    return not b.startswith(CHEIOS_NAO)


for (x, y, z), b in list(blocos.items()):
    if b == "CERCA":
        st = "east=%s,north=%s,south=%s,west=%s" % tuple(
            str(liga(p)).lower() for p in ((x + 1, y, z), (x, y, z - 1), (x, y, z + 1), (x - 1, y, z)))
        blocos[(x, y, z)] = "dark_oak_fence[%s]" % st


# ---------------------------------------------------------------- saída
def corridas(dic):
    """Agrupa blocos iguais e vizinhos no eixo x: (bloco, y, z, x1, x2)."""
    linhas = {}
    for (x, y, z), b in dic.items():
        linhas.setdefault((y, z), []).append((x, b))
    res = []
    for (y, z) in sorted(linhas):
        fila = sorted(linhas[(y, z)])
        ini, bant, xant = fila[0][0], fila[0][1], fila[0][0]
        for x, b in fila[1:] + [(None, None)]:
            if x is not None and b == bant and x == xant + 1:
                xant = x
                continue
            res.append((bant, y, z, ini, xant))
            if x is not None:
                ini, bant, xant = x, b, x
    return res


def gerar_sk():
    paleta = sorted(set(blocos.values()) | set(extras.values()))
    idx = {b: i + 1 for i, b in enumerate(paleta)}
    out = ["function lobbyDados():",
           "    delete {-lobby::paleta::*}",
           "    delete {-lobby::dados::*}",
           "    delete {-lobby::extras::*}"]
    for b in paleta:
        out.append('    add "%s" to {-lobby::paleta::*}' % b)
    for nome, dic in (("dados", blocos), ("extras", extras)):
        pedacos, atual = [], []
        for (b, y, z, x1, x2) in corridas(dic):
            atual.append("%d,%d,%d,%d,%d" % (idx[b], y, z, x1, x2))
            if len(atual) == 60:
                pedacos.append(";".join(atual))
                atual = []
        if atual:
            pedacos.append(";".join(atual))
        for p in pedacos:
            out.append('    add "%s" to {-lobby::%s::*}' % (p, nome))
    return "\n".join(out) + "\n"


def preview(arq, achatar=0.5):
    """Desenha uma vista isométrica simples (achatar menor = câmera mais baixa)."""
    from PIL import Image, ImageDraw
    cores = {
        "waxed_cut_copper": (196, 108, 72), "waxed_copper_block": (205, 120, 82),
        "waxed_exposed_cut_copper": (163, 126, 104), "waxed_weathered_cut_copper": (98, 154, 120),
        "dark_oak_planks": (66, 43, 20), "spruce_planks": (114, 84, 48),
        "polished_deepslate": (72, 72, 74), "polished_blackstone_bricks": (48, 42, 48),
        "gold_block": (246, 208, 61), "bricks": (150, 86, 70), "orange_stained_glass": (230, 140, 50),
        "glass": (190, 225, 235), "lightning_rod": (205, 120, 82), "chain": (60, 64, 72),
        "lantern": (255, 200, 90), "hay_block": (180, 150, 20), "campfire": (255, 120, 30),
        "brown_wool": (114, 72, 40), "orange_terracotta": (162, 84, 38),
        "stripped_dark_oak_log": (96, 76, 50), "dark_oak_fence": (66, 43, 20),
        "light_weighted_pressure_plate": (255, 220, 80), "blast_furnace": (90, 90, 95),
    }
    todos = dict(blocos)
    todos.update(extras)
    S = 18
    W, H = 1400, 1400
    img = Image.new("RGB", (W, H), (135, 190, 235))
    dr = ImageDraw.Draw(img)
    ox, oy = W // 2, H // 2 + 120

    def proj(x, y, z):
        return ox + (x - z) * S * 0.87, oy + (x + z) * S * achatar - y * S

    def tom(c, f):
        return tuple(max(0, min(255, int(v * f))) for v in c)

    for (x, y, z) in sorted(todos, key=lambda p: (p[0] + p[2], p[1])):
        c = cores.get(todos[(x, y, z)].split("[")[0], (255, 0, 255))
        faces = (
            ([(x, y + 1, z), (x + 1, y + 1, z), (x + 1, y + 1, z + 1), (x, y + 1, z + 1)], 1.1),
            ([(x, y + 1, z + 1), (x + 1, y + 1, z + 1), (x + 1, y, z + 1), (x, y, z + 1)], 0.72),
            ([(x + 1, y + 1, z), (x + 1, y + 1, z + 1), (x + 1, y, z + 1), (x + 1, y, z)], 0.88),
        )
        for pts, f in faces:
            dr.polygon([proj(*q) for q in pts], fill=tom(c, f), outline=tom(c, f * 0.85))
    img = img.crop(img.getbbox() if False else (0, 0, W, H))
    img.save(arq)


if __name__ == "__main__":
    if "--preview" in sys.argv:
        base = sys.argv[sys.argv.index("--preview") + 1]
        preview(base)
        preview(base.replace(".png", "_baixo.png"), achatar=0.25)
    total = len(blocos) + len(extras)
    print("blocos:", total, "| corridas:", len(corridas(blocos)) + len(corridas(extras)),
          "| paleta:", len(set(blocos.values()) | set(extras.values())))
    if "--so-preview" not in sys.argv:
        txt = SK.read_text(encoding="utf-8")
        a = txt.index("# >>> DADOS")
        b = txt.index("# <<< DADOS")
        a = txt.index("\n", a) + 1
        SK.write_text(txt[:a] + gerar_sk() + txt[b:], encoding="utf-8")
        print("lobby.sk atualizado")
