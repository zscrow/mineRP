package br.minerp.menus;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Cliente -> servidor: o jogador apertou a tecla da habilidade ativa de uma parte do corpo. */
public record SkillKeyPayload(String slot) implements CustomPacketPayload {

    public static final Type<SkillKeyPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "skillkey"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SkillKeyPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, SkillKeyPayload::slot, SkillKeyPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
