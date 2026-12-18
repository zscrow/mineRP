package br.minerp.menus.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Barra de vida em camadas: os 20 primeiros pontos usam os corações normais do Minecraft; cada 20 pontos extras
 * viram uma camada de corações do mod (cromo, latão, magenta) que vai "descascando" até voltar ao vermelho normal.
 */
public final class HeartsHud {

    private static final ResourceLocation CONTAINER = ResourceLocation.withDefaultNamespace("hud/heart/container");
    private static final ResourceLocation V_FULL = ResourceLocation.withDefaultNamespace("hud/heart/full");
    private static final ResourceLocation V_HALF = ResourceLocation.withDefaultNamespace("hud/heart/half");

    private HeartsHud() {
    }

    private static ResourceLocation tex(boolean half, int tier) {
        return ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/gui/heart_" + (half ? "half" : "full") + "_" + tier + ".png");
    }

    private static void heart(GuiGraphics g, int x, int y, int tier, boolean half) {
        if (tier <= 0) {
            g.blitSprite(half ? V_HALF : V_FULL, x, y, 9, 9);
        } else {
            g.blit(tex(half, Math.min(3, tier)), x, y, 9, 9, 0, 0, 9, 9, 9, 9);
        }
    }

    public static void draw(GuiGraphics g, Player p, int x, int y) {
        float h = Math.max(0f, p.getHealth());
        int tier = h <= 20f ? 0 : (int) Math.ceil(h / 20f) - 1;
        float v = h - 20f * tier;
        for (int i = 0; i < 10; i++) {
            int hx = x + i * 8;
            g.blitSprite(CONTAINER, hx, y, 9, 9);
            if (tier > 0) {
                heart(g, hx, y, tier - 1, false); // camada de baixo, cheia
            }
            if (v >= 2 * i + 2) {
                heart(g, hx, y, tier, false);
            } else if (v >= 2 * i + 1) {
                heart(g, hx, y, tier, true);
            }
        }
    }
}
