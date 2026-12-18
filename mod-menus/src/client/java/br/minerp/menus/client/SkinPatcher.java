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
    }

    private static final Map<UUID, Entry> CACHE = new HashMap<>();

    private SkinPatcher() {
    }

    /** Textura de sobreposição (só as peças) do jogador, ou null se ele não tem peças / a opção está desligada. */
    public static ResourceLocation overlayTexture(UUID id) {
        if (!RenderSystem.isOnRenderThread() || !SkinOption.enabled()) {
            return null;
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
            return null;
        }
        int[] st = PartsState.styles(id);
        if (st == null) {
            st = new int[lv.length];
            Arrays.fill(st, 1);
        }
        String sig = Arrays.toString(lv) + Arrays.toString(st);
        if (e != null && e.loc != null && sig.equals(e.sig)) {
            return e.loc;
        }
        if (e == null) {
            e = new Entry();
            CACHE.put(id, e);
        }
        release(e);
        e.sig = sig;
        e.tex = new DynamicTexture(SkinPatches.overlay(lv, st));
        e.loc = ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "cyborg/" + id.toString().replace("-", "") + "/" + Integer.toHexString(sig.hashCode()) + "_" + (System.currentTimeMillis() & 0xFFFF));
        Minecraft.getInstance().getTextureManager().register(e.loc, e.tex);
        return e.loc;
    }

    public static PlayerSkin patch(UUID id, PlayerSkin skin) {
        if (true) {
            return skin; // a skin original nunca mais é alterada (compatível com Skin Layers 3D, ETF e Iris)
        }
        if (skin == null || !RenderSystem.isOnRenderThread()) {
            return skin;
        }
        int[] lv = SkinOption.enabled() ? PartsState.get(id) : null;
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
        String sig = Arrays.toString(lv) + Arrays.toString(st);
        if (e != null && e.tex != null && e.base.equals(skin.texture()) && e.sig.equals(sig)) {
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
        SkinPatches.apply(img, lv, st);
        release(e);
        e.base = skin.texture();
        e.sig = sig;
        e.tex = new DynamicTexture(img);
        e.loc = ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "skin/" + id.toString().replace("-", "") + "/" + Integer.toHexString(sig.hashCode()) + "_" + (now & 0xFFFF));
        Minecraft.getInstance().getTextureManager().register(e.loc, e.tex);
        return with(skin, e.loc);
    }

    private static PlayerSkin with(PlayerSkin s, ResourceLocation loc) {
        return new PlayerSkin(loc, s.textureUrl(), s.capeTexture(), s.elytraTexture(), s.model(), s.secure());
    }

    private static void release(Entry e) {
        if (e != null && e.loc != null) {
            Minecraft.getInstance().getTextureManager().release(e.loc);
            e.loc = null;
            e.tex = null;
        }
    }

    /** Lê os pixels da skin direto da GPU (a textura carregada não guarda a imagem). */
    private static NativeImage readBack(ResourceLocation loc) {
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
            if (w < 64 || h < 64 || w != h) {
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
