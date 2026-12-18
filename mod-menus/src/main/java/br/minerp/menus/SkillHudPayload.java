package br.minerp.menus;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Servidor -> jogador: habilidades ativas equipadas e recargas. Formato: "slot,act,nome,icone,recargaTotalMs,restanteMs;..." */
public record SkillHudPayload(String data) implements CustomPacketPayload {

    public static final Type<SkillHudPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "skillhud"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SkillHudPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, SkillHudPayload::data, SkillHudPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
