package br.minerp.menus;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor -> clientes próximos: toca uma animação corporal (pose) no jogador {uuid}. */
public record AnimPayload(String uuid, String anim) implements CustomPacketPayload {

    public static final Type<AnimPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "anim"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AnimPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, AnimPayload::uuid,
            ByteBufCodecs.STRING_UTF8, AnimPayload::anim,
            AnimPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
