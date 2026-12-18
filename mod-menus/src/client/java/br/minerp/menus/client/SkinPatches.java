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

    /** Ordem de lv/st: head, brain, torso, heart, arms, legs (nível 0 = parte desligada). */
    public static void apply(NativeImage img, int[] lv, int[] st) {
        int s = Math.max(1, img.getWidth() / 64);
        boolean head = lv[0] > 0, brain = lv[1] > 0, torso = lv[2] > 0, heart = lv[3] > 0, arms = lv[4] > 0, legs = lv[5] > 0;
        if (head) copy(img, s, HEAD_BASE, st[0], true);
        if (brain) copy(img, s, HEAD_OUT, st[1], false);
        else if (head && st[0] <= FULL) clear(img, s, HEAD_OUT);
        if (torso) copy(img, s, TORSO_BASE, st[2], true);
        if (heart) copy(img, s, TORSO_OUT, st[3], false);
        else if (torso && st[2] <= FULL) clear(img, s, TORSO_OUT);
        if (arms) {
            copy(img, s, ARMS_BASE, st[4], true);
            copy(img, s, ARMS_OUT, st[4], false);
        }
        if (legs) {
            copy(img, s, LEGS_BASE, st[5], true);
            copy(img, s, LEGS_OUT, st[5], false);
        }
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

    private static void copy(NativeImage img, int s, int[][] rects, int style, boolean base) {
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
                    int a = (p >>> 24) & 0xFF;
                    if (a == 0) {
                        continue; // sem peça aqui: fica o pixel da skin do jogador
                    }
                    if (a == 1) {
                        img.setPixelRGBA(i, j, 0); // camada 2 vazia nas skins completas: o cabelo/roupa original some
                        continue;
                    }
                    if (a == 254) {
                        p = glow(p);
                    }
                    img.setPixelRGBA(i, j, p | 0xFF000000);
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
