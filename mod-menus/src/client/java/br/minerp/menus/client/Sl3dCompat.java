package br.minerp.menus.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Integração com o Skin Layers 3D (por reflexão): nas partes em que a skin de cromo está ON, as camadas 3D
 * originais (cabelo, jaqueta, mangas, calça) são trocadas por malhas vazias, então não ficam por cima do cromo.
 * Ao desligar, o Skin Layers 3D reconstrói as malhas sozinho.
 */
public final class Sl3dCompat {

    private static final Map<UUID, Integer> LAST = new HashMap<>();
    private static boolean tried, ok;
    private static Class<?> settings;
    private static Object empty;
    private static Method clear, setHead, setTorso, setLArm, setRArm, setLLeg, setRLeg;

    private Sl3dCompat() {
    }

    private static boolean init() {
        if (!tried) {
            tried = true;
            try {
                settings = Class.forName("dev.tr7zw.skinlayers.accessor.PlayerSettings");
                Class<?> mesh = Class.forName("dev.tr7zw.skinlayers.api.Mesh");
                empty = mesh.getField("EMPTY").get(null);
                clear = settings.getMethod("clearMeshes");
                setHead = settings.getMethod("setHeadMesh", mesh);
                setTorso = settings.getMethod("setTorsoMesh", mesh);
                setLArm = settings.getMethod("setLeftArmMesh", mesh);
                setRArm = settings.getMethod("setRightArmMesh", mesh);
                setLLeg = settings.getMethod("setLeftLegMesh", mesh);
                setRLeg = settings.getMethod("setRightLegMesh", mesh);
                ok = true;
            } catch (Throwable t) {
                ok = false;
            }
        }
        return ok;
    }

    private static int mask(UUID id) {
        int[] lv = PartsState.get(id);
        if (lv == null) {
            return 0;
        }
        int m = 0;
        for (int i = 0; i < lv.length; i++) {
            if (lv[i] > 0 && SkinOption.enabled(PartsState.KEYS[i])) {
                m |= 1 << i;
            }
        }
        return m;
    }

    public static void apply(AbstractClientPlayer p) {
        if (!init() || !settings.isInstance(p)) {
            return;
        }
        try {
            int m = mask(p.getUUID());
            Integer last = LAST.get(p.getUUID());
            if (last != null && last != m) {
                clear.invoke(p); // volta ao normal (o Skin Layers 3D reconstrói)
            }
            if (m == 0) {
                LAST.remove(p.getUUID());
                return;
            }
            LAST.put(p.getUUID(), m);
            // PartsState.KEYS: 0 head, 1 brain, 2 torso, 3 heart, 4 arms, 5 legs
            if ((m & 0b000011) != 0) setHead.invoke(p, empty);
            if ((m & 0b001100) != 0) setTorso.invoke(p, empty);
            if ((m & 0b010000) != 0) {
                setLArm.invoke(p, empty);
                setRArm.invoke(p, empty);
            }
            if ((m & 0b100000) != 0) {
                setLLeg.invoke(p, empty);
                setRLeg.invoke(p, empty);
            }
        } catch (Throwable t) {
            ok = false;
        }
    }

    public static void applyAll(Minecraft mc) {
        if (mc.level == null) {
            return;
        }
        for (AbstractClientPlayer p : mc.level.players()) {
            apply(p);
        }
    }
}
