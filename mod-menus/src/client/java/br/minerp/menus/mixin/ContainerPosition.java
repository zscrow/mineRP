package br.minerp.menus.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerPosition {
    @Accessor("leftPos") int lostFoundryLeft();
    @Accessor("topPos") int lostFoundryTop();
}
