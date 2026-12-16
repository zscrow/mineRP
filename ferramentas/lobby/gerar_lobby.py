#!/usr/bin/env python3
"""
Gera o Lobby do servidor: uma ilha flutuante acima das nuvens, com vila de
casinhas de telhado de cobre oxidado, torre sobre um pináculo de rocha,
árvores grandes, cachoeira, ilhas menores ligadas por pontes, roda d'água
e um pequeno dirigível steampunk atracado na doca.

Os dados são gravados dentro de plugins/Skript/scripts/lobby.sk
(entre as marcas >>> DADOS / <<< DADOS).

Uso:
    python3 ferramentas/lobby/gerar_lobby.py                 # atualiza o lobby.sk
    python3 ferramentas/lobby/gerar_lobby.py --preview x.png # também desenha a prévia
    python3 ferramentas/lobby/gerar_lobby.py --so-preview --preview x.png

Coordenadas relativas ao centro do lobby (onde os jogadores aparecem):
    x = leste, z = sul, y = cima. O chão da praça fica em y = 0.
"""
import math
import sys
from pathlib import Path

RAIZ = Path(__file__).resolve().parents[2]
SK = RAIZ / "plugins" / "Skript" / "scripts" / "lobby.sk"

blocos = {}      # (x, y, z) -> bloco
extras = {}      # blocos que precisam de apoio: colocados por último, removidos primeiro


def put(x, y, z, b):
    blocos[(x, y, z)] = b
    extras.pop((x, y, z), None)


def put_extra(x, y, z, b):
    extras[(x, y, z)] = b
    blocos.pop((x, y, z), None)


def get(x, y, z):
    return blocos.get((x, y, z)) or extras.get((x, y, z))


def apagar(x, y, z):
    blocos.pop((x, y, z), None)
    extras.pop((x, y, z), None)


# ---------------------------------------------------------------- ruído (aleatório, mas sempre igual)
def rnd(*k):
    h = 2166136261
    for v in k:
        h = ((h ^ (int(v) & 0xffffffff)) * 16777619) & 0xffffffff
    h ^= h >> 15
    h = (h * 2246822519) & 0xffffffff
    h ^= h >> 13
    return (h & 0xffffff) / 0xffffff          # 0..1


def ruido(x, z, escala, semente):
    gx, gz = x / escala, z / escala
    x0, z0 = math.floor(gx), math.floor(gz)
    fx, fz = gx - x0, gz - z0
    fx, fz = fx * fx * (3 - 2 * fx), fz * fz * (3 - 2 * fz)

    def v(a, b):
        return rnd(a, b, semente) * 2 - 1
    a = v(x0, z0) + (v(x0 + 1, z0) - v(x0, z0)) * fx
    b = v(x0, z0 + 1) + (v(x0 + 1, z0 + 1) - v(x0, z0 + 1)) * fx
    return a + (b - a) * fz                     # -1..1


def fbm(x, z, escala, semente):
    return ruido(x, z, escala, semente) * 0.7 + ruido(x, z, escala / 2.3, semente + 7) * 0.3


def suave(a, b, t):
    t = max(0.0, min(1.0, (t - a) / (b - a)))
    return t * t * (3 - 2 * t)


# ---------------------------------------------------------------- ilhas
topo = {}        # (x, z) -> altura do chão (y do bloco de grama)
solido = set()   # voxels de terra/pedra das ilhas


def ilha(cx, cz, raio, prof, semente, plano=None):
    """Cria uma ilha flutuante. plano = (px, pz, raio): área deixada plana em y=0."""
    n = int(raio * 1.5) + 2
    for x in range(cx - n, cx + n + 1):
        for z in range(cz - n, cz + n + 1):
            dx, dz = x - cx, z - cz
            r = math.hypot(dx, dz)
            borda = raio * (1 + 0.28 * fbm(x, z, 9, semente))
            if r > borda:
                continue
            t = r / borda
            h = round(1.6 * fbm(x, z, 7, semente + 1) - 1.5 * suave(0.75, 1.0, t))
            if plano:
                d = math.hypot(x - plano[0], z - plano[1])
                h = round(h * suave(plano[2], plano[2] + 5, d))
            fundo = h - 3 - prof * (1 - t ** 1.6) * (0.85 + 0.3 * (fbm(x, z, 4, semente + 2) + 1) / 2)
            fundo = math.floor(fundo)
            if (x, z) in topo:
                h = max(h, topo[(x, z)])
            topo[(x, z)] = h
            for y in range(fundo, h + 1):
                solido.add((x, y, z))


def pinaculo(cx, cz, altura, raio, semente):
    """Rocha alta (onde fica a torre). Retorna o y do topo."""
    for y in range(-2, altura + 1):
        t = y / altura
        r = raio * (1 - 0.3 * t) + (1.2 if y >= altura - 1 else 0)
        n = int(r) + 3
        for x in range(cx - n, cx + n + 1):
            for z in range(cz - n, cz + n + 1):
                if math.hypot(x - cx, z - cz) <= r * (1 + 0.22 * ruido(x + y * 3, z, 3.5, semente)):
                    solido.add((x, y, z))
                    if y > topo.get((x, z), -99):
                        topo[(x, z)] = y
    return altura


