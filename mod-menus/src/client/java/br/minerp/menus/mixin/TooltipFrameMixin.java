package br.minerp.menus.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moldura steampunk (latão e ferro) para todas as descrições de itens; o Minecraft 1.21.1 não usa sprites de tooltip. */
@Mixin(TooltipRenderUtil.class)
public abstract class TooltipFrameMixin {

    @Inject(method = "renderTooltipBackground", at = @At("HEAD"), cancellable = true)
    private static void minerp$frame(GuiGraphics g, int x, int y, int w, int h, int z, CallbackInfo ci) {
        int x1 = x - 4, y1 = y - 4, x2 = x + w + 4, y2 = y + h + 4;
        int dark = 0xF0140D08, brass = 0xFFC79A52, brassHi = 0xFFF0CC85, brassLo = 0xFF7A5424, iron = 0xFF2A1A0C;
        g.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, z, dark);
        // moldura externa de ferro
        g.fill(x1 + 1, y1, x2 - 1, y1 + 1, z, iron);
        g.fill(x1 + 1, y2 - 1, x2 - 1, y2, z, iron);
        g.fill(x1, y1 + 1, x1 + 1, y2 - 1, z, iron);
        g.fill(x2 - 1, y1 + 1, x2, y2 - 1, z, iron);
        // filete de latão
        g.fill(x1 + 2, y1 + 1, x2 - 2, y1 + 2, z, brassHi);
        g.fill(x1 + 2, y2 - 2, x2 - 2, y2 - 1, z, brassLo);
        g.fill(x1 + 1, y1 + 2, x1 + 2, y2 - 2, z, brass);
        g.fill(x2 - 2, y1 + 2, x2 - 1, y2 - 2, z, brassLo);
        // parafusos nos cantos
        for (int[] c : new int[][]{{x1 + 1, y1 + 1}, {x2 - 3, y1 + 1}, {x1 + 1, y2 - 3}, {x2 - 3, y2 - 3}}) {
            g.fill(c[0], c[1], c[0] + 2, c[1] + 2, z, 0xFFFFD27A);
        }
        ci.cancel();
    }
}
