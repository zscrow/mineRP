package br.minerp.menus.client;

import com.mojang.blaze3d.platform.NativeImage;

/**
 * Pedaços mecânicos pintados sobre a skin original (layout 64x64; skins HD são escaladas).
 * Cada parte do corpo tem 5 níveis cumulativos, e cada estilo muda o FORMATO das peças, não só a cor:
 *  estilo 1 (Aço)   = placas chanfradas com rebites, brilho ciano;
 *  estilo 2 (Latão) = placas de cantos cortados, engrenagens e canos de cobre, brilho âmbar;
 *  estilo 3 (Cromo) = painéis escuros finos com circuitos e cabos, brilho magenta.
 * Onde um pedaço é pintado, a camada externa (jaqueta, mangas, calça, chapéu) recebe o mesmo remendo
 * (compatível com o mod Skin Layers 3D).
 */
public final class SkinPatches {

    private final NativeImage img;
    private final int s;
    private int style = 1;
    private int ox = 0;
    private int oy = 0;
    private boolean overlay;

    /** Animação do brilho: pulso (0..1) e clarão da habilidade (0..1), definidos antes de pintar. */
    static float pulse = 0.5f, flash = 0f;

    private enum C { BASE, HI, LO, EDGE, GLOW, ACC, RED }

    private SkinPatches(NativeImage img) {
        this.img = img;
        this.s = Math.max(1, img.getWidth() / 64);
    }

    /** Textura só com as peças (transparente no resto), no mesmo layout da skin: vira uma "armadura" por cima do corpo. */
    public static NativeImage overlay(int[] lv, int[] st) {
        NativeImage img = new NativeImage(64, 64, true);
        SkinPatches p = new SkinPatches(img);
        p.overlay = true;
        p.paintAll(lv, st);
        return img;
    }

    /** Aplica as peças (ordem de PartsState.KEYS: head, brain, torso, heart, arms, legs). */
    public static void apply(NativeImage img, int[] lv, int[] st) {
        SkinPatches p = new SkinPatches(img);
        boolean head = lv[0] > 0 || lv[1] > 0, torso = lv[2] > 0 || lv[3] > 0;
        if (LAYERS3D) { // a camada 2 original (cabelo, jaqueta, mangas, calça) dá lugar às placas em relevo
            if (head) p.clear(32, 0, 32, 16);
            if (torso) p.clear(16, 32, 24, 16);
            if (lv[4] > 0) { p.clear(40, 32, 16, 16); p.clear(48, 48, 16, 16); }
            if (lv[5] > 0) { p.clear(0, 32, 16, 16); p.clear(0, 48, 16, 16); }
        }
        int[] before = LAYERS3D ? img.getPixelsRGBA() : null;
        p.paintAll(lv, st);
        if (LAYERS3D) { // o que foi pintado na camada base também vai para a camada 2: o Skin Layers 3D extruda em 3D
            if (head) p.lift(before, 0, 0, 32, 16, 32, 0);
            if (torso) p.lift(before, 16, 16, 24, 16, 0, 16);
            if (lv[4] > 0) { p.lift(before, 40, 16, 16, 16, 0, 16); p.lift(before, 32, 48, 16, 16, 16, 0); }
            if (lv[5] > 0) { p.lift(before, 0, 16, 16, 16, 0, 16); p.lift(before, 16, 48, 16, 16, -16, 0); }
        }
    }

    private void paintAll(int[] lv, int[] st) {
        SkinPatches p = this;
        for (int level = 1; level <= 5; level++) {
            p.style = st[0]; p.ox = 32; p.oy = 0;
            if (lv[0] >= level) p.head(level);
            p.style = st[1];
            if (lv[1] >= level) p.brain(level);
            p.style = st[2]; p.ox = 0; p.oy = 16;
            if (lv[2] >= level) p.torso(level);
            p.style = st[3];
            if (lv[3] >= level) p.heart(level);
            p.style = st[4];
            if (lv[4] >= level) { p.ox = 0; p.oy = 16; p.limb(level, 40, 16, true); }
            if (lv[4] >= level) { p.ox = 16; p.oy = 0; p.limb(level, 32, 48, true); }
            p.style = st[5];
            if (lv[5] >= level) { p.ox = 0; p.oy = 16; p.limb(level, 0, 16, false); }
            if (lv[5] >= level) { p.ox = -16; p.oy = 0; p.limb(level, 16, 48, false); }
        }
    }

    // ================================================================== partes

