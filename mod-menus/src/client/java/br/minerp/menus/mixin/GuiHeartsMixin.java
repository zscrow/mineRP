package br.minerp.menus.mixin;

import br.minerp.menus.client.HeartsHud;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Vida acima de 20 vira camadas de cromo numa única fileira, em vez de várias fileiras de corações. */
@Mixin(Gui.class)
public abstract class GuiHeartsMixin {

    @ModifyVariable(method = "renderPlayerHealth", at = @At(value = "STORE", ordinal = 0), ordinal = 0)
    private float minerp$capRows(float maxHealth) {
        return Math.min(maxHealth, 20f);
    }

    @Inject(method = "renderHearts", at = @At("HEAD"), cancellable = true)
    private void minerp$layeredHearts(GuiGraphics g, Player p, int x, int y, int rowHeight, int offset, float maxHealth,
                                      int current, int display, int absorption, boolean blink, CallbackInfo ci) {
        if (p.getMaxHealth() > 20.5f || p.getHealth() > 20.5f) {
            HeartsHud.draw(g, p, x, y);
            ci.cancel();
        }
    }
}
