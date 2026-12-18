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

import java.util.HashMap;
import java.util.Map;

/** Boneco 3D girando, vestindo uma das skins de cobre inteira (para escolher o estilo no menu de skins). */
public final class SkinPreview {

    private static final Map<Integer, ResourceLocation> TEX = new HashMap<>();
    private static PlayerModel<?> model;

    // camada 2 (o resto é camada base: buracos viram metal escuro)
    private static final int[][] OUTER = {{32, 0, 32, 16}, {16, 32, 24, 16}, {40, 32, 16, 16}, {48, 48, 16, 16}, {0, 32, 16, 16}, {0, 48, 16, 16}};

    private SkinPreview() {
    }

    private static boolean outer(int x, int y) {
        for (int[] r : OUTER) {
            if (x >= r[0] && x < r[0] + r[2] && y >= r[1] && y < r[1] + r[3]) {
                return true;
            }
        }
        return false;
    }

    private static ResourceLocation texture(int n) {
        return TEX.computeIfAbsent(n, k -> {
            try {
                var res = Minecraft.getInstance().getResourceManager().getResource(
                        ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "textures/gui/skins/preset_" + k + ".png"));
                if (res.isEmpty()) {
                    return null;
                }
                NativeImage img;
                try (var in = res.get().open()) {
                    img = NativeImage.read(in);
                }
                for (int y = 0; y < img.getHeight(); y++) {
                    for (int x = 0; x < img.getWidth(); x++) {
                        int p = img.getPixelRGBA(x, y);
                        int a = (p >>> 24) & 0xFF;
                        if (a <= 1 && !outer(x, y)) {
                            img.setPixelRGBA(x, y, 0xFF10182A); // metal escuro (abgr)
                        } else if (a <= 1) {
                            img.setPixelRGBA(x, y, 0);
                        } else if (a == 254) {
                            img.setPixelRGBA(x, y, p | 0xFF000000);
                        }
                    }
                }
                ResourceLocation loc = ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "skinprev/" + k);
                Minecraft.getInstance().getTextureManager().register(loc, new DynamicTexture(img));
                return loc;
            } catch (Exception ex) {
                return null;
            }
        });
    }

    /** cx/feetY em pixels de tela; sc = pixels por bloco. */
    public static void draw(GuiGraphics g, float cx, float feetY, float sc, int preset, float rotDeg) {
        ResourceLocation tex = texture(preset);
        if (tex == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (model == null) {
            model = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
        }
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(cx, feetY, 150);
        ps.scale(sc, sc, sc);
        ps.translate(0, -1.5, 0);
        ps.mulPose(Axis.YP.rotationDegrees(rotDeg));
        model.rightArm.zRot = 0.06f;
        model.leftArm.zRot = -0.06f;
        Lighting.setupForEntityInInventory();
        VertexConsumer vc = g.bufferSource().getBuffer(RenderType.entityTranslucent(tex));
        model.renderToBuffer(ps, vc, 15728880, OverlayTexture.NO_OVERLAY, -1);
        g.flush();
        Lighting.setupFor3DItems();
        ps.popPose();
    }
}
