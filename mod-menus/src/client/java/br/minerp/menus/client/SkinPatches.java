package br.minerp.menus.client;

import br.minerp.menus.MinerpMenus;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * Troca pedaços da skin do jogador pelos mesmos pedaços de uma das skins de cobre (textures/gui/skins/preset_N.png).
 * Cada parte do corpo substitui o seu retângulo da skin (camada base e camada 2), então nada da skin original fica por cima.
 * Pixels com alpha 254 nas skins são "brilho" e pulsam.
 */
public final class SkinPatches {

    /** Animação do brilho: pulso (0..1) e clarão (0..1). */
    static float pulse = 0.5f, flash = 0f;

    public static final int PRESETS = 6;
    /** Estilos 1 a 4 são skins completas (apagam o cabelo/casaco originais); 5 e 6 são mistas: só trocam alguns pedaços. */
    private static final int FULL = 4;
    private static final Map<Integer, NativeImage> CACHE = new HashMap<>();

    // retângulos {x, y, w, h}: base e camada 2 de cada parte
    private static final int[][] HEAD_BASE = {{0, 0, 32, 16}};
    private static final int[][] HEAD_OUT = {{32, 0, 32, 16}};
    private static final int[][] TORSO_BASE = {{16, 16, 24, 16}};
    private static final int[][] TORSO_OUT = {{16, 32, 24, 16}};
    private static final int[][] ARMS_BASE = {{40, 16, 16, 16}, {32, 48, 16, 16}};
    private static final int[][] ARMS_OUT = {{40, 32, 16, 16}, {48, 48, 16, 16}};
    private static final int[][] LEGS_BASE = {{0, 16, 16, 16}, {16, 48, 16, 16}};
    private static final int[][] LEGS_OUT = {{0, 32, 16, 16}, {0, 48, 16, 16}};

    private SkinPatches() {
    }

    static void clearCache() {
        CACHE.values().forEach(NativeImage::close);
        CACHE.clear();
    }

    private static NativeImage preset(int n) {
        return CACHE.computeIfAbsent(n, k -> {
            try {
                var res = Minecraft.getInstance().getResourceManager().getResource(
                        ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "textures/gui/skins/preset_" + k + ".png"));
                if (res.isPresent()) {
                    try (var in = res.get().open()) {
                        return NativeImage.read(in);
                    }
                }
            } catch (Exception ex) {
                MinerpMenus.LOGGER.warn("Não consegui ler a skin de cobre {}: {}", k, ex.toString());
            }
            return null;
        });
    }

    /** Ordem de lv/st: head, brain, torso, heart, arms, legs, hands (nível 0 = parte desligada). */
    public static void apply(NativeImage img, int[] lv, int[] st, boolean slim) {
        int s = Math.max(1, img.getWidth() / 64);
        boolean head = lv[0] > 0, brain = lv[1] > 0, torso = lv[2] > 0, heart = lv[3] > 0, legs = lv[5] > 0;
        if (head) copy(img, s, HEAD_BASE, st[0]);
        if (brain) copy(img, s, HEAD_OUT, st[1]);
        else if (head && st[0] <= FULL) clear(img, s, HEAD_OUT);
        if (torso) copy(img, s, TORSO_BASE, st[2]);
        if (heart) copy(img, s, TORSO_OUT, st[3]);
        else if (torso && st[2] <= FULL) clear(img, s, TORSO_OUT);
        for (int[][] rects : new int[][][]{ARMS_BASE, ARMS_OUT}) {
            for (int[] rect : rects) {
                if (lv[4] > 0) arm(img, s, rect, st[4], slim, false);
                if (lv[6] > 0) arm(img, s, rect, st[6], slim, true);
            }
        }
        if (legs) {
            copy(img, s, LEGS_BASE, st[5]);
            copy(img, s, LEGS_OUT, st[5]);
        }
    }

    // Minecraft empilha topo e palma antes das quatro faces laterais.
    // No modelo slim só frente, costas, topo e palma perdem uma coluna.
    private static void arm(NativeImage img, int s, int[] rect, int style, boolean slim, boolean hand) {
        NativeImage src = preset(style);
        if (src == null) return;
        int ss = src.getWidth() / 64;
        int w = slim ? 3 : 4;
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 8 + 2 * w; x++) {
                int u;
                if (y < 4) {
                    if (x < 4 || x >= 4 + 2 * w || (x >= 4 + w) != hand) continue;
                    u = x + (hand ? 4 - w : 0);
                } else {
                    if ((y >= 12) != hand) continue;
                    u = x + (x >= 4 + w ? 4 - w : 0) + (x >= 8 + w ? 4 - w : 0);
                }
                for (int dy = 0; dy < s; dy++) for (int dx = 0; dx < s; dx++) {
                    int p = src.getPixelRGBA((rect[0] + u) * ss + dx * ss / s, (rect[1] + y) * ss + dy * ss / s);
                    paint(img, (rect[0] + x) * s + dx, (rect[1] + y) * s + dy, p);
                }
            }
        }
    }

    private static void paint(NativeImage img, int x, int y, int p) {
        int alpha = p >>> 24;
        if (alpha == 0) return;
        img.setPixelRGBA(x, y, alpha == 1 ? 0 : alpha == 254 ? glow(p) : p | 0xFF000000);
    }

    private static void clear(NativeImage img, int s, int[][] rects) {
        for (int[] r : rects) {
            for (int j = r[1] * s; j < (r[1] + r[3]) * s; j++) {
                for (int i = r[0] * s; i < (r[0] + r[2]) * s; i++) {
                    if (i < img.getWidth() && j < img.getHeight()) {
                        img.setPixelRGBA(i, j, 0);
                    }
                }
            }
        }
    }

    private static void copy(NativeImage img, int s, int[][] rects, int style) {
        NativeImage src = preset(Math.max(1, Math.min(PRESETS, style)));
        if (src == null) {
            return;
        }
        int ss = Math.max(1, src.getWidth() / 64);
        for (int[] r : rects) {
            for (int j = r[1] * s; j < (r[1] + r[3]) * s; j++) {
                for (int i = r[0] * s; i < (r[0] + r[2]) * s; i++) {
                    if (i >= img.getWidth() || j >= img.getHeight()) {
                        continue;
                    }
                    int p = src.getPixelRGBA(i * ss / s, j * ss / s);
                    paint(img, i, j, p);
                }
            }
        }
    }

    /** Brilho pulsante (abgr). */
    private static int glow(int abgr) {
        float k = 0.75f + 0.45f * pulse + 0.8f * flash;
        int r = abgr & 0xFF, g = (abgr >> 8) & 0xFF, b = (abgr >> 16) & 0xFF;
        r = Math.min(255, (int) (r * k + 255 * flash * 0.4f));
        g = Math.min(255, (int) (g * k + 255 * flash * 0.4f));
        b = Math.min(255, (int) (b * k + 255 * flash * 0.4f));
        return 0xFF000000 | (b << 16) | (g << 8) | r;
    }
}
