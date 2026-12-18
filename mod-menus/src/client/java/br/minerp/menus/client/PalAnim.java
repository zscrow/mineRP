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

    /** Mantém val entre [in, out] (frações do tempo total) e volta a 0 no fim. */
    private static void hold(State s, int T, float in, float out, float val) {
        keys(s, T, 0, 0, in, val, out, val, 1, 0);
    }

    /** Treme ao redor de center entre [in, out], n vezes, com amplitude amp. */
    private static void shake(State s, int T, float in, float out, float center, float amp, int n) {
        float[] fv = new float[(n + 2) * 2 + 2];
        fv[0] = 0;
        fv[1] = 0;
        for (int i = 0; i <= n; i++) {
            fv[2 + i * 2] = in + (out - in) * i / n;
            fv[3 + i * 2] = center + (i % 2 == 0 ? amp : -amp);
        }
        fv[fv.length - 2] = 1;
        fv[fv.length - 1] = 0;
        keys(s, T, fv);
    }

    /** Animação de voo (em laço): corpo deitado, braços para trás e pernas batendo de leve. Fica até ser parada. */
    private static KeyframeAnimation buildFly() {
        int T = 40;
        KeyframeAnimation.AnimationBuilder b = new KeyframeAnimation.AnimationBuilder(dev.kosmx.playerAnim.core.data.AnimationFormat.JSON_EMOTECRAFT);
        b.endTick = T;
        b.stopTick = T;
        b.isLooped = true;
        b.returnTick = 0;
        b.setName("fly");
        keys(b.body.pitch, T, 0, .3f, .5f, .38f, 1, .3f);
        keys(b.body.roll, T, 0, -.04f, .5f, .04f, 1, -.04f);
        keys(b.head.pitch, T, 0, -.2f, .5f, -.26f, 1, -.2f);
        keys(b.rightArm.pitch, T, 0, .15f, .5f, .05f, 1, .15f);
        keys(b.leftArm.pitch, T, 0, .15f, .5f, .05f, 1, .15f);
        keys(b.rightArm.roll, T, 0, .45f, .5f, .6f, 1, .45f);
        keys(b.leftArm.roll, T, 0, -.45f, .5f, -.6f, 1, -.45f);
        keys(b.rightLeg.pitch, T, 0, .3f, .5f, .5f, 1, .3f);
        keys(b.leftLeg.pitch, T, 0, .5f, .5f, .3f, 1, .5f);
        return b.build();
    }

    private static KeyframeAnimation build(String name) {
        // animação feita no Blockbench (plugin Player Animator): assets/minerpmenus/player_animations/<nome>.json tem prioridade
        try {
            var custom = dev.kosmx.playerAnim.minecraftApi.PlayerAnimationRegistry.getAnimationOptional(ResourceLocation.fromNamespaceAndPath("minerpmenus", name));
            if (custom.isPresent() && custom.get() instanceof KeyframeAnimation ka) {
                return ka;
            }
        } catch (Throwable ignored) {
        }
        if (name.equals("fly")) {
            return buildFly();
        }
        float dur = switch (name) {
            case "jato" -> 1.0f;
            case "lanca" -> 0.95f;
            case "onda" -> 1.2f;
            case "pulso" -> 1.3f;
            case "tesla" -> 1.5f;
            case "pistao" -> 1.2f;
            case "arrancada" -> 1.2f;
            case "locomotiva" -> 1.6f;
            case "barreira" -> 1.3f;
            case "propulsor" -> 0.9f;
            case "reanimar", "folego" -> 1.4f;
            case "sonar" -> 1.5f;
            case "visor" -> 1.2f;
            case "olho" -> 1.2f;
            case "foco" -> 1.2f;
            case "conhecimento" -> 1.6f;
            case "overclock" -> 1.6f;
            default -> 0f;
        };
        if (dur <= 0f) {
            return null;
        }
        int T = Math.round(dur * 20);
        KeyframeAnimation.AnimationBuilder b = new KeyframeAnimation.AnimationBuilder(dev.kosmx.playerAnim.core.data.AnimationFormat.JSON_EMOTECRAFT);
        b.endTick = T;
        b.stopTick = T + 4;
        b.isLooped = false;
        b.setName(name);
        switch (name) {
            case "jato" -> { // puxa os braços para trás girando o corpo e lança tudo à frente
                keys(b.rightArm.pitch, T, 0, 0, .25f, .7f, .4f, -1.57f, .8f, -1.5f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .25f, .7f, .4f, -1.57f, .8f, -1.5f, 1, 0);
                keys(b.body.yaw, T, 0, 0, .25f, .5f, .4f, -.3f, .8f, -.3f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .25f, -.15f, .4f, .3f, .8f, .3f, 1, 0);
                keys(b.rightLeg.pitch, T, 0, 0, .25f, .3f, .4f, -.5f, .8f, -.5f, 1, 0);
                keys(b.leftLeg.pitch, T, 0, 0, .25f, -.3f, .4f, .5f, .8f, .5f, 1, 0);
                shake(b.rightArm.roll, T, .45f, .8f, 0, .06f, 8);
                shake(b.leftArm.roll, T, .45f, .8f, 0, .06f, 8);
            }
            case "lanca" -> { // arremesso de lança
                keys(b.rightArm.pitch, T, 0, 0, .35f, -2.6f, .5f, -1.2f, .8f, -1.1f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .35f, -.3f, .5f, .2f, .8f, .2f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .35f, -1.0f, .5f, .3f, .8f, .3f, 1, 0);
                keys(b.body.yaw, T, 0, 0, .35f, .7f, .5f, -.6f, .8f, -.6f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .35f, -.25f, .5f, .35f, .8f, .35f, 1, 0);
                keys(b.rightLeg.pitch, T, 0, 0, .35f, .4f, .5f, -.6f, .8f, -.6f, 1, 0);
                keys(b.leftLeg.pitch, T, 0, 0, .35f, -.3f, .5f, .4f, .8f, .4f, 1, 0);
            }
            case "onda" -> { // ergue os punhos e bate no chão
                keys(b.rightArm.pitch, T, 0, 0, .3f, -3.0f, .45f, -.3f, .75f, -.3f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .3f, -3.0f, .45f, -.3f, .75f, -.3f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .3f, -.25f, .45f, .6f, .75f, .6f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .3f, -.3f, .45f, .4f, .75f, .4f, 1, 0);
                keys(b.rightLeg.pitch, T, 0, 0, .3f, .2f, .45f, -.9f, .75f, -.9f, 1, 0);
                keys(b.leftLeg.pitch, T, 0, 0, .3f, .2f, .45f, -.9f, .75f, -.9f, 1, 0);
                keys(b.rightArm.roll, T, 0, 0, .45f, .1f, .6f, 1.4f, .8f, 1.5f, 1, 0);
                keys(b.leftArm.roll, T, 0, 0, .45f, -.1f, .6f, -1.4f, .8f, -1.5f, 1, 0);
            }
            case "pulso" -> { // braços abrem em três pulsos
                keys(b.rightArm.roll, T, 0, 0, .15f, 1.2f, .3f, .5f, .45f, 1.5f, .6f, .6f, .75f, 1.8f, .9f, 1.7f, 1, 0);
                keys(b.leftArm.roll, T, 0, 0, .15f, -1.2f, .3f, -.5f, .45f, -1.5f, .6f, -.6f, .75f, -1.8f, .9f, -1.7f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .15f, -.1f, .45f, -.25f, .75f, -.4f, .9f, -.4f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .15f, -.05f, .45f, -.12f, .75f, -.2f, .9f, -.2f, 1, 0);
                shake(b.body.roll, T, .15f, .9f, 0, .05f, 10);
            }
            case "tesla" -> { // braços ao alto, tremendo com a corrente
                keys(b.rightArm.pitch, T, 0, 0, .2f, -2.8f, .85f, -2.8f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .2f, -2.8f, .85f, -2.8f, 1, 0);
                shake(b.rightArm.roll, T, .2f, .85f, .5f, .18f, 14);
                shake(b.leftArm.roll, T, .2f, .85f, -.5f, .18f, 14);
                keys(b.head.pitch, T, 0, 0, .2f, -.45f, .85f, -.45f, 1, 0);
                shake(b.body.roll, T, .2f, .85f, 0, .08f, 14);
                shake(b.rightLeg.roll, T, .2f, .85f, .08f, .08f, 14);
                shake(b.leftLeg.roll, T, .2f, .85f, -.08f, .08f, 14);
            }
            case "pistao" -> { // agacha, salta com um giro de corpo
                keys(b.body.pitch, T, 0, 0, .2f, .5f, .35f, .5f, .5f, -.1f, .8f, -.05f, 1, 0);
                keys(b.body.yaw, T, 0, 0, .35f, 0, .6f, 3.1f, .8f, 6.28f, 1, 6.28f);
                keys(b.rightLeg.pitch, T, 0, 0, .2f, -1.0f, .35f, -1.0f, .5f, .3f, .8f, .1f, 1, 0);
                keys(b.leftLeg.pitch, T, 0, 0, .2f, -1.0f, .35f, -1.0f, .5f, -.2f, .8f, 0, 1, 0);
                keys(b.rightArm.pitch, T, 0, 0, .2f, .8f, .35f, .8f, .5f, -2.9f, .8f, -2.9f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .2f, .8f, .35f, .8f, .5f, -2.9f, .8f, -2.9f, 1, 0);
            }
            case "arrancada" -> { // largada de corredor e corrida
                keys(b.body.pitch, T, 0, 0, .15f, .75f, .85f, .75f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .15f, -.5f, .85f, -.5f, 1, 0);
                float[] a = new float[24], l = new float[24];
                for (int i = 0; i < 12; i++) {
                    float f = .12f + i * .07f;
                    float sg = i % 2 == 0 ? 1f : -1f;
                    a[i * 2] = f;
                    a[i * 2 + 1] = .5f + sg * .9f;
                    l[i * 2] = f;
                    l[i * 2 + 1] = sg * 1.3f;
                }
                float[] a2 = a.clone(), l2 = l.clone();
                for (int i = 0; i < 12; i++) {
                    a2[i * 2 + 1] = .5f - (a[i * 2 + 1] - .5f);
                    l2[i * 2 + 1] = -l[i * 2 + 1];
                }
                keys(b.rightArm.pitch, T, a);
                keys(b.leftArm.pitch, T, a2);
                keys(b.rightLeg.pitch, T, l);
                keys(b.leftLeg.pitch, T, l2);
            }
            case "locomotiva" -> { // investida de locomotiva: cabeça baixa, braços como pistões
                keys(b.body.pitch, T, 0, 0, .15f, .9f, .85f, .9f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .15f, .1f, .85f, .1f, 1, 0);
                float[] a = new float[28], a2 = new float[28], l = new float[28], l2 = new float[28];
                for (int i = 0; i < 14; i++) {
                    float f = .12f + i * .06f;
                    float sg = i % 2 == 0 ? 1f : -1f;
                    a[i * 2] = f;
                    a[i * 2 + 1] = .3f + sg * .8f;
                    a2[i * 2] = f;
                    a2[i * 2 + 1] = .3f - sg * .8f;
                    l[i * 2] = f;
                    l[i * 2 + 1] = sg * 1.4f;
                    l2[i * 2] = f;
                    l2[i * 2 + 1] = -sg * 1.4f;
                }
                keys(b.rightArm.pitch, T, a);
                keys(b.leftArm.pitch, T, a2);
                keys(b.rightLeg.pitch, T, l);
                keys(b.leftLeg.pitch, T, l2);
                shake(b.body.roll, T, .15f, .85f, 0, .08f, 14);
            }
            case "barreira" -> { // braços cruzados à frente, pernas firmes
                keys(b.rightArm.pitch, T, 0, 0, .2f, -1.25f, .8f, -1.25f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .2f, -1.25f, .8f, -1.25f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .2f, -.9f, .8f, -.9f, 1, 0);
                keys(b.leftArm.yaw, T, 0, 0, .2f, .9f, .8f, .9f, 1, 0);
                keys(b.rightLeg.roll, T, 0, 0, .2f, .25f, .8f, .25f, 1, 0);
                keys(b.leftLeg.roll, T, 0, 0, .2f, -.25f, .8f, -.25f, 1, 0);
                keys(b.rightLeg.pitch, T, 0, 0, .2f, -.3f, .8f, -.3f, 1, 0);
                keys(b.leftLeg.pitch, T, 0, 0, .2f, -.3f, .8f, -.3f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .2f, .12f, .8f, .12f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .2f, .2f, .8f, .2f, 1, 0);
            }
            case "propulsor" -> { // agacha e acende o motor, e se ergue para decolar
                keys(b.body.pitch, T, 0, 0, .25f, .45f, .55f, .45f, .75f, .2f, 1, 0);
                keys(b.rightLeg.pitch, T, 0, 0, .25f, -.8f, .55f, -.8f, .75f, .2f, 1, 0);
                keys(b.leftLeg.pitch, T, 0, 0, .25f, -.8f, .55f, -.8f, .75f, .2f, 1, 0);
                keys(b.rightArm.pitch, T, 0, 0, .25f, .8f, .55f, .8f, .75f, .3f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .25f, .8f, .55f, .8f, .75f, .3f, 1, 0);
                keys(b.rightArm.roll, T, 0, 0, .75f, .5f, 1, 0);
                keys(b.leftArm.roll, T, 0, 0, .75f, -.5f, 1, 0);
            }
            case "reanimar", "folego" -> { // mãos no peito, dois choques e braços abertos
                keys(b.rightArm.pitch, T, 0, 0, .15f, -1.0f, .5f, -1.0f, .7f, -.2f, .9f, -.2f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .15f, -1.0f, .5f, -1.0f, .7f, -.2f, .9f, -.2f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .15f, -1.1f, .5f, -1.1f, .7f, 0, 1, 0);
                keys(b.leftArm.yaw, T, 0, 0, .15f, 1.1f, .5f, 1.1f, .7f, 0, 1, 0);
                keys(b.rightArm.roll, T, 0, 0, .7f, .2f, .78f, 1.6f, .92f, 1.6f, 1, 0);
                keys(b.leftArm.roll, T, 0, 0, .7f, -.2f, .78f, -1.6f, .92f, -1.6f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .25f, .3f, .35f, .05f, .45f, .3f, .55f, .05f, .7f, -.2f, .92f, -.2f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .25f, .3f, .55f, .3f, .75f, -.5f, .92f, -.5f, 1, 0);
            }
            case "sonar" -> { // mão na orelha, braço esticado como antena, varre o ambiente
                keys(b.rightArm.pitch, T, 0, 0, .12f, -2.2f, .88f, -2.2f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .12f, -.6f, .88f, -.6f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .2f, -1.5f, .3f, -1.6f, .88f, -1.6f, 1, 0);
                keys(b.leftArm.roll, T, 0, 0, .2f, -.6f, .88f, -.6f, 1, 0);
                keys(b.head.yaw, T, 0, 0, .25f, -1.0f, .45f, 0, .65f, 1.0f, .85f, 0, 1, 0);
                keys(b.body.yaw, T, 0, 0, .25f, -.35f, .45f, 0, .65f, .35f, .85f, 0, 1, 0);
                keys(b.head.pitch, T, 0, 0, .2f, .1f, .88f, .1f, 1, 0);
            }
            case "visor" -> { // puxa o visor para baixo e se inclina como um caçador farejando
                keys(b.rightArm.pitch, T, 0, 0, .15f, -2.4f, .3f, -2.3f, .6f, -2.3f, .75f, -.5f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .15f, -.5f, .6f, -.5f, .75f, 0, 1, 0);
                keys(b.head.pitch, T, 0, 0, .3f, -.25f, .45f, .35f, .85f, .35f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .45f, .05f, .6f, .3f, .85f, .3f, 1, 0);
                keys(b.rightLeg.pitch, T, 0, 0, .6f, -.4f, .85f, -.4f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .6f, .5f, .85f, .5f, 1, 0);
            }
            case "olho" -> { // cobre o rosto e abre os braços de uma vez, soltando o clarão
                keys(b.rightArm.pitch, T, 0, 0, .2f, -2.0f, .45f, -2.0f, .55f, -.4f, .9f, -.4f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .2f, -2.0f, .45f, -2.0f, .55f, -.4f, .9f, -.4f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .2f, -.9f, .45f, -.9f, .55f, 0, 1, 0);
                keys(b.leftArm.yaw, T, 0, 0, .2f, .9f, .45f, .9f, .55f, 0, 1, 0);
                keys(b.rightArm.roll, T, 0, 0, .45f, .1f, .58f, 1.9f, .9f, 1.9f, 1, 0);
                keys(b.leftArm.roll, T, 0, 0, .45f, -.1f, .58f, -1.9f, .9f, -1.9f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .35f, .35f, .55f, -.6f, .9f, -.6f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .35f, .25f, .55f, -.3f, .9f, -.3f, 1, 0);
            }
            case "foco" -> { // dedos na têmpora e respiração funda de concentração
                keys(b.rightArm.pitch, T, 0, 0, .18f, -2.55f, .85f, -2.55f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .18f, -.4f, .85f, -.4f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .18f, .3f, .85f, .3f, 1, 0);
                keys(b.head.roll, T, 0, 0, .18f, .15f, .85f, .15f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .18f, -.2f, .85f, -.2f, 1, 0);
                keys(b.leftArm.roll, T, 0, 0, .18f, -.25f, .85f, -.25f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .4f, -.12f, .55f, .06f, .7f, -.12f, .85f, -.12f, 1, 0);
            }
            case "conhecimento" -> { // recebe a descarga de braços erguidos e a lança para a frente
                keys(b.rightArm.pitch, T, 0, 0, .18f, -2.9f, .6f, -2.9f, .72f, -1.3f, .9f, -1.3f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .18f, -2.9f, .6f, -2.9f, .72f, -1.3f, .9f, -1.3f, 1, 0);
                keys(b.rightArm.roll, T, 0, 0, .18f, .4f, .6f, .4f, .72f, 0, 1, 0);
                keys(b.leftArm.roll, T, 0, 0, .18f, -.4f, .6f, -.4f, .72f, 0, 1, 0);
                keys(b.head.pitch, T, 0, 0, .18f, -.65f, .6f, -.65f, .72f, .35f, .9f, .35f, 1, 0);
                keys(b.body.pitch, T, 0, 0, .18f, -.25f, .6f, -.25f, .72f, .35f, .9f, .35f, 1, 0);
                shake(b.body.roll, T, .25f, .6f, 0, .09f, 12);
                shake(b.head.roll, T, .25f, .6f, 0, .12f, 12);
            }
            case "overclock" -> { // encolhe e vibra de tensão, depois explode de braços abertos
                keys(b.body.pitch, T, 0, 0, .15f, .45f, .35f, .45f, .5f, -.3f, .85f, -.3f, 1, 0);
                keys(b.rightLeg.pitch, T, 0, 0, .15f, -.5f, .35f, -.5f, .5f, .1f, .85f, .1f, 1, 0);
                keys(b.leftLeg.pitch, T, 0, 0, .15f, -.5f, .35f, -.5f, .5f, .1f, .85f, .1f, 1, 0);
                keys(b.rightArm.pitch, T, 0, 0, .15f, -1.3f, .35f, -1.3f, .5f, -.6f, .85f, -.6f, 1, 0);
                keys(b.leftArm.pitch, T, 0, 0, .15f, -1.3f, .35f, -1.3f, .5f, -.6f, .85f, -.6f, 1, 0);
                keys(b.rightArm.yaw, T, 0, 0, .15f, -.5f, .35f, -.5f, 1, 0);
                keys(b.leftArm.yaw, T, 0, 0, .15f, .5f, .35f, .5f, 1, 0);
                keys(b.rightArm.roll, T, 0, 0, .5f, .9f, .85f, .9f, 1, 0);
                keys(b.leftArm.roll, T, 0, 0, .5f, -.9f, .85f, -.9f, 1, 0);
                keys(b.head.pitch, T, 0, 0, .15f, .3f, .35f, .3f, .5f, -.5f, .85f, -.5f, 1, 0);
                shake(b.body.roll, T, .15f, .5f, 0, .12f, 12);
                shake(b.head.roll, T, .15f, .5f, 0, .15f, 12);
            }
            default -> {
                return null;
            }
        }
        return b.build();
    }

    /** Há animação de habilidade (ou voo) tocando neste jogador? Seguro mesmo sem o Player Animator. */
    public static boolean active(UUID id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getPlayerByUUID(id) instanceof AbstractClientPlayer p)) {
            return false;
        }
        try {
            ModifierLayer<?> layer = (ModifierLayer<?>) PlayerAnimationAccess.getPlayerAssociatedData(p).get(LAYER);
            return layer != null && layer.isActive();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Para a animação de voo (volta ao normal). */
    @SuppressWarnings("unchecked")
    public static void stop(UUID id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getPlayerByUUID(id) instanceof AbstractClientPlayer p) {
            try {
                ModifierLayer<IAnimation> layer = (ModifierLayer<IAnimation>) PlayerAnimationAccess.getPlayerAssociatedData(p).get(LAYER);
                if (layer != null) {
                    layer.setAnimation(null);
                }
            } catch (Throwable ignored) {
            }
        }
    }
}
