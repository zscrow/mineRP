package br.minerp.menus.client;

import dev.kosmx.playerAnim.api.layered.IAnimation;
import dev.kosmx.playerAnim.api.layered.KeyframeAnimationPlayer;
import dev.kosmx.playerAnim.api.layered.ModifierLayer;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation;
import dev.kosmx.playerAnim.core.data.KeyframeAnimation.StateCollection.State;
import dev.kosmx.playerAnim.core.util.Ease;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Animações de habilidade tocadas pelo Player Animator (o mesmo que o Emotecraft usa). Ele conversa com o EMF/ETF
 * (emf_compat_core), então as poses também valem com modelos de jogador do Fresh Animations.
 */
public final class PalAnim {

    private static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath("minerpmenus", "skills");
    private static final Map<String, KeyframeAnimation> CACHE = new HashMap<>();

    private PalAnim() {
    }

    public static void init() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 1000, player -> new ModifierLayer<IAnimation>());
    }

    @SuppressWarnings("unchecked")
    public static boolean play(UUID id, String name) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return false;
        }
        net.minecraft.world.entity.player.Player pl = mc.level.getPlayerByUUID(id);
        if (!(pl instanceof AbstractClientPlayer p)) {
            return false;
        }
        try {
            KeyframeAnimation anim = CACHE.computeIfAbsent(name, PalAnim::build);
            if (anim == null) {
                return false;
            }
            ModifierLayer<IAnimation> layer = (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(p).get(LAYER);
            if (layer == null) {
                return false;
            }
            layer.setAnimation(new KeyframeAnimationPlayer(anim));
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** frac (0..1 do tempo total), valor em radianos. */
    private static void keys(State s, int total, float... fv) {
        for (int i = 0; i + 1 < fv.length; i += 2) {
            s.addKeyFrame(Math.round(fv[i] * total), fv[i + 1], Ease.INOUTSINE);
        }
    }

    private static KeyframeAnimation build(String name) {
        float dur;
        switch (name) {
            case "punch" -> dur = 0.7f;
            case "spread" -> dur = 0.9f;
            case "crouch" -> dur = 1.0f;
            case "dash" -> dur = 1.4f;
            case "guard" -> dur = 1.2f;
            case "head" -> dur = 1.0f;
            case "chest" -> dur = 1.1f;
            default -> {
                return null;
            }
        }
        int T = Math.round(dur * 20);
        KeyframeAnimation.AnimationBuilder b = new KeyframeAnimation.AnimationBuilder(dev.kosmx.playerAnim.core.data.AnimationFormat.JSON_EMOTECRAFT);
        b.endTick = T;
        b.stopTick = T + 4;
        b.isLooped = false;
        b.setName(name);
        switch (name) {
            case "punch" -> {
                keys(b.rightArm.pitch, T, 0, 0, .18f, -1.55f, .3f, -1.5f, .4f, -1.6f, .5f, -1.5f, .6f, -1.6f, .72f, -1.55f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .18f, -1.55f, .3f, -1.6f, .4f, -1.5f, .5f, -1.6f, .6f, -1.5f, .72f, -1.55f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .18f, -.1f, .72f, -.1f, 1, 0);
                keys(b.leftArm.yaw, T, 0, 0, .18f, .1f, .72f, .1f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .18f, .15f, .72f, .15f, 1, 0);
            }
            case "spread" -> {
                keys(b.rightArm.roll, T, 0, 0, .2f, 1.5f, .5f, 1.7f, .75f, 1.5f, 1, 0);
                keys(b.leftArm.roll, T, 0, 0, .2f, -1.5f, .5f, -1.7f, .75f, -1.5f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .2f, -.2f, .75f, -.2f, 1, 0);
            }
            case "crouch" -> {
                keys(b.body.pitch, T, 0, 0, .2f, .45f, .42f, .45f, .6f, -.05f, 1, 0);
                keys(b.rightLeg.pitch, T, 0, 0, .2f, -.9f, .42f, -.9f, .6f, .25f, .8f, .1f, 1, 0);
                keys(b.leftLeg.pitch, T, 0, 0, .2f, -.9f, .42f, -.9f, .6f, -.1f, .8f, 0, 1, 0);
                keys(b.rightArm.pitch, T, 0, 0, .2f, .7f, .42f, .7f, .55f, -2.9f, .78f, -2.9f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .2f, .7f, .42f, .7f, .55f, -2.9f, .78f, -2.9f, 1, 0);
            }
            case "dash" -> {
                keys(b.body.pitch, T, 0, 0, .15f, .55f, .85f, .55f, 1, 0);
                float[] a = new float[20], l = new float[20];
                for (int i = 0; i < 10; i++) {
                    float f = .12f + i * .08f;
                    float s = i % 2 == 0 ? 1f : -1f;
                    a[i * 2] = f;
                    a[i * 2 + 1] = .9f + s * .6f;
                    l[i * 2] = f;
                    l[i * 2 + 1] = s * 1.1f;
                }
                float[] a2 = a.clone(), l2 = l.clone();
                for (int i = 0; i < 10; i++) {
                    a2[i * 2 + 1] = .9f - (a[i * 2 + 1] - .9f);
                    l2[i * 2 + 1] = -l[i * 2 + 1];
                }
                keys(b.rightArm.pitch, T, a);
                keys(b.leftArm.pitch, T, a2);
                keys(b.rightLeg.pitch, T, l);
                keys(b.leftLeg.pitch, T, l2);
            }
            case "guard" -> {
                keys(b.rightArm.pitch, T, 0, 0, .18f, -1.15f, .75f, -1.15f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .18f, -1.15f, .75f, -1.15f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .18f, -.75f, .75f, -.75f, 1, 0);
                keys(b.leftArm.yaw, T, 0, 0, .18f, .75f, .75f, .75f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .18f, .1f, .75f, .1f, 1, 0);
            }
            case "head" -> {
                keys(b.rightArm.pitch, T, 0, 0, .2f, -2.55f, .75f, -2.55f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .2f, -.35f, .75f, -.35f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .2f, -.15f, .75f, -.15f, 1, 0);
            }
            case "chest" -> {
                keys(b.rightArm.pitch, T, 0, 0, .2f, -1f, .75f, -1f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .2f, -1f, .75f, -1f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .2f, -.4f, .75f, -.4f, 1, 0);
                keys(b.leftArm.yaw, T, 0, 0, .2f, .4f, .75f, .4f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .2f, .1f, .75f, .1f, 1, 0);
            }
            default -> {
            }
        }
        return b.build();
    }
}
