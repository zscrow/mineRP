package br.minerp.menus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/**
 * Corações extras ganhos com as modificações: a primeira fileira continua com o visual normal do Minecraft e
 * as fileiras de cima são redesenhadas com os corações mecânicos do mod.
 */
public final class HeartsHud {

    private static final ResourceLocation CONTAINER = ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/gui/heart_container.png");
    private static final ResourceLocation FULL = ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/gui/heart_full.png");
    private static final ResourceLocation HALF = ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/gui/heart_half.png");

    private HeartsHud() {
    }

    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (p == null || mc.options.hideGui || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) {
            return;
        }
        int maxHearts = Mth.ceil(p.getMaxHealth() / 2.0f);
        if (maxHearts <= 10) {
            return;
        }
        int absorbHearts = Mth.ceil(p.getAbsorptionAmount() / 2.0f);
        int rows = Mth.ceil((maxHearts + absorbHearts) / 10.0f);
        int rowHeight = Math.max(10 - (rows - 2), 3);
        int baseX = g.guiWidth() / 2 - 91;
        int baseY = g.guiHeight() - 39;
        float health = p.getHealth();
        long t = System.currentTimeMillis();
        for (int i = maxHearts - 1; i >= 10; i--) {
            int x = baseX + (i % 10) * 8;
            int y = baseY - (i / 10) * rowHeight;
            g.blit(CONTAINER, x, y, 9, 9, 0, 0, 9, 9, 9, 9);
            int hp = i * 2;
            if (health >= hp + 2) {
                g.blit(FULL, x, y, 9, 9, 0, 0, 9, 9, 9, 9);
            } else if (health >= hp + 1) {
                g.blit(HALF, x, y, 9, 9, 0, 0, 9, 9, 9, 9);
            }
            // pulsinho de brilho na ponta da vida
            if (health >= hp + 1 && health < hp + 3 && ((t / 400) % 2 == 0)) {
                g.fill(x + 3, y + 3, x + 4, y + 4, 0xFFFFF2C4);
            }
        }
    }
}
