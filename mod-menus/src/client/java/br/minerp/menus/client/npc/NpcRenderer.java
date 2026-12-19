package br.minerp.menus.client.npc;

import br.minerp.menus.npc.NpcEntity;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.gui.Font;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Desenha o NPC como um jogador, com um banner steampunk (placa de latão + engrenagens girando) sobre a cabeça. */
public class NpcRenderer extends LivingEntityRenderer<NpcEntity, PlayerModel<NpcEntity>> {

    private static final ResourceLocation BANNER = ResourceLocation.parse("minerpmenus:textures/gui/foundry/sign.png");
    private static final ResourceLocation GEAR = ResourceLocation.parse("minerpmenus:textures/gui/foundry/wheel.png");
    private static final Map<String, GameProfile> PROFILES = new HashMap<>();

    private final PlayerModel<NpcEntity> wide;
    private final PlayerModel<NpcEntity> slim;

    public NpcRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
        this.wide = this.model;
        this.slim = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
    }

    @Override
    public ResourceLocation getTextureLocation(NpcEntity npc) {
        String skin = npc.skin();
        if (skin.startsWith("player:")) {
            String value = npc.skinValue();
            if (!value.isEmpty()) {
                GameProfile profile = PROFILES.computeIfAbsent(value, v -> {
                    GameProfile gp = new GameProfile(UUID.nameUUIDFromBytes(v.getBytes()), skin.substring(7));
                    gp.getProperties().put("textures", new Property("textures", v));
                    return gp;
                });
                return Minecraft.getInstance().getSkinManager().getInsecureSkin(profile).texture();
            }
            return DefaultPlayerSkin.getDefaultTexture();
        }
        if (!skin.isEmpty()) {
            try {
                return ResourceLocation.parse(skin);
            } catch (Exception ignored) {
            }
        }
        return DefaultPlayerSkin.getDefaultTexture();
    }

    @Override
    protected boolean shouldShowName(NpcEntity npc) {
        return false;
    }

    @Override
    public void render(NpcEntity npc, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        this.model = npc.slim() ? slim : wide;
        super.render(npc, yaw, partialTick, pose, buffers, light);
        renderBanner(npc, partialTick, pose, buffers);
    }

    private void renderBanner(NpcEntity npc, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        double dist = this.entityRenderDispatcher.distanceToSqr(npc);
        if (dist > 48 * 48) {
            return;
        }
        float time = npc.tickCount + partialTick;
        pose.pushPose();
        pose.translate(0, npc.getBbHeight() + 0.71 + Math.sin(time * 0.07) * 0.03, 0);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(0.019f, -0.019f, 0.019f);
        int full = 0xF000F0;

        // placa
        quad(buffers, pose.last().pose(), BANNER, -70, -16, 140, 32, 0f, full);
        // engrenagens girando nas laterais
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * 59.25, 0, 0.15);
            pose.mulPose(Axis.ZP.rotationDegrees(time * 0.9f * side));
            quad(buffers, pose.last().pose(), GEAR, -9, -9, 18, 18, 0f, full);
            pose.popPose();
        }
        Font font = Minecraft.getInstance().font;
        String sub = npc.subtitle();
        label(pose, buffers, font, npc.npcName(), sub.isBlank() ? 0 : -5, 1f, 0xFFFFDF98, full);
        if (!sub.isBlank()) label(pose, buffers, font, sub, 5, .78f, 0xFF88F1D4, full);
        pose.popPose();
    }

    private static void label(PoseStack pose, MultiBufferSource buffers, Font font, String text,
                              float y, float size, int color, int light) {
        float scale = Math.min(size, 88f / Math.max(1, font.width(text)));
        pose.pushPose();
        pose.translate(0, y, .55);
        pose.scale(scale, scale, 1);
        font.drawInBatch(text, -font.width(text) / 2f, -4f, color, true, pose.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, light);
        pose.popPose();
    }

    private static void quad(MultiBufferSource buffers, Matrix4f m, ResourceLocation tex, float x, float y, float w, float h, float z, int light) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(tex));
        vc.addVertex(m, x, y + h, z).setColor(-1).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
        vc.addVertex(m, x + w, y + h, z).setColor(-1).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
        vc.addVertex(m, x + w, y, z).setColor(-1).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
        vc.addVertex(m, x, y, z).setColor(-1).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
    }
}
