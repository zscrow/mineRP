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
        tooltip.add(Component.literal("Peças de engrenagem, pistões e fios de cobre").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("catadas de máquinas quebradas.").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.empty());
        tooltip.add(Component.literal("O Cirurgião troca Cromos por").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("modificações corporais.").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.empty());
        tooltip.add(Component.literal("» Moeda da Cidade de Vapor").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC));
    }
}
