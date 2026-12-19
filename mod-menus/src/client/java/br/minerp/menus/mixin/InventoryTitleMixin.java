package br.minerp.menus.mixin;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin({InventoryScreen.class, CreativeModeInventoryScreen.class})
public abstract class InventoryTitleMixin {
    // Alguns pacotes apagam o título porque o desenham na própria textura.
    @ModifyArg(method="renderLabels", at=@At(value="INVOKE",
            target="Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"), index=1)
    private Component foundry$caption(Component title) {
        if ((Object)this instanceof InventoryScreen && title.getString().isBlank()
                && Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains("minerpmenus:foundry"))
            return Component.literal("Montagem");
        return title;
    }

    @ModifyConstant(method="renderLabels", constant=@Constant(intValue=4210752))
    private int foundry$titleColor(int original) {
        return Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains("minerpmenus:foundry")
                ? 0xFFEDC182 : original;
    }
}
