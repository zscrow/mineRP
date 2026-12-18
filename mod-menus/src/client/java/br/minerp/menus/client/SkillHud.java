package br.minerp.menus.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Barra de habilidades ativas (ícone, tecla e recarga) desenhada acima da hotbar, à esquerda. */
public final class SkillHud {

    private record Entry(String slot, String name, ResourceLocation icon, long totalMs, long remainMs, long receivedAt) {
    }

    private static List<Entry> entries = new ArrayList<>();
    static final Map<String, KeyMapping> KEYS = new HashMap<>();

    private SkillHud() {
    }

    public static void set(String data) {
        List<Entry> list = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (String part : data.split(";")) {
            String[] f = part.split(",");
            if (f.length < 6) {
                continue;
            }
            ResourceLocation icon = ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/gui/icons/" + f[3] + ".png");
            try {
                list.add(new Entry(f[0], f[2], icon, Long.parseLong(f[4]), Long.parseLong(f[5]), now));
            } catch (NumberFormatException ignored) {
            }
        }
        entries = list;
    }

    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (entries.isEmpty() || mc.player == null || mc.options.hideGui) {
            return;
        }
        long now = System.currentTimeMillis();
        int x = 8;
        int y = g.guiHeight() - 56;
        for (Entry e : entries) {
            long remain = Math.max(0, e.remainMs - (now - e.receivedAt));
            // moldura de latão
            g.fill(x - 1, y - 1, x + 21, y + 21, 0xFF0D0905);
            g.fill(x, y, x + 20, y + 20, 0xFF8A5C22);
            g.fill(x + 1, y + 1, x + 19, y + 19, 0xFF221A12);
            g.blit(e.icon, x + 2, y + 2, 16, 16, 0, 0, 16, 16, 16, 16);
            if (remain > 0) {
                int h = (int) Math.round(18.0 * remain / Math.max(1, e.totalMs));
                g.fill(x + 1, y + 19 - h, x + 19, y + 19, 0xAA000000);
                String s = String.valueOf((remain + 999) / 1000);
                g.drawString(mc.font, s, x + 10 - mc.font.width(s) / 2, y + 6, 0xFFFFD27A, true);
            } else {
                g.fill(x + 1, y + 18, x + 19, y + 19, 0xFF35E6FF);
            }
            KeyMapping km = KEYS.get(e.slot);
            if (km != null) {
                String k = km.getTranslatedKeyMessage().getString();
                g.drawString(mc.font, k, x + 10 - mc.font.width(k) / 2, y + 22, 0xFFF2D9A6, true);
            }
            x += 26;
        }
    }
}
