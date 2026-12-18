package br.minerp.menus;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor -> jogador: pop-up estilizado no canto da tela (ícone: id de modificação, "cromo" ou "gear"). */
public record ToastPayload(String icon, String title, String text) implements CustomPacketPayload {

    public static final Type<ToastPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "toast"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ToastPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ToastPayload::icon,
            ByteBufCodecs.STRING_UTF8, ToastPayload::title,
            ByteBufCodecs.STRING_UTF8, ToastPayload::text,
            ToastPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
