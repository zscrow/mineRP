package br.minerp.menus.client;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Peças corporais (0-5) de cada jogador, como o servidor informou. */
public final class PartsState {

    public static final String[] KEYS = {"head", "brain", "torso", "heart", "arms", "legs", "hands"};
    private static final Map<UUID, int[]> STATE = new ConcurrentHashMap<>();
    private static final Map<UUID, int[]> STYLES = new ConcurrentHashMap<>();

    private PartsState() {
    }

    public static void clear() {
        STATE.clear();
        STYLES.clear();
    }

    public static void set(String uuid, String levels) {
        UUID id;
        try {
            id = UUID.fromString(uuid);
        } catch (IllegalArgumentException ex) {
            return;
        }
        if (levels == null || levels.isEmpty()) {
            SkinPatcher.forget(id);
            STATE.remove(id);
            STYLES.remove(id);
            return;
        }
        int[] out = new int[KEYS.length];
        int[] sty = new int[KEYS.length];
        java.util.Arrays.fill(sty, 1);
        for (String pair : levels.split(",")) {
            String[] kv = pair.split("=");
            if (kv.length != 2) {
                continue;
            }
            for (int i = 0; i < KEYS.length; i++) {
                if (KEYS[i].equals(kv[0].trim())) {
                    try {
                        String[] ls = kv[1].trim().split(":");
                        out[i] = Math.max(0, Math.min(5, Integer.parseInt(ls[0])));
                        if (ls.length > 1) {
                            sty[i] = Math.max(1, Math.min(SkinPatches.PRESETS, Integer.parseInt(ls[1])));
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        if (!levels.contains("hands=")) {
            out[6] = out[4];
            sty[6] = sty[4];
        }
        STATE.put(id, out);
        STYLES.put(id, sty);
    }

    /** Estilo (1-6) de cada peça, na ordem de KEYS. */
    public static int[] styles(UUID id) {
        return STYLES.get(id);
    }

    /** Níveis na ordem de KEYS, ou null se o jogador não tem peças. */
    public static int[] get(UUID id) {
        return STATE.get(id);
    }
}
