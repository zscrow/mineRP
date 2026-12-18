package br.minerp.menus;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.ChatFormatting;

import java.util.List;

/** Cromo: um punhado de peças de engrenagem. Moeda das modificações corporais do Cirurgião. */
public class CromoItem extends Item {

    public CromoItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("Liga de cromo polido e latão,").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("cunhada nas fornalhas da Cidade de Vapor.").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.empty());
        tooltip.add(Component.literal("Cada Cromo paga uma peça: o Cirurgião").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("as troca por modificações do seu corpo.").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.empty());
        tooltip.add(Component.literal("⚙ Moeda das Engrenagens").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
    }
}
