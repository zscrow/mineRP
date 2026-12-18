package br.minerp.menus.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Poses de habilidade: cada jogador pode estar tocando uma animação curta; os membros do modelo vão até a pose e voltam. */
public final class AnimState {

    private record Play(String anim, long start) {
    }

    private static final Map<UUID, Play> PLAYING = new ConcurrentHashMap<>();

    private AnimState() {
    }

    private static String generic(String a) {
        return switch (a) {
            case "jato", "lanca" -> "punch";
            case "onda", "pulso", "tesla" -> "spread";
            case "pistao" -> "crouch";
            case "arrancada", "locomotiva", "propulsor" -> "dash";
            case "barreira" -> "guard";
            case "sonar", "visor", "olho", "foco", "conhecimento", "overclock" -> "head";
            case "reanimar", "folego" -> "chest";
            default -> "";
        };
    }

    public static void start(String uuid, String anim) {
        anim = generic(anim);
        if (anim.isEmpty()) {
            return;
        }
        try {
            PLAYING.put(UUID.fromString(uuid), new Play(anim, System.currentTimeMillis()));
        } catch (IllegalArgumentException ignored) {
        }
    }

    private static float duration(String a) {
        return switch (a) {
            case "punch" -> 0.7f;
            case "spread" -> 0.9f;
            case "crouch" -> 1.0f;
            case "dash" -> 1.4f;
            case "guard" -> 1.2f;
            case "head" -> 1.0f;
            case "chest" -> 1.1f;
            default -> 0.8f;
        };
    }

    private static void mix(net.minecraft.client.model.geom.ModelPart part, float w, float x, float y, float z) {
        part.xRot = Mth.lerp(w, part.xRot, x);
        part.yRot = Mth.lerp(w, part.yRot, y);
        part.zRot = Mth.lerp(w, part.zRot, z);
    }

    public static boolean playing(UUID id) {
        return PLAYING.containsKey(id);
    }

    /** 0..1: clarão do cromo enquanto a habilidade toca (some em ~1s). */
    public static float flash(UUID id) {
        Play pl = PLAYING.get(id);
        if (pl == null) {
            return 0f;
        }
        float t = (System.currentTimeMillis() - pl.start) / 1000f;
        return Math.max(0f, 1f - t / Math.max(0.6f, duration(pl.anim)));
    }

    public static void apply(UUID id, PlayerModel<?> m) {
        Play pl = PLAYING.get(id);
        if (pl == null) {
            return;
        }
        float dur = duration(pl.anim);
        float t = (System.currentTimeMillis() - pl.start) / 1000f;
        if (t >= dur) {
            PLAYING.remove(id);
            return;
        }
        float p = t / dur;
        float w = Math.min(1f, Math.min(p / 0.18f, (1f - p) / 0.28f));
        w = w * w * (3f - 2f * w); // suaviza entrada e saída
        float pulse = (float) Math.sin(p * Math.PI);
        switch (pl.anim) {
            case "punch" -> {
                float jitter = (float) Math.sin(t * 60f) * 0.05f;
                mix(m.rightArm, w, -1.55f + jitter, -0.1f, 0f);
                mix(m.leftArm, w, -1.55f - jitter, 0.1f, 0f);
                m.body.xRot = Mth.lerp(w, m.body.xRot, 0.15f);
            }
            case "spread" -> {
                mix(m.rightArm, w, 0f, 0f, 1.5f + pulse * 0.2f);
                mix(m.leftArm, w, 0f, 0f, -1.5f - pulse * 0.2f);
                m.head.xRot = Mth.lerp(w, m.head.xRot, -0.2f);
            }
            case "crouch" -> {
                if (p < 0.45f) {
                    float c = Math.min(1f, p / 0.2f);
                    m.body.xRot = Mth.lerp(c, m.body.xRot, 0.45f);
                    mix(m.rightLeg, c, -0.9f, 0.2f, 0f);
                    mix(m.leftLeg, c, -0.9f, -0.2f, 0f);
                    mix(m.rightArm, c, 0.7f, 0f, 0.15f);
                    mix(m.leftArm, c, 0.7f, 0f, -0.15f);
                } else {
                    float j = Math.min(1f, (p - 0.45f) / 0.15f) * Math.min(1f, (1f - p) / 0.25f);
                    mix(m.rightArm, j, -2.9f, 0f, 0.2f);
                    mix(m.leftArm, j, -2.9f, 0f, -0.2f);
                    mix(m.rightLeg, j, 0.25f, 0f, 0f);
                    mix(m.leftLeg, j, -0.1f, 0f, 0f);
                }
            }
            case "dash" -> {
                float run = (float) Math.sin(t * 20f);
                m.body.xRot = Mth.lerp(w, m.body.xRot, 0.55f);
                mix(m.rightArm, w, 0.9f + run * 0.5f, 0f, 0.1f);
                mix(m.leftArm, w, 0.9f - run * 0.5f, 0f, -0.1f);
                mix(m.rightLeg, w, -run * 1.1f, 0f, 0f);
                mix(m.leftLeg, w, run * 1.1f, 0f, 0f);
            }
            case "guard" -> {
                mix(m.rightArm, w, -1.15f, -0.75f, 0f);
                mix(m.leftArm, w, -1.15f, 0.75f, 0f);
                m.head.xRot = Mth.lerp(w, m.head.xRot, 0.1f);
            }
            case "head" -> {
                mix(m.rightArm, w, -2.55f, -0.35f, 0.1f);
                m.head.xRot = Mth.lerp(w, m.head.xRot, -0.15f);
            }
            case "chest" -> {
                mix(m.rightArm, w, -1.0f, -1.0f, 0f);
                mix(m.leftArm, w, -0.4f, 0.4f, -0.2f);
                m.body.xRot = Mth.lerp(w, m.body.xRot, 0.1f);
            }
            default -> {
            }
        }
        // a camada externa acompanha
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftPants.copyFrom(m.leftLeg);
        m.rightPants.copyFrom(m.rightLeg);
    }
}
