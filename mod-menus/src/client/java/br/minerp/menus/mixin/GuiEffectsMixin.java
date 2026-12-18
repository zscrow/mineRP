package br.minerp.menus.mixin;

import br.minerp.menus.client.EffectsHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Troca os efeitos do canto de cima (vanilla) por uma coluna estilizada na lateral. */
@Mixin(Gui.class)
public abstract class GuiEffectsMixin {

    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
    private void minerp$effects(GuiGraphics g, DeltaTracker tracker, CallbackInfo ci) {
        EffectsHud.draw(g);
        ci.cancel();
    }
}