    private void head(int l) {
        switch (l) {
            case 1 -> {
                plate(9, 14, 6, 2);
                plate(25, 13, 6, 2);
            }
            case 2 -> {
                gear(3, 11);
                gear(19, 11);
                gear(28, 11);
            }
            case 3 -> {
                ring(14, 12);
                hline(16, 12, 4, C.EDGE);
                hline(16, 13, 4, C.LO);
                vpipe(27, 9, 6);
            }
            case 4 -> {
                band(8, 9, 8, 1);
                px(10, 9, C.GLOW);
                px(13, 9, C.GLOW);
                band(24, 12, 8, 1);
            }
            default -> {
                px(10, 12, C.GLOW);
                px(13, 12, C.GLOW);
                px(26, 10, C.GLOW);
                px(29, 10, C.GLOW);
            }
        }
    }

    private void brain(int l) {
        switch (l) {
            case 1 -> port(27, 11, false);
            case 2 -> plate(9, 3, 6, 3);
            case 3 -> {
                bolt(3, 9);
                bolt(20, 9);
                vpipe(27, 12, 4);
            }
            case 4 -> {
                rect(10, 2, 4, 4, C.EDGE);
                rect(11, 3, 2, 2, C.GLOW);
                px(10, 2, C.HI);
            }
            default -> {
                for (int x = 25; x <= 30; x += 2) px(x, 9, C.GLOW);
                px(1, 8, C.GLOW);
                px(6, 8, C.GLOW);
                px(17, 8, C.GLOW);
                px(22, 8, C.GLOW);
            }
        }
    }

    private void torso(int l) {
        switch (l) {
            case 1 -> {
                band(16, 29, 24, 2);
                plate(23, 29, 2, 2);
                px(23, 29, C.GLOW);
            }
            case 2 -> {
                vpipe(35, 21, 8);
                for (int i = 0; i < 8; i++) {
                    px(20 + i, 20 + i + 1, C.EDGE);
                    px(20 + i, 20 + i + 2, C.LO);
                    if (i % 3 == 1) px(20 + i, 20 + i + 1, C.ACC);
                }
            }
            case 3 -> {
                plate(33, 22, 6, 3);
                for (int y = 21; y <= 26; y += 2) {
                    hline(17, y, 2, C.EDGE);
                    hline(29, y, 2, C.EDGE);
                    hline(17, y + 1, 2, C.LO);
                    hline(29, y + 1, 2, C.LO);
                }
            }
            case 4 -> {
                plate(33, 21, 6, 8);
                vpipe(35, 21, 8);
                port(37, 24, true);
            }
            default -> {
                plate(22, 21, 4, 4);
                port(35, 25, true);
                port(23, 22, true);
            }
        }
    }

    private void heart(int l) {
        switch (l) {
            case 1 -> port(25, 24, false);
            case 2 -> {
                rect(24, 23, 3, 3, C.EDGE);
                px(25, 24, C.RED);
            }
            case 3 -> {
                vpipe(25, 20, 3);
                vpipe(27, 21, 2);
            }
            case 4 -> {
                plate(23, 22, 5, 5);
                rect(24, 23, 3, 3, C.RED);
                px(24, 23, C.HI);
            }
            default -> {
                px(22, 24, C.ACC);
                px(28, 24, C.ACC);
                px(25, 21, C.ACC);
                px(25, 27, C.ACC);
                px(25, 24, C.GLOW);
                px(24, 25, C.GLOW);
                px(26, 23, C.GLOW);
            }
        }
    }

    /** Braço (arm=true) ou perna. bx,by = origem do membro na skin; faces de 4px: lado, frente, dentro, trás. */
    private void limb(int l, int bx, int by, boolean arm) {
        int top = by + 4;
        int f0 = bx, f1 = bx + 4, f2 = bx + 8, f3 = bx + 12;
        if (l == 2) plate(f3, top + 2, 4, 3); // costas do braço/perna
        if (l == 3) plate(f3, top + 6, 4, 3);
        if (arm) {
            switch (l) {
                case 1 -> band(bx, top + 9, 16, 2);
                case 2 -> {
                    plate(f1, top + 3, 4, 3);
                    gear(f1 + 1, top + 4);
                }
                case 3 -> {
                    plate(f0, top + 6, 4, 3);
                }
                case 4 -> {
                    vpipe(f0 + 1, top, 6);
                    vpipe(f1 + 2, top + 1, 4);
                    px(f2 + 1, top + 2, C.GLOW);
                    px(f2 + 1, top + 5, C.GLOW);
                }
                default -> {
                    plate(f0, top, 4, 2);
                    plate(f1, top, 4, 2);
                    port(f0 + 1, top + 4, true);
                    port(f1 + 1, top + 8, true);
                }
            }
        } else {
            switch (l) {
                case 1 -> band(bx, top + 10, 16, 2);
                case 2 -> {
                    plate(f1, top + 4, 4, 4);
                    gear(f1 + 1, top + 5);
                }
                case 3 -> {
                    plate(f0, top + 7, 4, 3);
                }
                case 4 -> {
                    vpipe(f0 + 1, top, 5);
                    vpipe(f0 + 2, top + 5, 2);
                    vpipe(f3 + 1, top, 4);
                    px(f1 + 1, top + 1, C.GLOW);
                }
                default -> {
                    plate(f0, top, 4, 2);
                    plate(f1, top, 4, 2);
                    port(f1 + 1, top + 5, true);
                }
            }
        }
    }

