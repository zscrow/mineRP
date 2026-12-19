package br.minerp.menus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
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
        if (mc.player == null || mc.options.hideGui || mc.screen != null || mc.player.isSpectator()) {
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
        list.sort(java.util.Comparator.comparing(e -> e.getEffect().value().getDescriptionId()));
        final int step = 17, width = 34;
        int rows = Math.max(1, (g.guiHeight() - 38) / step);
        int top = (g.guiHeight() - Math.min(rows, list.size()) * step) / 2;
        for (int i = 0; i < list.size(); i++) {
            MobEffectInstance e = list.get(i);
            int x = g.guiWidth() - 3 - width - (width + 2) * (i / rows);
            int y = top + i % rows * step;
            if (i % rows == 0) HudPlate.rail(g, x, y - 1, width, Math.min(rows, list.size() - i) * step + 2);
            boolean permanent = e.isInfiniteDuration() || e.getDuration() >= 100000;
            int seconds = (e.getDuration() + 19) / 20;
            int color = !e.getEffect().value().isBeneficial() || (!permanent && seconds <= 10)
                    ? HudPlate.ALERT : HudPlate.READY;
            g.fill(x + width - 1, y + 2, x + width, y + 15, color);
            TextureAtlasSprite sprite = mc.getMobEffectTextures().get(e.getEffect());
            g.blit(x + 17, y + 1, 0, 15, 15, sprite);
            String time = permanent ? "∞" : seconds >= 60 ? seconds / 60 + "m" : seconds + "s";
            boolean ranked = e.getAmplifier() > 0;
            if (ranked) HudPlate.label(g, "×" + (e.getAmplifier() + 1), x + 9, y + 5, 15, HudPlate.GOLD);
            HudPlate.label(g, time, x + 9, y + (ranked ? 12 : 8), 15, color);
        }
    }
}
