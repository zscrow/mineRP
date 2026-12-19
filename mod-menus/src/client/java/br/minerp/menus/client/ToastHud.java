package br.minerp.menus.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Pop-ups steampunk no canto da tela (avisos do mod): deslizam para dentro, ficam alguns segundos e saem. */
public final class ToastHud {

    private static final class Toast {
        String key;
        String title;
        String text;
        ResourceLocation icon;
        boolean gear;
        long start;
        long life;
    }

    private static final List<Toast> TOASTS = new ArrayList<>();
    private static final ResourceLocation GEAR = ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/gui/gear_l.png");

    private ToastHud() {
    }

    public static void show(String icon, String title, String text) {
        long now = Util.getMillis();
        Toast t = null;
        for (Toast o : TOASTS) {
            if (o.key.equals(title)) { // mesmo aviso: atualiza em vez de empilhar
                t = o;
            }
        }
        if (t == null) {
            t = new Toast();
            t.key = title;
            t.start = now;
            TOASTS.add(t);
            if (TOASTS.size() > 4) {
                TOASTS.remove(0);
            }
        }
        TOASTS.remove(t);
        TOASTS.add(t);
        t.title = title;
        t.text = text;
        t.life = 2500;
        if (icon.equals("gear") || icon.isEmpty()) {
            t.gear = true;
            t.icon = null;
        } else {
            t.gear = false;
            t.icon = icon.equals("cromo")
                    ? ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/item/cromo.png")
                    : ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/gui/icons/" + icon + ".png");
        }
        if (now - t.start > t.life - 1500) {
            t.start = now - 300; // reinicia sem animar a entrada de novo
        }
    }

    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (TOASTS.isEmpty() || mc.options.hideGui) {
            return;
        }
        long now = Util.getMillis();
        TOASTS.removeIf(t -> now - t.start > t.life);
        if (TOASTS.isEmpty()) return;
        if (mc.screen instanceof JsonMenuScreen menu) {
            Toast last = TOASTS.getLast();
            String msg = last.title + "  •  " + last.text;
            int w = Math.min(g.guiWidth() - 16, mc.font.width(msg) + 14);
            int x = (g.guiWidth() - w) / 2;
            int y = Math.max(1, menu.top() - 15);
            g.pose().pushPose();
            g.pose().translate(0, 0, 400);
            HudPlate.rail(g, x, y, w, 13);
            HudPlate.label(g, msg, g.guiWidth() / 2, y + 6, w - 6, HudPlate.GOLD);
            g.pose().popPose();
            return;
        }
        int y = 5;
        for (Toast t : TOASTS) {
            long age = now - t.start;
            float in = Math.min(1f, age / 260f);
            float out = Math.min(1f, (t.life - age) / 300f);
            float slide = (1f - (float) (1 - Math.pow(1 - in, 3))) * 1f + (1f - out);
            int w = Math.max(120, Math.max(mc.font.width(t.title), (int) (mc.font.width(t.text) * 0.85f)) + 44);
            int x = (g.guiWidth() - w) / 2;
            g.pose().pushPose();
            g.pose().translate(0, -slide * 60f, 400);

            RenderSystem.enableBlend();
            // moldura de latão com cantos chanfrados
            g.fill(x - 1, y - 1, x + w + 1, y + 33, 0xFF0D0905);
            g.fill(x, y, x + w, y + 32, 0xFF8A5C22);
            g.fill(x, y, x + w, y + 1, 0xFFE3B567);
            g.fill(x + 1, y + 1, x + w - 1, y + 31, 0xFF1D150C);
            g.fill(x + 2, y + 2, x + w - 2, y + 30, 0xFF2A1D10);
            // rebites
            for (int[] r : new int[][]{{x + 3, y + 3}, {x + w - 5, y + 3}, {x + 3, y + 27}, {x + w - 5, y + 27}}) {
                g.fill(r[0], r[1], r[0] + 2, r[1] + 2, 0xFFC8923A);
            }
            // ícone
            int ix = x + 8, iy = y + 8;
            g.fill(ix - 2, iy - 2, ix + 18, iy + 18, 0xFF0D0905);
            g.fill(ix - 1, iy - 1, ix + 17, iy + 17, 0xFF3A2A14);
            if (t.gear) {
                PoseStack pose = g.pose();
                pose.pushPose();
                pose.translate(ix + 8, iy + 8, 0);
                pose.mulPose(Axis.ZP.rotationDegrees((now % 6000L) / 6000f * 360f));
                g.blit(GEAR, -8, -8, 16, 16, 0, 0, 64, 64, 64, 64);
                pose.popPose();
            } else {
                g.blit(t.icon, ix, iy, 16, 16, 0, 0, 16, 16, 16, 16);
            }
            // textos
            g.drawString(mc.font, t.title, x + 30, y + 8, 0xFFF2D9A6, true);
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(x + 30, y + 19, 0);
            pose.scale(0.85f, 0.85f, 1f);
            g.drawString(mc.font, t.text, 0, 0, 0xFF35E6FF, false);
            pose.popPose();
            // barra de tempo
            int bw = (int) ((w - 6) * (1f - age / (float) t.life));
            g.fill(x + 3, y + 30, x + 3 + Math.max(0, bw), y + 31, 0xFFC8923A);
            g.pose().popPose();
            y += 38;
        }
        RenderSystem.disableBlend();
    }
}