    // ================================================================== formas por estilo

    /** Placa limpa: contorno escuro, miolo liso e um fio de luz no topo. s2 tem cantos cortados; s3 tem um ponto brilhante. */
    private void plate(int x, int y, int w, int h) {
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                boolean top = j == 0, left = i == 0, bottom = j == h - 1, right = i == w - 1;
                boolean border = top || left || bottom || right;
                if (style == 2 && (top || bottom) && (left || right) && w > 2 && h > 2) continue;
                C c = border ? C.EDGE : (j == 1 ? C.HI : C.BASE);
                if (h <= 2) c = top ? C.HI : C.LO;
                px(x + i, y + j, c);
            }
        }
        if (style == 3 && w >= 3 && h >= 3) px(x + w - 2, y + h - 2, C.GLOW);
    }

    /** Faixa lisa que dá a volta: linha clara em cima, escura embaixo. */
    private void band(int x, int y, int w, int h) {
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                C c = (j == 0) ? C.HI : (j == h - 1) ? (style == 3 ? C.GLOW : C.LO) : C.BASE;
                if (h == 1) c = style == 3 ? C.EDGE : C.HI;
                px(x + i, y + j, c);
            }
        }
    }

    /** Cano fino (1px): aço, cobre ou cabo com luzinhas. */
    private void vpipe(int x, int y, int len) {
        for (int j = 0; j < len; j++) {
            px(x, y + j, style == 3 ? (j % 4 == 2 ? C.GLOW : C.EDGE) : style == 2 ? C.ACC : C.HI);
        }
    }

    private void bolt(int x, int y) {
        if (style == 3) {
            px(x, y, C.GLOW);
        } else if (style == 2) {
            px(x, y, C.HI);
            px(x + 1, y, C.LO);
            px(x, y + 1, C.LO);
        } else {
            px(x, y, C.HI);
            px(x + 1, y + 1, C.EDGE);
        }
    }

    /** Engrenagem 3x3 (s1 aço, s2 latão com dentes, s3 anel de neon). */
    private void gear(int x, int y) {
        C c = style == 2 ? C.HI : style == 3 ? C.GLOW : C.BASE;
        px(x + 1, y, c);
        px(x, y + 1, c);
        px(x + 2, y + 1, c);
        px(x + 1, y + 2, c);
        px(x + 1, y + 1, C.EDGE);
        if (style == 2) {
            px(x, y, C.LO);
            px(x + 2, y + 2, C.LO);
        }
    }

    /** Janelinha redonda (manômetro): borda escura e centro brilhante (ou vermelho para o coração). */
    private void port(int x, int y, boolean glow) {
        px(x, y, glow ? C.GLOW : C.EDGE);
        if (glow) {
            px(x - 1, y, C.EDGE);
            px(x + 1, y, C.EDGE);
            px(x, y - 1, C.EDGE);
            px(x, y + 1, C.EDGE);
        }
    }

    /** Monóculo: anel com lente brilhante (3x3) cujo centro é (cx,cy). */
    private void ring(int cx, int cy) {
        for (int j = -1; j <= 1; j++) {
            for (int i = -1; i <= 1; i++) {
                if (i == 0 && j == 0) {
                    px(cx, cy, C.GLOW);
                } else {
                    px(cx + i, cy + j, style == 2 ? C.HI : C.BASE);
                }
            }
        }
    }

    private void rect(int x, int y, int w, int h, C c) {
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                px(x + i, y + j, c);
            }
        }
    }

    private void hline(int x, int y, int w, C c) {
        rect(x, y, w, 1, c);
    }

    // ================================================================== pintura

    private void px(int x, int y, C c) {
        int color = color(c, x, y);
        for (int dy = 0; dy < s; dy++) {
            for (int dx = 0; dx < s; dx++) {
                int a = x * s + dx;
                int b = y * s + dy;
                if (inside(a, b) && (overlay || alpha(img.getPixelRGBA(a, b)) > 0)) {
                    img.setPixelRGBA(a, b, color);
                }
                if (!overlay && (ox != 0 || oy != 0)) {
                    int qa = (x + ox) * s + dx;
                    int qb = (y + oy) * s + dy;
                    if (inside(qa, qb) && alpha(img.getPixelRGBA(qa, qb)) > 0) {
                        // Com Skin Layers 3D a camada externa vira bloquinhos: pintar nela cria relevo estranho. Então abrimos
                        // um buraco no pixel externo e o remendo da camada de baixo aparece limpo.
                        img.setPixelRGBA(qa, qb, LAYERS3D ? 0 : color);
                    }
                }
            }
        }
    }

    private static final boolean LAYERS3D = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("skinlayers3d");

    /** Copia, para a camada 2 (deslocada em dx,dy), os pixels do retângulo base que as peças mudaram. */
    private void lift(int[] before, int x, int y, int w, int h, int dx, int dy) {
        int W = img.getWidth();
        for (int j = y * s; j < (y + h) * s; j++) {
            for (int i = x * s; i < (x + w) * s; i++) {
                if (!inside(i, j)) {
                    continue;
                }
                int now = img.getPixelRGBA(i, j);
                if (now != before[j * W + i] && alpha(now) > 0) {
                    int ox2 = i + dx * s, oy2 = j + dy * s;
                    if (inside(ox2, oy2)) {
                        img.setPixelRGBA(ox2, oy2, now);
                    }
                }
            }
        }
    }

    private void clear(int x, int y, int w, int h) {
        for (int j = y * s; j < (y + h) * s; j++) {
            for (int i = x * s; i < (x + w) * s; i++) {
                if (inside(i, j)) {
                    img.setPixelRGBA(i, j, 0);
                }
            }
        }
    }

    private boolean inside(int x, int y) {
        return x >= 0 && y >= 0 && x < img.getWidth() && y < img.getHeight();
    }

    private static int alpha(int abgr) {
        return (abgr >>> 24) & 0xFF;
    }

    private static int abgr(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        return 0xFF000000 | (b << 16) | (g << 8) | r;
    }

    private static int shade(int rgb, int delta) {
        int r = Math.max(0, Math.min(255, ((rgb >> 16) & 0xFF) + delta));
        int g = Math.max(0, Math.min(255, ((rgb >> 8) & 0xFF) + delta));
        int b = Math.max(0, Math.min(255, (rgb & 0xFF) + delta));
        return (r << 16) | (g << 8) | b;
    }

    private int color(C c, int x, int y) {
        int noise = (((x * 73856093) ^ (y * 19349663)) & 7) - 3;
        int base;
        switch (style) {
            case 2 -> base = switch (c) {
                case BASE -> 0xC79A52; case HI -> 0xF0CC85; case LO -> 0x7A5424; case EDGE -> 0x3A2410;
                case GLOW -> 0xFFB52E; case ACC -> 0xB4643A; case RED -> 0xFF3B3B;
            };
            case 3 -> base = switch (c) {
                case BASE -> 0x4A5060; case HI -> 0x7B84A0; case LO -> 0x23262F; case EDGE -> 0x0B0D12;
                case GLOW -> 0xFF4FD8; case ACC -> 0x35E6FF; case RED -> 0xFF3B3B;
            };
            default -> base = switch (c) {
                case BASE -> 0x8A9099; case HI -> 0xC4CAD2; case LO -> 0x555B64; case EDGE -> 0x2B3038;
                case GLOW -> 0x35E6FF; case ACC -> 0xB4793A; case RED -> 0xFF3B3B;
            };
        }
        if (c == C.GLOW || c == C.RED) {
            float k = 0.7f + 0.5f * pulse + 0.9f * flash;
            int r = (base >> 16) & 0xFF, g = (base >> 8) & 0xFF, b = base & 0xFF;
            r = Math.min(255, (int) (r * k + 255 * flash * 0.5f));
            g = Math.min(255, (int) (g * k + 255 * flash * 0.5f));
            b = Math.min(255, (int) (b * k + 255 * flash * 0.5f));
            return abgr((r << 16) | (g << 8) | b);
        }
        return abgr(shade(base, noise));
    }
}
