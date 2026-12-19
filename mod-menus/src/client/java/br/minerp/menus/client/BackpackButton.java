package br.minerp.menus.client;

import br.minerp.menus.MinerpMenus;
import br.minerp.menus.mixin.ContainerPosition;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class BackpackButton extends Button {
    private static final ResourceLocation ICON = ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "textures/gui/icons/mochila.png");

    private BackpackButton() {
        super(0, 0, 19, 19, Component.literal("Mochila de melhorias"), b -> {
            var player = Minecraft.getInstance().player;
            if (player != null && player.inventoryMenu.getCarried().isEmpty()) player.connection.sendCommand("mochila");
        }, DEFAULT_NARRATION);
        setTooltip(Tooltip.create(Component.literal("§6Lost Foundry  §f•  Mochila de melhorias\n§7Consulte as próteses e abasteça a caldeira.")));
    }

    static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof InventoryScreen inv) || mc.getConnection() == null
                    || mc.getConnection().getCommands().getRoot().getChild("mochila") == null) return;
            BackpackButton button = new BackpackButton();
            Screens.getButtons(inv).add(button);
            ScreenEvents.beforeRender(inv).register((sc, g, x, y, delta) -> {
                ContainerPosition pos = (ContainerPosition) inv;
                button.setPosition(pos.lostFoundryLeft() + 77, pos.lostFoundryTop() + 24);
                button.visible = inv.width >= 379 || !inv.getRecipeBookComponent().isVisible();
            });
        });
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mx, int my, float delta) {
        int x = getX(), y = getY();
        HudPlate.frame(g, x, y, 19, 19, isHoveredOrFocused() ? 0xFF79F6D6 : 0xFFDB9E54);
        g.blit(ICON, x + 2, y + 1, 0, 0, 16, 16, 16, 16);
    }
}
