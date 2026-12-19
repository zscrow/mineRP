package br.minerp.menus.client;

import br.minerp.menus.MinerpMenus;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.resources.PlayerSkin;
import org.lwjgl.opengl.GL11;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Cria, por jogador, uma cópia da skin dele com os pedaços ciborgue pintados e a entrega no lugar da
 * original (PlayerSkin). Como é só uma skin comum, funciona junto de Skin Layers 3D, Iris, ETF etc.
 */
public final class SkinPatcher {

    private static final class Entry {
        ResourceLocation base;
        String sig;
        ResourceLocation loc;
        DynamicTexture tex;
        long retryAt;
        NativeImage orig; // skin sem as peças, para repintar o brilho
        int[] lv, st;
        boolean slim;
        int animKey = -1;
    }

    private static final Map<UUID, Entry> CACHE = new HashMap<>();

    private SkinPatcher() {
    }

    public static PlayerSkin patch(UUID id, PlayerSkin skin) {

        if (skin == null || !RenderSystem.isOnRenderThread()) {
            return skin;
        }
        int[] lv = PartsState.get(id);
        boolean any = false;
        if (lv != null) {
            for (int v : lv) {
                any |= v > 0;
            }
        }
        Entry e = CACHE.get(id);
        if (!any) {
            if (e != null) {
                release(CACHE.remove(id));
            }
            return skin;
        }
        int[] st = PartsState.styles(id);
        if (st == null) {
            st = new int[lv.length];
            Arrays.fill(st, 1);
        }
        String sig = skin.model().name() + Arrays.toString(lv) + Arrays.toString(st);
        if (e != null && e.tex != null && e.base.equals(skin.texture()) && e.sig.equals(sig)) {
            animate(id, e);
            return with(skin, e.loc);
        }
        if (e == null) {
            e = new Entry();
            CACHE.put(id, e);
        }
        long now = System.currentTimeMillis();
        if (now < e.retryAt) {
            return skin;
        }
        NativeImage img = readBack(skin.texture());
        if (img == null) {
            e.retryAt = now + 500; // a skin ainda está carregando
            return skin;
        }
        release(e);
        e.orig = new NativeImage(img.getWidth(), img.getHeight(), false);
        e.orig.copyFrom(img);
        e.lv = lv;
        e.st = st;
        e.animKey = -1;
        SkinPatches.pulse = 0.5f;
        SkinPatches.flash = 0f;
        e.slim = skin.model() == PlayerSkin.Model.SLIM;
        SkinPatches.apply(img, lv, st, e.slim);
        e.base = skin.texture();
        e.sig = sig;
        e.tex = new DynamicTexture(img);
        e.loc = ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "skin/" + id.toString().replace("-", "") + "/" + Integer.toHexString(sig.hashCode()) + "_" + (now & 0xFFFF));
        Minecraft.getInstance().getTextureManager().register(e.loc, e.tex);
        return with(skin, e.loc);
    }

    /** Repinta o brilho (pulso lento + clarão quando a habilidade toca) sem trocar a textura de lugar. */
    private static void animate(UUID id, Entry e) {
        if (e.orig == null || e.tex == null || e.tex.getPixels() == null) {
            return;
        }
        float pulse = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() / 450.0);
        float flash = 0f;
        int key = Math.round(pulse * 6) * 16 + Math.round(flash * 8);
        if (key == e.animKey) {
            return;
        }
        e.animKey = key;
        NativeImage px = e.tex.getPixels();
        px.copyFrom(e.orig);
        SkinPatches.pulse = Math.round(pulse * 6) / 6f;
        SkinPatches.flash = Math.round(flash * 8) / 8f;
        SkinPatches.apply(px, e.lv, e.st, e.slim);
        e.tex.upload();
    }

    private static PlayerSkin with(PlayerSkin s, ResourceLocation loc) {
        return new PlayerSkin(loc, s.textureUrl(), s.capeTexture(), s.elytraTexture(), s.model(), s.secure());
    }

    static void clear() {
        CACHE.values().forEach(SkinPatcher::release);
        CACHE.clear();
        SkinPreview.clear();
    }

    static void forget(UUID id) {
        release(CACHE.remove(id));
    }

    private static void release(Entry e) {
        if (e != null && e.orig != null) {
            e.orig.close();
            e.orig = null;
        }
        if (e != null && e.loc != null) {
            Minecraft.getInstance().getTextureManager().release(e.loc);
            e.loc = null;
            e.tex = null;
        }
    }

    /** Lê os pixels da skin direto da GPU (a textura carregada não guarda a imagem). */
    static NativeImage readBack(ResourceLocation loc) {
        try {
            String dbg = System.getProperty("minerp.debugskin");
            if (dbg != null) {
                try (java.io.InputStream in = java.nio.file.Files.newInputStream(java.nio.file.Path.of(dbg))) {
                    return NativeImage.read(in);
                }
            }
            AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(loc);
            t.bind();
            int w = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int h = GlStateManager._getTexLevelParameter(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w < 64 || w % 64 != 0 || w != h) {
                return null;
            }
            NativeImage img = new NativeImage(w, h, false);
            img.downloadTexture(0, false);
            boolean filled = false;
            for (int y = 0; y < h && !filled; y += 4) {
                for (int x = 0; x < w; x += 4) {
                    if (((img.getPixelRGBA(x, y) >>> 24) & 0xFF) > 0) {
                        filled = true;
                        break;
                    }
                }
            }
            if (!filled) {
                img.close();
                return null;
            }
            return img;
        } catch (Exception ex) {
            MinerpMenus.LOGGER.warn("Não consegui ler a skin {}: {}", loc, ex.toString());
            return null;
        }
    }
}
