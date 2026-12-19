package br.minerp.menus.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Barra de habilidades ativas (ícone, tecla e recarga) e reserva de carga na lateral esquerda. */
public final class SkillHud {

    private record Entry(String slot, boolean usesFuel, String name, ResourceLocation icon, long totalMs, long remainMs, long receivedAt) {
    }

    private static int fuel;
    static int fuel() { return fuel; }
    private static boolean flying;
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

    public static boolean dry(String slot) {
        return fuel <= 0 && entries.stream().anyMatch(e -> e.slot.equals(slot) && e.usesFuel);
    }

    public static boolean any() {
        return !entries.isEmpty();
    }

    private SkillHud() {
    }

    public static void set(String data) {
        List<Entry> list = new ArrayList<>();
        long now = System.currentTimeMillis();
        fuel = 0;
        flying = false;
        for (String part : data.split(";")) {
            String[] f = part.split(",");
            if (f.length >= 2 && f[0].equals("fuel")) {
                try { fuel = Integer.parseInt(f[1]); } catch (NumberFormatException ignored) {}
                flying = f.length >= 6 && Boolean.parseBoolean(f[5]);
                if (f.length >= 5 && Minecraft.getInstance().screen instanceof JsonMenuScreen screen) {
                    screen.updateFuel(f);
                }
                continue;
            }
            if (f.length < 6) {
                continue;
            }
            ResourceLocation icon = ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/gui/icons/" + f[3] + ".png");
            try {
                list.add(new Entry(f[0], f[1].equals("propulsor") || f[1].equals("lanca") || f[1].equals("jato"), f[2], icon, Long.parseLong(f[4]), Long.parseLong(f[5]), now));
            } catch (NumberFormatException ignored) {
            }
        }
        entries = list;
    }

    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (entries.isEmpty() || mc.player == null || mc.screen != null || mc.options.hideGui || mc.player.isSpectator()) return;
        boolean showFuel = entries.stream().anyMatch(Entry::usesFuel);
        final int step = 17, width = 30;
        int height = entries.size() * step + (showFuel ? 11 : 0) + 2;
        int x = 3, y = (g.guiHeight() - height) / 2;
        HudPlate.rail(g, x, y, width, height);
        y++;
        long now = System.currentTimeMillis();
        for (Entry e : entries) {
            long remaining = Math.max(0, e.remainMs - (now - e.receivedAt));
            boolean flight = flying && e.slot.equals("torso");
            boolean dry = !flight && e.usesFuel && fuel <= 0;
            int color = dry ? HudPlate.ALERT : remaining > 0 ? HudPlate.GOLD : HudPlate.READY;
            g.fill(x, y + 2, x + 1, y + 15, color);
            g.blit(e.icon, x + 2, y, 0, 0, 16, 16, 16, 16);
            KeyMapping key = KEYS.get(e.slot);
            if (key != null) {
                String k = shortKey(key);
                HudPlate.label(g, k, x + 23, y + (flight || dry ? 5 : 8), 12, 0xFFFFE8BE);
            }
            if (flight || dry) HudPlate.label(g, flight ? "ON" : "!", x + 23, y + 12, 11, color);
            if (remaining > 0) {
                g.fill(x + 2, y + 2, x + 18, y + 14, 0xC0100B08);
                HudPlate.label(g, String.valueOf((remaining + 999) / 1000), x + 10, y + 8, 15, HudPlate.GOLD);
                int ready = (int) (14 * (1 - Math.min(1, (double) remaining / Math.max(1, e.totalMs))));
                g.fill(x + 3, y + 14, x + 3 + ready, y + 15, HudPlate.GOLD);
            }
            y += step;
        }
        if (showFuel) {
            g.fill(x + 2, y, x + width - 2, y + 1, 0x887D633B);
            HudPlate.label(g, "⚡" + fuel, x + 15, y + 6, 27, fuel > 0 ? HudPlate.READY : HudPlate.ALERT);
        }
    }

    static String shortKey(KeyMapping key) {
        return switch (key.saveString()) {
            case "key.keyboard.left" -> "←";
            case "key.keyboard.right" -> "→";
            case "key.keyboard.up" -> "↑";
            case "key.keyboard.down" -> "↓";
            case "key.keyboard.unknown" -> "–";
            default -> shortKey(key.getTranslatedKeyMessage().getString());
        };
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
