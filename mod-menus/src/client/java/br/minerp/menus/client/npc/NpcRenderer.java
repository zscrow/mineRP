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

    private static final ResourceLocation BANNER = ResourceLocation.parse("minerpmenus:textures/entity/npc_banner.png");
    private static final ResourceLocation GEAR = ResourceLocation.parse("minerpmenus:textures/entity/npc_gear.png");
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
        pose.translate(0, npc.getBbHeight() + 0.55 + Math.sin(time * 0.07) * 0.03, 0);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(0.022f, -0.022f, 0.022f);
        int full = 0xF000F0;

        // placa
        quad(buffers, pose.last().pose(), BANNER, -48, -14, 96, 28, 0f, full);
        // engrenagens girando nas laterais
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            pose.translate(side * 54, 0, -0.2);
            pose.mulPose(Axis.ZP.rotationDegrees(time * 4f * side));
            quad(buffers, pose.last().pose(), GEAR, -9, -9, 18, 18, 0f, full);
            pose.popPose();
        }
        // textos
        Font font = Minecraft.getInstance().font;
        String name = npc.npcName();
        pose.pushPose();
        pose.translate(0, 0, 0.5);
        float fit = Math.min(1f, 78f / Math.max(1, font.width(name)));
        pose.scale(fit, fit, 1f);
        font.drawInBatch(name, -font.width(name) / 2f, -9f, 0xFFF2D9A6, true, pose.last().pose(), buffers,
                Font.DisplayMode.POLYGON_OFFSET, 0, full);
        String sub = npc.subtitle();
        if (!sub.isEmpty()) {
            pose.scale(0.75f, 0.75f, 1f);
            font.drawInBatch(sub, -font.width(sub) / 2f, 1f, 0xFF35E6FF, false, pose.last().pose(), buffers,
                    Font.DisplayMode.POLYGON_OFFSET, 0, full);
        }
        pose.popPose();
        pose.popPose();
    }

    private static void quad(MultiBufferSource buffers, Matrix4f m, ResourceLocation tex, float x, float y, float w, float h, float z, int light) {
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(tex));
        vc.addVertex(m, x, y + h, z).setColor(-1).setUv(0f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
        vc.addVertex(m, x + w, y + h, z).setColor(-1).setUv(1f, 1f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
        vc.addVertex(m, x + w, y, z).setColor(-1).setUv(1f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
        vc.addVertex(m, x, y, z).setColor(-1).setUv(0f, 0f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
    }
}
