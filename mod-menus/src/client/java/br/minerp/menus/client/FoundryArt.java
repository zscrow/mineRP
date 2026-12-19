package br.minerp.menus.client;

import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Texturas próprias, com coordenadas lógicas a 1/3 da resolução do PNG. */
final class FoundryArt {
    private FoundryArt() {}

    enum Part {
        PANEL(98,44), CARD(111,42), BLUEPRINT(116,132),
        NORMAL, ACTIVE, ACTION, MUTED, HOVER, RAIL(30,22),
        SOCKET(18,18), ACCEPT(18,18), TARGET(18,18), LOCK(14,14),
        NEEDLE(22,22), WHEEL(30,30), PINION(22,22), AXLE(14,14),
        MAP(296,140), FOCUS(42,42), KEY(16,12);

        final ResourceLocation texture;
        final int width, height;
        Part() { this(96,18); }
        Part(int width, int height) {
            this.width = width;
            this.height = height;
            texture = ResourceLocation.fromNamespaceAndPath("minerpmenus",
                    "textures/gui/foundry/" + name().toLowerCase(java.util.Locale.ROOT) + ".png");
        }

        void draw(GuiGraphics g, int x, int y) {
            g.blit(texture,x,y,0,0,width,height,width,height);
        }

        // Preserva cantos, rebites e espessura das bordas em botões de qualquer tamanho.
        void fit(GuiGraphics g, int x, int y, int w, int h) {
            if (w == width && h == height) {
                draw(g,x,y);
                return;
            }
            int k = Math.min(5, Math.min(w,h) / 2);
            for (int j=0; j<3; j++) {
                int v = j==2 ? height-k : j*k, dy = j==2 ? h-k : j*k;
                int sh = j==1 ? height-2*k : k, dh = j==1 ? h-2*k : k;
                for (int i=0; i<3; i++) {
                    int u = i==2 ? width-k : i*k, dx = i==2 ? w-k : i*k;
                    int sw = i==1 ? width-2*k : k, dw = i==1 ? w-2*k : k;
                    g.blit(texture,x+dx,y+dy,dw,dh,u,v,sw,sh,width,height);
                }
            }
        }
    }

    static void row(GuiGraphics g, int x, int y, int w, int h, String kind, boolean hover) {
        Part p = hover ? Part.HOVER : switch (kind) {
            case "selected", "equipped" -> Part.ACTIVE;
            case "action" -> Part.ACTION;
            case "locked", "disabled", "empty" -> Part.MUTED;
            default -> Part.NORMAL;
        };
        p.fit(g,x,y,w,h);
    }

    static void header(GuiGraphics g, double fuel) {
        // Escala de raiz para distinguir também as reservas pequenas.
        float charge = (float)Math.sqrt(Math.clamp(fuel / 2752.0, 0.0, 1.0));
        rotate(g, Part.NEEDLE, 73/3f, 58/3f, 256 * charge - 128);
        float angle = (Util.getMillis() % 90000) * .012f;
        rotate(g, Part.AXLE, 848/3f, 33/3f, -angle * 2);
        rotate(g, Part.PINION, 834/3f, 76/3f, -angle * 4 / 3);
        rotate(g, Part.WHEEL, 899/3f, 58/3f, angle);
    }

    private static void rotate(GuiGraphics g, Part p, float x, float y, float degrees) {
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(degrees));
        p.draw(g,-p.width/2,-p.height/2);
        g.pose().popPose();
    }
}
