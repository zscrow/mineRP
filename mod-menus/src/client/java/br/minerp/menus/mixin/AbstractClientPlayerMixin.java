package br.minerp.menus.mixin;

import br.minerp.menus.client.SkinPatcher;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Troca a textura da skin pela versão com as peças ciborgue (só pedaços da skin original). */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void minerp$patchSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        PlayerSkin original = cir.getReturnValue();
        PlayerSkin patched = SkinPatcher.patch(self.getUUID(), original);
        if (patched != original) {
            cir.setReturnValue(patched);
        }
    }
}
