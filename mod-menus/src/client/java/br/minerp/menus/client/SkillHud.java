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

    /** Dados de uma habilidade ativa para a roda. */
    public record Info(String name, ResourceLocation icon, long totalMs, long remainMs) {
    }

    public static Info info(String slot) {
        long now = System.currentTimeMillis();
        for (Entry e : entries) {
            if (e.slot.equals(slot)) {
                return new Info(e.name, e.icon, e.totalMs, Math.max(0, e.remainMs - (now - e.receivedAt)));
            }
        }
        return null;
    }

    public static boolean any() {
        return !entries.isEmpty();
    }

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
        // coluna vertical pequena no canto esquerdo, centralizada na altura
        int step = 19;
        int x = 4;
        int y = g.guiHeight() / 2 - (entries.size() * step) / 2;
        for (Entry e : entries) {
            long remain = Math.max(0, e.remainMs - (now - e.receivedAt));
            g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF0D0905);
            g.fill(x, y, x + 16, y + 16, 0xFF8A5C22);
            g.fill(x + 1, y + 1, x + 15, y + 15, 0xFF221A12);
            g.blit(e.icon, x + 1, y + 1, 14, 14, 0, 0, 16, 16, 16, 16);
            if (remain > 0) {
                int h = (int) Math.round(14.0 * remain / Math.max(1, e.totalMs));
                g.fill(x + 1, y + 15 - h, x + 15, y + 15, 0xAA000000);
                String s = String.valueOf((remain + 999) / 1000);
                g.drawString(mc.font, s, x + 8 - mc.font.width(s) / 2, y + 4, 0xFFFFD27A, true);
            } else {
                g.fill(x + 1, y + 14, x + 15, y + 15, 0xFF35E6FF);
            }
            KeyMapping km = KEYS.get(e.slot);
            if (km != null) {
                String k = shortKey(km.getTranslatedKeyMessage().getString());
                var pose = g.pose();
                pose.pushPose();
                pose.translate(x + 19, y + 5, 0);
                pose.scale(0.6f, 0.6f, 1f);
                g.drawString(mc.font, k, 0, 0, 0xFFF2D9A6, true);
                pose.popPose();
            }
            y += step;
        }
    }

    /** Símbolo curto da tecla: setas viram ←↑→↓, o resto fica em até 3 letras. */
    private static String shortKey(String k) {
        String l = k.toLowerCase();
        if (l.contains("left arrow")) return "←";
        if (l.contains("right arrow")) return "→";
        if (l.contains("up arrow")) return "↑";
        if (l.contains("down arrow")) return "↓";
        if (l.startsWith("button ")) return "M" + l.substring(7);
        if (l.contains("middle")) return "M3";
        return k.length() > 3 ? k.substring(0, 3) : k;
    }
}
