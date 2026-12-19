package br.minerp.menus.client;

import br.minerp.menus.SkillKeyPayload;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;


/**
 * Roda de habilidades ativas: segure o botão do meio (scroll), arraste na direção da habilidade e solte.
 * Só as ativas entram; as passivas funcionam sozinhas.
 */
public class SkillWheelScreen extends Screen {

    private static final ResourceLocation BG = ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/gui/foundry/selector.png");
    private static final ResourceLocation GLOW = ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/gui/foundry/lit.png");
    private static final ResourceLocation GEAR = ResourceLocation.fromNamespaceAndPath("minerpmenus", "textures/gui/foundry/wheel.png");

    // ordem em volta da roda (graus; -90 = topo)
    private static final String[] SLOTS = {"head", "brain", "arms", "legs", "torso", "heart"};
    private static final double[] ANGLE = {-90, -30, 30, 90, 150, 210};
    private static final String[] NAMES = {"Cabeça", "Cérebro", "Braços", "Pernas", "Torso", "Coração"};

    private final long opened = Util.getMillis();
    private int selected = -1;

    public SkillWheelScreen() {
        super(Component.literal("Habilidades"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        // soltou o botão do meio: dispara a habilidade escolhida
        if (Util.getMillis() - opened > 120 && minecraft != null
                && GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == GLFW.GLFW_RELEASE) {
            fire();
        }
    }

    private void fire() {
        if (selected >= 0 && minecraft != null) {
            SkillHud.Info info = SkillHud.info(SLOTS[selected]);
            if (info != null && ClientPlayNetworking.canSend(SkillKeyPayload.TYPE)) {
                ClientPlayNetworking.send(new SkillKeyPayload(SLOTS[selected]));
            }
        }
        onClose();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && selected >= 0) {
            fire();
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        long now = Util.getMillis();
        double t = now / 1000.0;
        float open = Math.min(1f, (now - opened) / 170f);
        float ease = (float) (1 + 2.70158 * Math.pow(open - 1, 3) + 1.70158 * Math.pow(open - 1, 2)); // easeOutBack
        int cx = width / 2, cy = height / 2;

        // escurece o fundo suavemente
        g.fill(0, 0, width, height, (int) (90 * open) << 24);

        // seleção pelo ângulo do mouse
        double dx = mx - cx, dy = my - cy;
        selected = -1;
        if (Math.hypot(dx, dy) > 22) {
            double ang = Math.toDegrees(Math.atan2(dy, dx));
            double best = 999;
            for (int i = 0; i < 6; i++) {
                double d = Math.abs(((ang - ANGLE[i] + 540) % 360) - 180);
                if (d < best) {
                    best = d;
                    selected = i;
                }
            }
        }

        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cx, cy, 0);
        pose.scale(ease, ease, 1f);

        RenderSystem.enableBlend();
        // engrenagens girando no aro
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(ANGLE[i] + 30);
            pose.pushPose();
            pose.translate(Math.cos(a) * 80, Math.sin(a) * 80, 0);
            pose.mulPose(Axis.ZP.rotationDegrees((float) (t * 30 * (i % 2 == 0 ? 1 : -1))));
            g.blit(GEAR, -9, -9, 18, 18, 0, 0, 64, 64, 64, 64);
            pose.popPose();
        }
        g.blit(BG, -80, -80, 160, 160, 0, 0, 160, 160, 160, 160);

        // setores
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(ANGLE[i]);
            int ix = (int) Math.round(Math.cos(a) * 50), iy = (int) Math.round(Math.sin(a) * 50);
            SkillHud.Info info = SkillHud.info(SLOTS[i]);
            boolean hot = i == selected && info != null;
            if (hot) {
                float p = (float) (0.75 + 0.25 * Math.sin(t * 7));
                g.setColor(1f, 1f, 1f, p);
                g.blit(GLOW, ix - 24, iy - 24, 48, 48, 0, 0, 48, 48, 48, 48);
                g.setColor(1f, 1f, 1f, 1f);
            }
            pose.pushPose();
            pose.translate(ix, iy, 0);
            float sc = hot ? 1.6f + (float) (0.08 * Math.sin(t * 7)) : 1.25f;
            pose.scale(sc, sc, 1f);
            if (info != null) {
                g.blit(info.icon(), -8, -8, 16, 16, 0, 0, 16, 16, 16, 16);
                if (info.remainMs() > 0) {
                    int h = (int) Math.round(16.0 * info.remainMs() / Math.max(1, info.totalMs()));
                    g.fill(-8, 8 - h, 8, 8, 0xB0000000);
                }
            } else {
                g.fill(-1, -1, 1, 1, 0xFF6E4A1C);
            }
            pose.popPose();
            // nome da parte do corpo, pequeno
            pose.pushPose();
            pose.translate(Math.cos(a) * 53, Math.sin(a) * (Math.abs(iy) == 50 ? 66 : 84), 0);
            pose.scale(0.6f, 0.6f, 1f);
            int w = font.width(NAMES[i]);
            g.drawString(font, NAMES[i], -w / 2, -4, info != null ? 0xFFFFD691 : 0xFFBC9963, true);
            pose.popPose();
        }

        // centro: nome da habilidade escolhida
        if (selected >= 0) {
            SkillHud.Info info = SkillHud.info(SLOTS[selected]);
            String name = info != null ? info.name() : "Vazio";
            String sub = info == null ? "sem ativa" : info.remainMs() > 0 ? ((info.remainMs() + 999) / 1000) + "s" : SkillHud.dry(SLOTS[selected]) ? "sem carga" : "pronta";
            pose.pushPose();
            var lines = font.split(Component.literal(name), 77);
            pose.scale(.62f, .62f, 1f);
            int y = -5 * (lines.size() + 1);
            for (var line : lines) {
                g.drawString(font, line, -font.width(line) / 2, y, 0xFFFFE6B4, true);
                y += 10;
            }
            g.drawString(font, sub, -font.width(sub) / 2, y+1, info != null && info.remainMs() == 0
                    && !SkillHud.dry(SLOTS[selected]) ? HudPlate.READY : HudPlate.GOLD, true);
            pose.popPose();
        } else {
            pose.pushPose();
            pose.scale(0.55f, 0.55f, 1f);
            String s = "arraste";
            g.drawString(font, s, -font.width(s) / 2, -4, 0xFFBFA77A, false);
            pose.popPose();
        }
        pose.popPose();
        RenderSystem.disableBlend();
    }

}
