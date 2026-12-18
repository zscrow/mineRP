package br.minerp.menus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

/**
 * As peças ciborgue como uma camada extra (igual a uma armadura fina) desenhada por cima do corpo.
 * Não mexe na skin do jogador: funciona com Skin Layers 3D, ETF/EMF e Iris, inclusive nas costas.
 */
public class CyborgLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    private static PlayerModel<AbstractClientPlayer> wide;
    private static PlayerModel<AbstractClientPlayer> slim;

    public CyborgLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    private static PlayerModel<AbstractClientPlayer> model(boolean isSlim) {
        if (wide == null) {
            wide = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.35f), false), 64, 64).bakeRoot(), false);
            slim = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.35f), true), 64, 64).bakeRoot(), true);
        }
        return isSlim ? slim : wide;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (player.isInvisible()) {
            return;
        }
        ResourceLocation tex = SkinPatcher.overlayTexture(player.getUUID());
        if (tex == null) {
            return;
        }
        PlayerModel<AbstractClientPlayer> m = model(player.getSkin().model() == PlayerSkin.Model.SLIM);
        getParentModel().copyPropertiesTo(m);
        m.setAllVisible(false);
        m.head.visible = true;
        m.body.visible = true;
        m.rightArm.visible = true;
        m.leftArm.visible = true;
        m.rightLeg.visible = true;
        m.leftLeg.visible = true;
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(tex));
        m.renderToBuffer(pose, vc, light, OverlayTexture.NO_OVERLAY, -1);
    }
}
