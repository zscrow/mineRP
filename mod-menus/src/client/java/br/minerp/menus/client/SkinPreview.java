package br.minerp.menus.client;

import br.minerp.menus.MinerpMenus;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.resources.ResourceLocation;

import net.minecraft.client.resources.PlayerSkin;
import java.util.Arrays;
import java.util.Map;

/** Prévia sem armadura. Usa a textura original e a mesma composição do mundo. */
public final class SkinPreview {
    private static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "skinprev/workshop");
    private static PlayerModel<?> model;
    private static String signature;
    private static boolean slim;

    private SkinPreview() {}

    static void clear() {
        if (signature != null) Minecraft.getInstance().getTextureManager().release(TEX);
        signature = null;
        model = null;
    }

    private static boolean prepare(Map<String, String> data, String part, int trial) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getConnection() == null) return false;
        var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
        if (info == null) return false;
        PlayerSkin base = info.getSkin();
        boolean narrow = base.model() == PlayerSkin.Model.SLIM;
        int[] styles = new int[PartsState.KEYS.length];
        int[] levels = new int[styles.length];
        for (int i = 0; i < styles.length; i++) {
            String k = PartsState.KEYS[i];
            boolean chosen = k.equals(part) || part.equals("all");
            styles[i] = chosen && trial >= 0 ? trial : Integer.parseInt(data.getOrDefault("st_" + k, "1"));
            if (styles[i] > 0 && (chosen || !data.getOrDefault("lk_" + k, "0").equals("0"))) levels[i] = 1;
        }
        String sig = base.texture().toString() + narrow + Arrays.toString(styles) + Arrays.toString(levels);
        if (sig.equals(signature)) return true;
        NativeImage img = SkinPatcher.readBack(base.texture());
        if (img == null) return false;
        SkinPatches.apply(img, levels, styles, narrow);
        mc.getTextureManager().register(TEX, new DynamicTexture(img));
        signature = sig;
        if (model == null || slim != narrow) {
            slim = narrow;
            model = new PlayerModel<>(mc.getEntityModels().bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
            model.young = false;
        }
        return true;
    }

    static void draw(GuiGraphics g, Map<String, String> data, String part, int trial,
                     float cx, float cy, float height, float rotation, boolean arms) {
        if (!prepare(data, part, trial)) return;
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy, 150);
        float sc = height / (arms ? 1.39f : 2.16f);
        ps.scale(sc, sc, sc);
        ps.mulPose(Axis.YP.rotationDegrees(rotation));
        ps.translate(0, arms ? -0.375 : -0.5, 0);
        model.rightArm.zRot = 0.06f;
        model.leftArm.zRot = -0.06f;
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        Lighting.setupForEntityInInventory();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.entityTranslucent(TEX));
        if (arms) {
            for (var piece : new net.minecraft.client.model.geom.ModelPart[]{
                    model.rightArm, model.leftArm, model.rightSleeve, model.leftSleeve}) {
                piece.render(ps, vc, 15728880, OverlayTexture.NO_OVERLAY);
            }
        } else {
            model.renderToBuffer(ps, vc, 15728880, OverlayTexture.NO_OVERLAY, -1);
        }
        g.flush();
        Lighting.setupFor3DItems();
        ps.popPose();
    }
}
