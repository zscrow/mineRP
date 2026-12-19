package br.minerp.menus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

final class HudPlate {
    static final int GOLD = 0xFFFFD588, READY = 0xFF71E7CA, ALERT = 0xFFFF795D;

    // Uma faixa por coluna, com uma única borda para todos os ícones.
    static void rail(GuiGraphics g, int x, int y, int w, int h) {
        FoundryArt.Part.RAIL.fit(g, x, y, w, h);
    }

    static void frame(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y + 1, x + w, y + h - 1, 0xEC100F0C);
        g.fill(x + 1, y, x + w - 1, y + h, 0xEC201911);
        g.fill(x + 2, y + 1, x + w - 2, y + 2, 0xFFC49055);
        g.fill(x + 2, y + h - 2, x + w - 2, y + h - 1, 0xFF775034);
        g.fill(x + 1, y + 2, x + 2, y + h - 2, 0xFF87562D);
        g.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, 0xFF87562D);
        g.fill(x + 1, y + h / 2 - 2, x + 2, y + h / 2 + 2, color);
        g.fill(x + w - 2, y + h / 2 - 2, x + w - 1, y + h / 2 + 2, color);
    }

    static void label(GuiGraphics g, String text, int cx, int cy, int width, int color) {
        var font = Minecraft.getInstance().font;
        int w = font.width(text);
        float s = Math.min(0.85f, width / (float) Math.max(1, w));
        g.pose().pushPose();
        g.pose().translate(cx, cy - s * 4, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, text, -w / 2, 0, color, true);
        g.pose().popPose();
    }
}
