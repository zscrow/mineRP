package br.minerp.menus.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Integração com o EMF Compat Core (usado pelo Touch N Motion e pelo Fresh Animations): quando uma animação de habilidade
 * está tocando, a pose final do corpo é publicada para ele (fonte "minerpmenus"). Assim o EMF não sobrescreve os membros
 * e o Touch N Motion cede o corpo, em vez de brigar com a animação.
 * Tudo por reflexão: sem o EMF Compat Core instalado, não faz nada.
 */
public final class EmfCompat {

    private static final String SOURCE = "minerpmenus";
    private static boolean tried, ok;
    private static Constructor<?> snapCtor, savedCtor;
    private static Method save, clear, priority, exclusive, clearExclusive;
    private static final Set<UUID> PUBLISHED = new HashSet<>();

    private EmfCompat() {
    }

    private static boolean init() {
        if (!tried) {
            tried = true;
            try {
                Class<?> pm = Class.forName("strm.emfcompat.core.PoseManager");
                Class<?> ps = Class.forName("strm.emfcompat.core.PoseSnapshot");
                Class<?> sp = Class.forName("strm.emfcompat.core.SavedPoses");
                snapCtor = ps.getConstructor(ModelPart.class);
                savedCtor = sp.getConstructor(ps, ps, Map.class);
                save = pm.getMethod("savePoses", UUID.class, String.class, sp);
                clear = pm.getMethod("clearPoses", UUID.class, String.class);
                try {
                    priority = pm.getMethod("setSourcePriority", String.class, int.class);
                    priority.invoke(null, SOURCE, 1000);
                    exclusive = pm.getMethod("setExclusive", UUID.class, String.class);
                    clearExclusive = pm.getMethod("clearExclusive", UUID.class, String.class);
                } catch (Throwable ignored) {
                }
                ok = true;
            } catch (Throwable t) {
                ok = false;
            }
        }
        return ok;
    }

    /** Chamado depois de toda a animação do modelo: publica a pose enquanto há animação de habilidade, e retira quando acaba. */
    public static void publish(UUID id, PlayerModel<?> m, boolean active) {
        if (!init()) {
            return;
        }
        try {
            if (!active) {
                if (PUBLISHED.remove(id)) {
                    clear.invoke(null, id, SOURCE);
                    if (clearExclusive != null) {
                        clearExclusive.invoke(null, id, SOURCE);
                    }
                }
                return;
            }
            Map<String, Object> parts = new HashMap<>();
            parts.put("head", snapCtor.newInstance(m.head));
            parts.put("body", snapCtor.newInstance(m.body));
            parts.put("left_arm", snapCtor.newInstance(m.leftArm));
            parts.put("right_arm", snapCtor.newInstance(m.rightArm));
            parts.put("left_leg", snapCtor.newInstance(m.leftLeg));
            parts.put("right_leg", snapCtor.newInstance(m.rightLeg));
            Object saved = savedCtor.newInstance(parts.get("left_arm"), parts.get("right_arm"), parts);
            save.invoke(null, id, SOURCE, saved);
            if (PUBLISHED.add(id) && exclusive != null) {
                exclusive.invoke(null, id, SOURCE);
            }
        } catch (Throwable t) {
            ok = false;
        }
    }
}
