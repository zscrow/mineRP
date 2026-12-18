package br.minerp.menus.mixin;

import br.minerp.menus.client.AnimState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Poses das habilidades ativas aplicadas por cima da animação normal do jogador. */
@Mixin(value = PlayerModel.class, priority = 3000)
public abstract class PlayerModelAnimMixin {

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void minerp$pose(LivingEntity entity, float a, float b, float c, float d, float e, CallbackInfo ci) {
        PlayerModel<?> model = (PlayerModel<?>) (Object) this;
        AnimState.apply(entity.getUUID(), model);
        boolean pal;
        try {
            pal = br.minerp.menus.client.PalAnim.active(entity.getUUID());
        } catch (Throwable t) {
            pal = false;
        }
        br.minerp.menus.client.EmfCompat.publish(entity.getUUID(), model, pal || AnimState.playing(entity.getUUID()));
    }
}
