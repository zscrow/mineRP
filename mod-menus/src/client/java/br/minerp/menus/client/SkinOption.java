package br.minerp.menus.client;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/** Quais partes (head, brain, torso, heart, arms, legs) mostram a skin de cromo. Tudo desligado por padrão; salvo em config/minerpmenus-skin.txt. */
public final class SkinOption {

    private static Set<String> on;

    private SkinOption() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("minerpmenus-skin.txt");
    }

    private static Set<String> load() {
        if (on == null) {
            on = new LinkedHashSet<>();
            try {
                if (Files.exists(file())) {
                    for (String s : Files.readString(file()).trim().split(",")) {
                        if (!s.isBlank()) {
                            on.add(s.trim());
                        }
                    }
                }
            } catch (Exception ignored) {
            }
            on.remove("on");
            on.remove("off");
        }
        return on;
    }

    private static void save() {
        try {
            Files.writeString(file(), String.join(",", load()));
        } catch (Exception ignored) {
        }
    }

    public static boolean enabled(String slot) {
        return load().contains(slot);
    }

    public static boolean anyEnabled() {
        return !load().isEmpty();
    }

    /** Liga/desliga uma parte e devolve o novo estado. */
    public static boolean toggle(String slot) {
        boolean now = !load().contains(slot);
        if (now) {
            load().add(slot);
        } else {
            load().remove(slot);
        }
        save();
        return now;
    }

    /** Liga tudo (se algo estava desligado) ou desliga tudo. */
    public static boolean toggleAll() {
        boolean all = load().size() == PartsState.KEYS.length;
        load().clear();
        if (!all) {
            load().addAll(java.util.Arrays.asList(PartsState.KEYS));
        }
        save();
        return !all;
    }
}
