package br.minerp.menus.mixin;

import br.minerp.menus.client.AnimState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses das habilidades ativas aplicadas por cima da animação normal do jogador. */
@Mixin(PlayerModel.class)
public abstract class PlayerModelAnimMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void minerp$pose(LivingEntity entity, float a, float b, float c, float d, float e, CallbackInfo ci) {
        AnimState.apply(entity.getUUID(), (PlayerModel<?>) (Object) this);
    }
}
