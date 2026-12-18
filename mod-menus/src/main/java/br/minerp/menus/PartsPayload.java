package br.minerp.menus;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor -> clientes: peças corporais de um jogador. Formato de levels: "head=1,arms=2". */
public record PartsPayload(String uuid, String levels) implements CustomPacketPayload {

    public static final Type<PartsPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "parts"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PartsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, PartsPayload::uuid,
            ByteBufCodecs.STRING_UTF8, PartsPayload::levels,
            PartsPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
