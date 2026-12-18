package br.minerp.menus;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor -> cliente: abre o menu {@code menu} com os valores de {@code data} ("chave=valor|chave=valor"). */
public record OpenMenuPayload(String menu, String data) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<OpenMenuPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "open_menu"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenMenuPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, OpenMenuPayload::menu,
            ByteBufCodecs.STRING_UTF8, OpenMenuPayload::data,
            OpenMenuPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
