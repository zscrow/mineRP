package br.minerp.menus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.EffectRenderingInventoryScreen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.ArrayList;
import java.util.List;

/** Efeitos ativos: coluna pequena na lateral direita (no lugar do canto de cima), com moldura de latão. */
public final class EffectsHud {

    private EffectsHud() {
    }

    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.screen instanceof EffectRenderingInventoryScreen) {
            return;
        }
        List<MobEffectInstance> list = new ArrayList<>();
        for (MobEffectInstance e : mc.player.getActiveEffects()) {
            if (e.showIcon()) {
                list.add(e);
            }
        }
        if (list.isEmpty()) {
            return;
        }
        int step = 19;
        int x = g.guiWidth() - 22;
        int y = g.guiHeight() / 2 - (list.size() * step) / 2;
        long t = System.currentTimeMillis();
        for (MobEffectInstance e : list) {
            boolean good = e.getEffect().value().isBeneficial();
            int rim = good ? 0xFF8A5C22 : 0xFF8A2222;
            g.fill(x - 1, y - 1, x + 19, y + 19, 0xFF0D0905);
            g.fill(x, y, x + 18, y + 18, rim);
            g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF221A12);
            boolean blink = !e.isInfiniteDuration() && e.getDuration() < 200 && (t / 250) % 2 == 0;
            TextureAtlasSprite sprite = mc.getMobEffectTextures().get(e.getEffect());
            if (!blink) {
                g.blit(x + 1, y + 1, 0, 16, 16, sprite);
            }
            y += step;
        }
    }
}