ilha(0, 0, 25, 24, 11, plano=(0, -2, 9))
ilha(35, -7, 8, 11, 23, plano=(35, -7, 4))
ilha(-34, 5, 7.5, 10, 31, plano=(-34, 5, 4))
ilha(-14, 31, 4.5, 7, 41)                     # ilhota decorativa
ilha(22, 27, 3.5, 6, 47)                      # ilhota decorativa
PIN_X, PIN_Z = 0, -18
PIN_TOPO = pinaculo(PIN_X, PIN_Z, 17, 7.5, 53)

PEDRAS = ("stone", "andesite", "tuff", "cobblestone", "stone", "andesite")
for (x, y, z) in solido:
    h = topo[(x, z)]
    viz = [(x + 1, y, z), (x - 1, y, z), (x, y + 1, z), (x, y - 1, z), (x, y, z + 1), (x, y, z - 1)]
    exposto = any(v not in solido for v in viz)
    if not exposto and y < h - 2:
        continue                       # miolo da ilha: fica oco, ninguém vê
    if y == h and (x, y + 1, z) not in solido:
        b = "grass_block"
    elif y >= h - 2 and (x, y + 1, z) in solido and h - y <= 2 and y > -3:
        b = "dirt" if rnd(x, y, z, 1) > 0.25 else "rooted_dirt"
    else:
        r = rnd(x, y, z, 2)
        if r < 0.1 and y > -12:
            b = "mossy_cobblestone"
        elif r < 0.16:
            b = "moss_block" if y > -8 else "deepslate"
        else:
            b = PEDRAS[int(rnd(x // 2, y // 2, z // 2, 3) * len(PEDRAS))]
            if y < -16 and r > 0.6:
                b = "deepslate"
    put(x, y, z, b)
# raízes e musgo pendurados embaixo das ilhas
for (x, y, z) in list(blocos):
    if (x, y - 1, z) not in solido and (x, y, z) in solido and y < topo[(x, z)] - 1:
        r = rnd(x, y, z, 5)
        if r < 0.07:
            put_extra(x, y - 1, z, "hanging_roots")


def chao(x, z):
    return topo.get((x, z))


# ---------------------------------------------------------------- caminhos e praça
def pavimentar(x, z, b="dirt_path"):
    h = chao(x, z)
    if h is not None and get(x, h, z) == "grass_block":
        put(x, h, z, b)


PRACA = (0, -2, 8.5)
for x in range(-9, 10):
    for z in range(-11, 8):
        d = math.hypot(x - PRACA[0], z - PRACA[1])
        if d <= PRACA[2] and chao(x, z) == 0:
            if d > PRACA[2] - 1:
                put(x, 0, z, "polished_andesite")
            else:
                put(x, 0, z, "stone_bricks" if rnd(x, z, 9) > 0.2 else "mossy_stone_bricks")


def linha(x1, z1, x2, z2, larg=1, b="dirt_path"):
    n = max(abs(x2 - x1), abs(z2 - z1))
    pts = []
    for i in range(n + 1):
        x = round(x1 + (x2 - x1) * i / max(n, 1))
        z = round(z1 + (z2 - z1) * i / max(n, 1))
        for ox in range(-larg, larg + 1):
            for oz in range(-larg, larg + 1):
                if abs(ox) + abs(oz) <= larg:
                    pavimentar(x + ox, z + oz, b)
        pts.append((x, z))
    return pts


# ---------------------------------------------------------------- casas
def janela_ou_parede(i, comp):
    return 1 < i < comp - 2 and i % 2 == 0


def casa(x0, z0, w, d, porta, semente, andares=1, parede="birch_planks", base="cobblestone",
         chamine=True):
    """Casa retangular com telhado de duas águas de cobre oxidado.
    w = largura em x, d = profundidade em z, porta = 'north'|'south'|'east'|'west'."""
    x1, z1 = x0 + w - 1, z0 + d - 1
    piso = max(chao(x, z) if chao(x, z) is not None else -99
               for x in range(x0, x1 + 1) for z in range(z0, z1 + 1))
    # fundação até o chão
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            h = chao(x, z)
            y = piso
            fundo = (h if h is not None else piso - 4)
            while y > fundo - 1 or y == piso:
                if get(x, y, z) in ("grass_block", "dirt_path") and y < piso:
                    break
                put(x, y, z, base if (x in (x0, x1) or z in (z0, z1)) else "spruce_planks")
                y -= 1
                if y < piso - 6:
                    break
            for yy in range(piso + 1, piso + 40):
                if (x, yy, z) in blocos and blocos[(x, yy, z)] in ("grass_block", "dirt", "stone"):
                    apagar(x, yy, z)
    alt = 4 * andares
    for y in range(piso + 1, piso + alt + 1):
        nivel = (y - piso - 1) % 4          # 0..3 dentro do andar
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                borda_x, borda_z = x in (x0, x1), z in (z0, z1)
                if not (borda_x or borda_z):
                    continue
                if borda_x and borda_z:
                    put(x, y, z, "stripped_spruce_log")
                    continue
                if nivel == 3:
                    put(x, y, z, "stripped_spruce_log[axis=%s]" % ("z" if borda_x else "x"))
                    continue
                i = (z - z0) if borda_x else (x - x0)
                comp = d if borda_x else w
                if y <= piso + 4 and andares > 1 or andares == 1 and False:
                    pass
                mat = base if (y == piso + 1 and andares == 1) else parede
                if andares > 1 and y <= piso + 4:
                    mat = "stone_bricks"
                if nivel in (1, 2) and janela_ou_parede(i, comp):
                    put(x, y, z, "PAINEL")
                else:
                    put(x, y, z, mat)
    # porta
    cxp, czp = (x0 + x1) // 2, (z0 + z1) // 2
    pos = {"north": (cxp, z0), "south": (cxp, z1), "west": (x0, czp), "east": (x1, czp)}[porta]
    put_extra(pos[0], piso + 1, pos[1], "spruce_door[facing=%s,half=lower,hinge=left]" % porta)
    put_extra(pos[0], piso + 2, pos[1], "spruce_door[facing=%s,half=upper,hinge=left]" % porta)
    dxp, dzp = {"north": (0, -1), "south": (0, 1), "west": (-1, 0), "east": (1, 0)}[porta]
    # lanterna ao lado da porta
    lx, lz = pos[0] + (1 if dxp == 0 else 0), pos[1] + (1 if dzp == 0 else 0)
    put_extra(lx + dxp, piso + 3, lz + dzp, "lantern")
    put(lx + dxp, piso + 2, lz + dzp, "spruce_fence")
    put(lx + dxp, piso + 1, lz + dzp, "spruce_fence")
    # lustre dentro
    put_extra(cxp, piso + alt, czp, "lantern[hanging=true]")
    # telhado: cumeeira ao longo do lado maior
    topo_casa = piso + alt
    if w >= d:      # cumeeira em x: caídas para norte e sul
        a, b_ = z0 - 1, z1 + 1
        k = 0
        while a <= b_:
            y = topo_casa + 1 + k
            for x in range(x0 - 1, x1 + 2):
                if a == b_:
                    put(x, y, a, "waxed_oxidized_cut_copper")
                else:
                    put(x, y, a, "waxed_oxidized_cut_copper_stairs[facing=south]")
                    put(x, y, b_, "waxed_oxidized_cut_copper_stairs[facing=north]")
            # empena (parede triangular)
            for z in range(a + 1, b_):
                if z0 <= z <= z1:
                    for x in (x0, x1):
                        put(x, y, z, parede)
            if a + 1 == b_:
                for x in range(x0 - 1, x1 + 2):
                    put(x, y + 1, a, "waxed_oxidized_cut_copper_slab")
                    put(x, y + 1, b_, "waxed_oxidized_cut_copper_slab")
            a, b_, k = a + 1, b_ - 1, k + 1
    else:           # cumeeira em z
        a, b_ = x0 - 1, x1 + 1
        k = 0
        while a <= b_:
            y = topo_casa + 1 + k
            for z in range(z0 - 1, z1 + 2):
                if a == b_:
                    put(a, y, z, "waxed_oxidized_cut_copper")
                else:
                    put(a, y, z, "waxed_oxidized_cut_copper_stairs[facing=east]")
                    put(b_, y, z, "waxed_oxidized_cut_copper_stairs[facing=west]")
            for x in range(a + 1, b_):
                if x0 <= x <= x1:
                    for z in (z0, z1):
                        put(x, y, z, parede)
            if a + 1 == b_:
                for z in range(z0 - 1, z1 + 2):
                    put(a, y + 1, z, "waxed_oxidized_cut_copper_slab")
                    put(b_, y + 1, z, "waxed_oxidized_cut_copper_slab")
            a, b_, k = a + 1, b_ - 1, k + 1
    if chamine:
        chx, chz = (x1 - 1, z0 + 1) if rnd(semente, 1) > 0.5 else (x0 + 1, z1 - 1)
        y = topo_casa + 1
        while get(chx, y, chz) is not None or y <= topo_casa + 4:
            put(chx, y, chz, "bricks")
            y += 1
        put(chx, y, chz, "bricks")
        put(chx, y + 1, chz, "campfire[signal_fire=false]")
    return piso, pos, (dxp, dzp)


# ---------------------------------------------------------------- torre sobre o pináculo
def torre(cx, cz, piso):
    meia = 4
    for x in range(cx - meia - 1, cx + meia + 2):
        for z in range(cz - meia - 1, cz + meia + 2):
            put(x, piso, z, "stone_bricks")
            topo[(x, z)] = max(topo.get((x, z), piso), piso)
            for yy in range(piso + 1, piso + 4):
                if (x, yy, z) in solido:
                    apagar(x, yy, z)
    casa(cx - meia, cz - meia, 9, 9, "south", 99, andares=3, chamine=False)
    # o telhado de duas águas da casa vira um telhado alto: põe um pináculo de cobre
    yt = max(y for (x, y, z) in blocos if x == cx and z == cz)
    for k in range(1, 4):
        put(cx, yt + k, cz, "waxed_oxidized_copper")
    put(cx, yt + 4, cz, "lightning_rod")
    # relógio/engrenagem na fachada sul
    gz = cz + meia + 1
    gy = piso + 9
    for dx in range(-3, 4):
        for dy in range(-3, 4):
            r = math.hypot(dx, dy)
            if r <= 1.2:
                b = "gold_block"
            elif 2.0 < r <= 3.0:
                b = "waxed_copper_block" if int((math.degrees(math.atan2(dy, dx)) % 360) // 30) % 2 == 0 \
                    else "waxed_cut_copper"
            elif r <= 2.0 and (dx == 0 or dy == 0):
                b = "waxed_cut_copper"
            else:
                continue
            put(cx + dx, gy + dy, gz, b)
    # varanda com cerca em volta
    for x in range(cx - meia - 1, cx + meia + 2):
        for z in range(cz - meia - 1, cz + meia + 2):
            if x in (cx - meia - 1, cx + meia + 1) or z in (cz - meia - 1, cz + meia + 1):
                if not (z == cz + meia + 1 and abs(x - cx) <= 1):
                    put(x, piso + 1, z, "CERCA_spruce")


# ---------------------------------------------------------------- árvores
FOLHAS = ("oak_leaves[persistent=true]", "oak_leaves[persistent=true]",
          "azalea_leaves[persistent=true]", "flowering_azalea_leaves[persistent=true]")


def copa(cx, cy, cz, rx, ry, semente):
    n = int(rx) + 1
    for x in range(cx - n, cx + n + 1):
        for z in range(cz - n, cz + n + 1):
            for y in range(cy - int(ry) - 1, cy + int(ry) + 2):
                e = ((x - cx) / rx) ** 2 + ((z - cz) / rx) ** 2 + ((y - cy) / ry) ** 2
                e += 0.35 * ruido(x + y * 5, z, 2.2, semente)
                if e <= 1 and get(x, y, z) is None:
                    put(x, y, z, FOLHAS[int(rnd(x, y, z, semente) * len(FOLHAS))])


def arvore(x, z, semente, alt=None):
    h = chao(x, z)
    if h is None:
        return
    alt = alt or 7 + int(rnd(semente, 1) * 4)
    tx, tz = x, z
    lx = 1 if rnd(semente, 2) > 0.5 else -1
    for i in range(1, alt + 1):
        if i in (alt // 2, alt - 2) and rnd(semente, i) > 0.4:
            tx += lx
        put(tx, h + i, tz, "dark_oak_log")
        if i == 1 and (tx, tz) == (x, z):
            for (ox, oz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if rnd(semente, ox, oz) > 0.45 and chao(x + ox, z + oz) is not None:
                    put(x + ox, h + 1, z + oz, "dark_oak_log")
    copa(tx, h + alt + 1, tz, 4.6, 2.0, semente)
    # galhos com copas menores
    for g in range(2):
        ang = rnd(semente, g, 9) * 6.283
        gx, gz = tx, tz
        gy = h + alt - 2 - g
        for k in range(1, 4):
            gx = tx + round(math.cos(ang) * k)
            gz = tz + round(math.sin(ang) * k)
            eixo = "x" if abs(math.cos(ang)) > abs(math.sin(ang)) else "z"
            put(gx, gy + (k // 2), gz, "dark_oak_log[axis=%s]" % eixo)
        copa(gx, gy + 2, gz, 3.0, 1.5, semente + g)


# ---------------------------------------------------------------- monta a vila
# praça: fonte e poste de luz
FONTE = (0, -6)
for x in range(-3, 4):
    for z in range(-3, 4):
        d = math.hypot(x, z)
        X, Z = FONTE[0] + x, FONTE[1] + z
        if d <= 3.2:
            put(X, -1, Z, "stone_bricks")
            if d > 2.2:
                put(X, 0, Z, "stone_brick_wall" if False else "chiseled_stone_bricks")
            else:
                put_extra(X, 0, Z, "water")
put(FONTE[0], 0, FONTE[1], "waxed_copper_block")
for y in range(1, 4):
    put(FONTE[0], y, FONTE[1], "waxed_cut_copper" if y < 3 else "waxed_copper_block")
put_extra(FONTE[0], 4, FONTE[1], "lantern")
for (ox, oz) in ((1, 0), (-1, 0), (0, 1), (0, -1)):
    put(FONTE[0] + ox, 3, FONTE[1] + oz, "waxed_cut_copper")

# casas
PORTAS = []
p = casa(12, -1, 7, 6, "west", 1)
PORTAS.append(p)
p = casa(-19, -4, 6, 7, "east", 2)
PORTAS.append(p)
p = casa(-14, 10, 7, 6, "north", 3)
PORTAS.append(p)
p = casa(8, 9, 6, 6, "north", 4, parede="spruce_planks")
PORTAS.append(p)
p_sat = casa(33, -10, 6, 6, "west", 5)
torre(PIN_X, PIN_Z, PIN_TOPO + 1)

# caminhos da praça até as portas
for (piso, (px, pz), (dx, dz)) in PORTAS:
    linha(px + dx * 2, pz + dz * 2, round(px * 0.35), round(pz * 0.35) - 1, larg=1)
# caminho até a doca sul e às pontes
linha(0, 6, 0, 26, larg=1)
linha(7, -7, 30, -7, larg=1)
linha(-7, 5, -30, 5, larg=1)
linha(33 - 2, -7, 33 - 2, -7)
# escada de pedra até a torre (do lado sul do pináculo)
for i in range(PIN_TOPO + 1):
    z = PIN_Z + 9 - (i // 1) // 2
    for x in (-1, 0, 1):
        y = i
        zz = PIN_Z + 14 - i // 1 if False else None
# rampa em zigue-zague no pináculo: degraus de pedra contornando a rocha
ang0 = math.pi / 2
for i in range(PIN_TOPO * 3 + 1):
    t = i / (PIN_TOPO * 3)
    y = round(t * PIN_TOPO)
    ang = ang0 - t * math.pi * 1.6
    r = 7.5 * (1 - 0.3 * (y / PIN_TOPO)) + 1.6
    x = PIN_X + round(math.cos(ang) * r)
    z = PIN_Z + round(math.sin(ang) * r)
    for (ox, oz) in ((0, 0), (round(math.cos(ang)), round(math.sin(ang)))):
        put(x + ox, y, z + oz, "stone_bricks" if rnd(i, ox) > 0.25 else "mossy_stone_bricks")
        for yy in (y + 1, y + 2, y + 3):
            if (x + ox, yy, z + oz) in blocos and blocos[(x + ox, yy, z + oz)] not in ("CERCA_spruce",):
                b = blocos[(x + ox, yy, z + oz)]
                if b in PEDRAS or b in ("grass_block", "dirt", "rooted_dirt", "mossy_cobblestone",
                                        "moss_block", "deepslate"):
                    apagar(x + ox, yy, z + oz)

# ---------------------------------------------------------------- pontes
def ponte(x1, x2, z, y=0):
    """Ponte de madeira ao longo de x (z fixo), com cordas e lanternas."""
    passo = 1 if x2 > x1 else -1
    for x in range(x1, x2 + passo, passo):
        for oz in (-1, 0, 1):
            if get(x, y, z + oz) in (None, "grass_block", "dirt_path"):
                if chao(x, z + oz) is None or chao(x, z + oz) < y:
                    put(x, y, z + oz, "spruce_planks" if oz == 0 or (x % 2) else "stripped_spruce_log[axis=x]")
        for oz in (-2, 2):
            if chao(x, z + oz) is None or chao(x, z + oz) < y:
                if get(x, y, z + oz) is None:
                    put(x, y, z + oz, "stripped_spruce_log[axis=x]")
                put(x, y + 1, z + oz, "CERCA_spruce")
                if x % 6 == 0:
                    put(x, y + 1, z + oz, "stripped_spruce_log")
                    put_extra(x, y + 2, z + oz, "lantern")
                    put(x, y - 1, z + oz, "chain")
                    put(x, y - 2, z + oz, "chain")


def borda_em(x_ini, z, passo):
    """Acha o primeiro x (andando de x_ini) onde a ilha acaba."""
    x = x_ini
    while chao(x, z) is not None:
        x += passo
    return x


ponte(borda_em(10, -7, 1) - 2, borda_em(35, -7, -1) + 2, -7)
ponte(borda_em(-10, 5, -1) + 2, borda_em(-34, 5, 1) - 2, 5)

# ---------------------------------------------------------------- docas de embarque
PLACAS = []


def doca(x, z0, comp, eixo, sentido):
    """Doca saindo da ilha. eixo 'z' ou 'x'; sentido +1/-1."""
    def P(a, o):          # a = avanço, o = lateral
        return (x + o, z0 + sentido * a) if eixo == "z" else (x + sentido * a, z0 + o)
    for a in range(0, comp + 1):
        for o in range(-2, 3):
            px, pz = P(a, o)
            if chao(px, pz) is not None and chao(px, pz) >= 0:
                continue
            put(px, 0, pz, "waxed_cut_copper" if abs(o) == 2 or a == comp else "spruce_planks")
            if abs(o) == 2 and a != comp - 2:
                put(px, 1, pz, "CERCA_spruce")
            if a == comp:
                put(px, 1, pz, "CERCA_spruce")
        if a % 3 == 0:
            for o in (-2, 2):
                px, pz = P(a, o)
                if chao(px, pz) is None:
                    put(px, -1, pz, "stripped_spruce_log")
                    put(px, -2, pz, "chain")
    # arco e placa dourada
    a = comp - 2
    for o in (-2, 2):
        px, pz = P(a, o)
        for y in range(1, 5):
            put(px, y, pz, "waxed_copper_block")
    for o in range(-2, 3):
        px, pz = P(a, o)
        put(px, 5, pz, "waxed_cut_copper")
    px, pz = P(a, 0)
    put(px, 6, pz, "lightning_rod")
    put_extra(px, 4, pz, "lantern[hanging=true]")
    put(px, 0, pz, "gold_block")
    put_extra(px, 1, pz, "light_weighted_pressure_plate")
    PLACAS.append((px, 1, pz))
    return P


fim_sul = max(z for (x, z) in topo if abs(x) <= 2 and topo[(x, z)] >= -3 and z > 0)
# o dirigível fica ao leste da doca sul, deitado no eixo x, sem encostar na ilha
AX, AY = 14, 0
AZ = max(z for (x, z) in topo if 3 <= x <= 25 and z > 0) + 6
doca(0, fim_sul - 1, AZ - fim_sul + 4, "z", 1)
fim_oeste = min(x for (x, z) in topo if z == 5 and x < -25)
doca(fim_oeste + 1, 5, 8, "x", -1)

# ---------------------------------------------------------------- dirigível atracado na doca sul
for x in range(-10, 11):
    for z in range(-4, 5):
        for y in range(-4, 1):
            e = (x / 9.6) ** 2 + (z / 3.6) ** 2 + (y / 3.8) ** 2
            if e <= 1:
                X, Y, Z = AX + x, AY + y, AZ + z
                if y == 0:
                    put(X, Y, Z, "spruce_planks")
                else:
                    ei = (x / 8.6) ** 2 + (z / 2.6) ** 2 + (y / 2.8) ** 2
                    if ei > 1:
                        put(X, Y, Z, "waxed_cut_copper" if y == -1 else "dark_oak_planks")
conves = [(x, z) for (x, y, z) in list(blocos) if y == AY and blocos[(x, y, z)] == "spruce_planks"
          and abs(x - AX) <= 10 and abs(z - AZ) <= 4]
cset = set(conves)
for (x, z) in conves:
    if any((x + a, z + b) not in cset for a in (-1, 0, 1) for b in (-1, 0, 1)):
        put(x, AY + 1, z, "CERCA_dark_oak")
# prancha da doca até o dirigível
xs = min(x for (x, z) in conves if z == AZ)
for x in range(3, xs + 1):
    put(x, AY, AZ, "spruce_planks")
    apagar(x, AY + 1, AZ)
for x in (2, 3):
    apagar(x, 1, AZ)
# casa do leme na popa (oeste... leste)
for x in range(AX + 4, AX + 7):
    for z in range(AZ - 1, AZ + 2):
        for y in range(AY + 1, AY + 4):
            if x in (AX + 4, AX + 6) or z in (AZ - 1, AZ + 1):
                put(x, y, z, "spruce_planks" if y != AY + 2 else "glass")
    for z in range(AZ - 2, AZ + 3):
        put(x, AY + 4, z, "waxed_oxidized_cut_copper")
for x in range(AX + 3, AX + 8):
    put(x, AY + 4, AZ - 2, "waxed_oxidized_cut_copper")
    put(x, AY + 4, AZ + 2, "waxed_oxidized_cut_copper")
apagar(AX + 4, AY + 1, AZ)
apagar(AX + 4, AY + 2, AZ)
# balão
BY = AY + 11
for x in range(-13, 14):
    for z in range(-6, 7):
        for y in range(-6, 7):
            e = (x / 12.5) ** 2 + (z / 5.4) ** 2 + (y / 5.4) ** 2
            ei = (x / 11.3) ** 2 + (z / 4.2) ** 2 + (y / 4.2) ** 2
            if e <= 1 and ei > 1:
                b = "waxed_cut_copper" if x % 4 == 0 or y == 0 else "brown_wool"
                put(AX + x, BY + y, AZ + z, b)
for (ox, oz) in ((-6, -2), (-6, 2), (6, -2), (6, 2)):
    y = AY + 1
    while get(AX + ox, y, AZ + oz) is None or get(AX + ox, y, AZ + oz).startswith("CERCA"):
        put(AX + ox, y, AZ + oz, "chain")
        y += 1
# hélice na popa (lado leste)
put(AX + 13, BY, AZ, "waxed_copper_block")
put(AX + 14, BY, AZ, "stripped_dark_oak_log[axis=x]")
for k in range(1, 4):
    for (a_, b_) in ((0, k), (0, -k), (k, 0), (-k, 0)):
        put(AX + 15, BY + b_, AZ + a_, "spruce_planks")
# chaminé
for y in range(AY + 1, AY + 4):
    put(AX - 4, y, AZ, "bricks")
put(AX - 4, AY + 4, AZ, "campfire[signal_fire=true]")

# ---------------------------------------------------------------- roda d'água na ilha leste + cachoeira
WX, WZ = 35, -7
fim_s = max(z for (x, z) in topo if x == WX and z > WZ)
rz = fim_s + 1
ry = -3
for dx in range(-6, 7):
    for dy in range(-6, 7):
        r = math.hypot(dx, dy)
        a = math.degrees(math.atan2(dy, dx)) % 360
        b = None
        if r <= 1.3:
            b = "stripped_spruce_log[axis=z]"
        elif 4.2 < r <= 5.2:
            b = "waxed_copper_block" if int(a // 20) % 2 == 0 else "spruce_planks"
        elif 5.2 < r <= 6.3 and int(a // 22.5) % 2 == 0:
            b = "spruce_planks"
        elif r <= 4.2 and (dx == 0 or dy == 0 or abs(dx) == abs(dy)):
            b = "stripped_spruce_log"
        if b:
            put(WX + dx, ry + dy, rz + 1, b)
for z in range(fim_s - 1, rz + 1):
    put(WX, ry, z, "stripped_spruce_log[axis=z]")
# cachoeira de vidro azul caindo da ilha leste perto da roda
cx_c = WX - 4
for y in range(1, -16, -1):
    for ox in (0, 1):
        put(cx_c + ox, y, rz, "light_blue_stained_glass" if rnd(ox, y, 3) > 0.45 else "blue_stained_glass")
put_extra(cx_c, 1, rz - 1, "water") if False else None
for ox in (-1, 0, 1, 2):
    for oz in (-2, -1):
        X, Z = cx_c + ox, rz + oz
        if chao(X, Z) is not None:
            put(X, chao(X, Z), Z, "chiseled_stone_bricks" if ox in (-1, 2) or oz == -2 else "light_blue_stained_glass")

# ---------------------------------------------------------------- cachoeira grande na ilha principal
ang = math.radians(135)       # sudoeste
r = 0
while chao(round(math.cos(ang) * (r + 1)), round(math.sin(ang) * (r + 1))) is not None:
    r += 1
fx, fz = round(math.cos(ang) * r), round(math.sin(ang) * r)
fundo_ilha = min(y for (x, y, z) in solido if abs(x - fx) <= 2 and abs(z - fz) <= 2)
for y in range(chao(fx, fz), fundo_ilha - 14, -1):
    for ox in (0, 1, 2):
        X, Z = fx + ox - 1, fz + 1
        if get(X, y, Z) is None:
            put(X, y, Z, "light_blue_stained_glass" if rnd(ox, y, 7) > 0.4 else "blue_stained_glass")
# riacho de vidro até a cachoeira
for k in range(0, 6):
    X = round(math.cos(ang) * (r - k))
    Z = round(math.sin(ang) * (r - k))
    for ox in (0, 1, 2):
        if chao(X + ox - 1, Z) is not None and chao(X + ox - 1, Z) == chao(X, Z):
            put(X + ox - 1, chao(X, Z), Z, "light_blue_stained_glass")

# ---------------------------------------------------------------- árvores
for i, (x, z) in enumerate(((-10, -12), (12, -14), (-20, 9), (19, 8), (-5, 17), (14, 18),
                            (-22, -10), (6, -24), (-9, -25), (37, -2), (-34, 2), (-14, 31),
                            (22, 27), (-18, 20), (21, -6))):
    if chao(x, z) is not None and get(x, chao(x, z) + 1, z) is None:
        arvore(x, z, 100 + i)

# ---------------------------------------------------------------- postes de luz ao longo dos caminhos
for (x, z) in ((3, 10), (-3, 18), (3, 22), (9, -9), (17, -9), (-9, 7), (-17, 7), (-24, 3), (24, -5)):
    h = chao(x, z)
    if h is not None and get(x, h + 1, z) is None:
        put(x, h + 1, z, "spruce_fence")
        put(x, h + 2, z, "spruce_fence")
        put_extra(x, h + 3, z, "lantern")
# postes da praça
for (x, z) in ((6, -6), (-6, -6), (6, 3), (-6, 3)):
    put(x, 1, z, "waxed_copper_block")
    put(x, 2, z, "spruce_fence")
    put_extra(x, 3, z, "lantern")
# bancos e barris na praça
for (x, z, f) in ((3, -9, "south"), (-3, -9, "south")):
    put(x, 1, z, "spruce_stairs[facing=%s]" % ("north" if f == "south" else "south"))
for (x, z) in ((8, 1), (-8, 1), (7, -4)):
    put(x, 1, z, "barrel[facing=up]")

# ---------------------------------------------------------------- flores e grama
FLORES = ("grass", "grass", "grass", "grass", "grass", "grass", "poppy", "dandelion", "cornflower", "oxeye_daisy",
          "azure_bluet", "allium")
for (x, z), h in list(topo.items()):
    if get(x, h, z) == "grass_block" and get(x, h + 1, z) is None:
        r = rnd(x, z, 77)
        if r < 0.16:
            put_extra(x, h + 1, z, FLORES[int(rnd(x, z, 78) * len(FLORES))])
        elif r < 0.185:
            put(x, h + 1, z, "azalea_leaves[persistent=true]")      # arbusto

# ---------------------------------------------------------------- cercas e vidros: calcula as ligações
NAO_CHEIOS = ("chain", "lantern", "lightning_rod", "campfire", "light_weighted_pressure_plate",
              "CERCA", "PAINEL", "water", "grass", "poppy", "dandelion", "cornflower", "oxeye_daisy",
              "azure_bluet", "allium", "hanging_roots", "spruce_door", "spruce_fence", "spruce_stairs",
              "waxed_oxidized_cut_copper_stairs", "waxed_oxidized_cut_copper_slab")


def liga(p, tipo):
    b = get(*p)
    if b is None:
        return False
    if b.startswith(tipo) or (tipo == "CERCA" and b.startswith("spruce_fence")):
        return True
    return not b.startswith(NAO_CHEIOS)


for (x, y, z), b in list(blocos.items()):
    if b.startswith("CERCA") or b == "PAINEL" or b == "spruce_fence":
        tipo = "PAINEL" if b == "PAINEL" else "CERCA"
        st = "east=%s,north=%s,south=%s,west=%s" % tuple(
            str(liga(p, tipo)).lower() for p in ((x + 1, y, z), (x, y, z - 1), (x, y, z + 1), (x - 1, y, z)))
        if b == "PAINEL":
            nome = "glass_pane"
        elif b == "CERCA_dark_oak":
            nome = "dark_oak_fence"
        else:
            nome = "spruce_fence"
        blocos[(x, y, z)] = "%s[%s]" % (nome, st)

# o lugar onde o jogador aparece precisa estar livre
for y in (1, 2):
    apagar(0, y, 0)
assert get(0, 0, 0) is not None, "sem chão no spawn"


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
            if len(atual) == 80:
                pedacos.append(";".join(atual))
                atual = []
        if atual:
            pedacos.append(";".join(atual))
        for p in pedacos:
            out.append('    add "%s" to {-lobby::%s::*}' % (p, nome))
    return "\n".join(out) + "\n"


# ---------------------------------------------------------------- prévia
CORES = {
    "grass_block": (98, 160, 60), "dirt": (121, 85, 58), "rooted_dirt": (130, 95, 70),
    "dirt_path": (150, 125, 75), "stone": (125, 125, 125), "andesite": (136, 136, 137),
    "tuff": (108, 109, 102), "cobblestone": (115, 115, 115), "mossy_cobblestone": (100, 120, 90),
    "moss_block": (89, 110, 45), "deepslate": (80, 80, 82), "hanging_roots": (150, 110, 90),
    "stone_bricks": (122, 121, 122), "mossy_stone_bricks": (110, 120, 95),
    "chiseled_stone_bricks": (118, 118, 118), "polished_andesite": (132, 135, 133),
    "birch_planks": (196, 179, 123), "spruce_planks": (114, 84, 48), "dark_oak_planks": (66, 43, 20),
    "stripped_spruce_log": (115, 89, 52), "stripped_dark_oak_log": (96, 76, 50),
    "dark_oak_log": (60, 46, 26), "glass_pane": (170, 210, 225), "glass": (190, 225, 235),
    "waxed_oxidized_cut_copper": (80, 162, 132), "waxed_oxidized_cut_copper_stairs": (80, 162, 132),
    "waxed_oxidized_cut_copper_slab": (80, 162, 132), "waxed_oxidized_copper": (82, 163, 133),
    "waxed_cut_copper": (196, 108, 72), "waxed_copper_block": (205, 120, 82),
    "bricks": (150, 86, 70), "campfire": (255, 120, 30), "lantern": (255, 200, 90),
    "lightning_rod": (205, 120, 82), "chain": (60, 64, 72), "gold_block": (246, 208, 61),
    "light_weighted_pressure_plate": (255, 220, 80), "spruce_fence": (114, 84, 48),
    "dark_oak_fence": (66, 43, 20), "spruce_door": (100, 75, 45), "water": (60, 110, 220),
    "oak_leaves": (60, 140, 40), "azalea_leaves": (90, 150, 50), "flowering_azalea_leaves": (110, 140, 70),
    "light_blue_stained_glass": (120, 180, 230), "blue_stained_glass": (60, 90, 200),
    "brown_wool": (114, 72, 40), "grass": (90, 150, 50), "poppy": (200, 30, 30),
    "dandelion": (240, 220, 40), "cornflower": (70, 100, 220), "oxeye_daisy": (230, 230, 230),
    "azure_bluet": (220, 230, 240), "allium": (180, 100, 220), "spruce_stairs": (114, 84, 48),
    "barrel": (130, 95, 55),
}


PEQUENOS = ("grass", "poppy", "dandelion", "cornflower", "oxeye_daisy", "azure_bluet", "allium",
            "lantern", "hanging_roots", "light_weighted_pressure_plate")


def preview(arq, achatar=0.5):
    """Vista isométrica simples (achatar menor = câmera mais baixa)."""
    from PIL import Image, ImageDraw
    todos = dict(blocos)
    todos.update(extras)
    S = 10
    W, H = 1600, 1350
    img = Image.new("RGB", (W, H), (150, 200, 240))
    dr = ImageDraw.Draw(img)
    ox, oy = W // 2 + 20, int(H * (0.42 if achatar > 0.3 else 0.47))

    def proj(x, y, z):
        return ox + (x - z) * S * 0.87, oy + (x + z) * S * achatar - y * S

    def tom(c, f):
        return tuple(max(0, min(255, int(v * f))) for v in c)

    for (x, y, z) in sorted(todos, key=lambda p: (p[0] + p[2], p[1])):
        nome = todos[(x, y, z)].split("[")[0]
        c = CORES.get(nome, (255, 0, 255))
        if nome in PEQUENOS:
            m = 0.32
            q = [(x + m, y, z + m), (x + 1 - m, y, z + m), (x + 1 - m, y + 1 - 2 * m, z + 1 - m)]
            a_, b_ = proj(x + 0.5, y + 0.5, z + 0.5)
            dr.rectangle([a_ - S * 0.25, b_ - S * 0.3, a_ + S * 0.25, b_ + S * 0.3], fill=c)
            continue
        faces = (
            ([(x, y + 1, z), (x + 1, y + 1, z), (x + 1, y + 1, z + 1), (x, y + 1, z + 1)], 1.1),
            ([(x, y + 1, z + 1), (x + 1, y + 1, z + 1), (x + 1, y, z + 1), (x, y, z + 1)], 0.72),
            ([(x + 1, y + 1, z), (x + 1, y + 1, z + 1), (x + 1, y, z + 1), (x + 1, y, z)], 0.88),
        )
        for pts, f in faces:
            dr.polygon([proj(*q) for q in pts], fill=tom(c, f))
    img.save(arq)


if __name__ == "__main__":
    if "--preview" in sys.argv:
        base = sys.argv[sys.argv.index("--preview") + 1]
        preview(base)
        preview(base.replace(".png", "_baixo.png"), achatar=0.28)
    print("blocos:", len(blocos) + len(extras), "| corridas:", len(corridas(blocos)) + len(corridas(extras)),
          "| paleta:", len(set(blocos.values()) | set(extras.values())),
          "| y:", min(p[1] for p in blocos), "a", max(p[1] for p in blocos),
          "| raio:", round(max(math.hypot(p[0], p[2]) for p in blocos)))
    if "--so-preview" not in sys.argv:
        txt = SK.read_text(encoding="utf-8")
        a = txt.index("# >>> DADOS")
        b = txt.index("# <<< DADOS")
        a = txt.index("\n", a) + 1
        SK.write_text(txt[:a] + gerar_sk() + txt[b:], encoding="utf-8")
        print("lobby.sk atualizado")
