package br.minerp.menus.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Efeitos das modificações duram "para sempre" enquanto equipadas: esconde o relógio no inventário. */
@Mixin(MobEffectUtil.class)
public abstract class EffectDurationMixin {

    @Inject(method = "formatDuration", at = @At("HEAD"), cancellable = true)
    private static void minerp$noTimer(MobEffectInstance effect, float factor, float tps, CallbackInfoReturnable<Component> cir) {
        if (!effect.isInfiniteDuration() && effect.getDuration() >= 100000) {
            cir.setReturnValue(Component.empty());
        }
    }
}
