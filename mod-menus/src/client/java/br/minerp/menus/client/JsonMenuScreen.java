package br.minerp.menus.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tela desenhada a partir de um JSON (assets/&lt;ns&gt;/menus/&lt;id&gt;.json).
 * Elementos: image, text, item, bar, button. Coordenadas são relativas ao canto do menu.
 */
public class JsonMenuScreen extends Screen {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([A-Za-z0-9_]+)}");
    private static final Pattern CONDITION = Pattern.compile("^\\s*([A-Za-z0-9_]+)\\s*(>=|<=|==|!=|>|<)\\s*(-?[0-9.]+)\\s*$");

    private record Keep(String id, float x, float y, float zoom, long at) {
    }

    private static Keep keep;
    private final String menuId;
    private final JsonObject def;
    private final Map<String, String> data;
    private final int vw;
    private final int vh;
    private float scale = 1f;
    private int ox;
    private int oy;

    private final Map<String, ItemStack> itemCache = new HashMap<>();
    private final List<Btn> buttons = new ArrayList<>();

    private record Btn(int x, int y, int w, int h, JsonObject e, boolean world) {
    }

    // "pan": área com arrastar (mouse) e zoom (roda) para os elementos com "world": true
    private final JsonObject pan;
    private float camX;
    private float camY;
    private float zoom = 1f;
    private boolean pressing;
    private boolean dragged;
    private double pressX;
    private double pressY;
    private final List<double[]> models = new ArrayList<>();
    private JsonObject preview;
    private int trial;
    private JsonObject treeTarget;
    private JsonObject hoveredRow;
    private long hoveredSince;
    int top() { return oy; }
    String value(String key) { return data.get(key); }

    void updateFuel(String[] values) {
        if (menuId.equals("tanque") || (menuId.equals("perfil") && "1".equals(data.get("self")))) {
            data.put("secs", values[1]);
            data.put("coal", values[2]);
            data.put("lava", values[3]);
            data.put("blaze", values[4]);
            numCache.clear();
        }
    }
    private long openAt;
    static boolean skipAnim;

    String menuId() {
        return menuId;
    }

    String selection() {
        return data.get("sel");
    }

    public JsonMenuScreen(String id, JsonObject def, Map<String, String> data) {
        super(Component.literal(str(def, "title", id)));
        this.menuId = id;
        this.def = def;
        this.data = data;
        this.vw = intOf(def, "width", 320);
        this.vh = intOf(def, "height", 220);
        this.pan = def.has("pan") ? def.getAsJsonObject("pan") : null;
        if (pan != null) {
            camX = floatOf(pan, "cx", 0);
            camY = floatOf(pan, "cy", 0);
            zoom = floatOf(pan, "zoom", 1f);
            if (Minecraft.getInstance().screen instanceof JsonMenuScreen previous && previous.treeTarget != null) {
                treeTarget = previous.treeTarget;
                camX = intOf(treeTarget, "focusX", 0);
                camY = intOf(treeTarget, "focusY", 0);
                if (previous.menuId.equals("equipamento")) {
                    zoom = .84f;
                    keepApplied = true;
                }
            }
        }
    }

    private boolean keepApplied;

    private void applyKeep() {
        Keep k = keep;
        if (!keepApplied && pan != null) {
            keepApplied = true;
            if (k != null && k.id.equals(menuId) && System.currentTimeMillis() - k.at < 60000) {
                camX = k.x;
                camY = k.y;
                zoom = k.zoom;
            }
        }
    }

    @Override
    public void removed() {
        if (pan != null) {
            keep = new Keep(menuId, camX, camY, zoom, System.currentTimeMillis());
        }
        super.removed();
    }

    @Override
    protected void init() {
        openAt = skipAnim ? Util.getMillis() - 1000 : Util.getMillis();
        skipAnim = false;
        applyKeep();
        float fit = Math.min((width - 8f) / vw, (height - 30f) / vh);
        scale = Math.max(0.25f, Math.min(fit, floatOf(def, "maxScale", 1f)));
        ox = Math.round((width - vw * scale) / 2f);
        oy = Math.round((height - vh * scale) / 2f);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ desenho

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);

        PoseStack pose = g.pose();
        pose.pushPose();
        float anim = Math.min(1f, (Util.getMillis() - openAt) / 260f);
        float ease = 1f - (1f - anim) * (1f - anim) * (1f - anim);
        float grow = 0.92f + 0.08f * ease;
        pose.translate(ox + vw * scale * (1f - grow) / 2f, oy + vh * scale * (1f - grow) / 2f + (1f - ease) * 10f, 0);
        pose.scale(scale * grow, scale * grow, 1f);

        double lx = (mouseX - ox) / scale;
        double ly = (mouseY - oy) / scale;
        String[] tooltip = {null};
        if (menuId.equals("tanque")) refreshStock();
        JsonObject lastHover = hoveredRow;
        hoveredRow = null;
        buttons.clear();
        models.clear();
        preview = null;
        trial = -1;

        if (def.has("background")) {
            JsonObject background = def.getAsJsonObject("background");
            drawImage(g, background, 0, 0, vw, vh);
            if (boolOf(background, "instruments", false)) {
                FoundryArt.header(g, data.containsKey("secs") ? number(data.get("secs")) : SkillHud.fuel());
            }
        }

        JsonArray elements = def.has("elements") ? def.getAsJsonArray("elements") : new JsonArray();

        if (pan != null) {
            int pvx = intOf(pan, "x", 0), pvy = intOf(pan, "y", 0), pvw = intOf(pan, "w", vw), pvh = intOf(pan, "h", vh);
            float pcx = pvx + pvw / 2f, pcy = pvy + pvh / 2f;
            boolean inView = lx >= pvx && lx < pvx + pvw && ly >= pvy && ly < pvy + pvh;
            double wx = (lx - pcx) / zoom + camX;
            double wy = (ly - pcy) / zoom + camY;
            if (boolOf(pan, "blueprint", false)) FoundryArt.Part.MAP.draw(g, pvx-2, pvy-2);
            g.enableScissor(Math.round(ox + pvx * scale), Math.round(oy + pvy * scale),
                    Math.round(ox + (pvx + pvw) * scale), Math.round(oy + (pvy + pvh) * scale));
            pose.pushPose();
            pose.translate(pcx, pcy, 0);
            pose.scale(zoom, zoom, 1f);
            pose.translate(-camX, -camY, 0);
            float hw = pvw / (2f * zoom) + 40, hh = pvh / (2f * zoom) + 40;
            for (JsonElement el : elements) {
                JsonObject e = el.getAsJsonObject();
                if (boolOf(e, "world", false) && onScreen(e, camX - hw, camX + hw, camY - hh, camY + hh) && visible(e)) {
                    drawElement(g, e, wx, wy, inView, true, tooltip);
                }
            }
            if (treeTarget != null) {
                int x = intOf(treeTarget, "focusX", 0), y = intOf(treeTarget, "focusY", 0);
                FoundryArt.Part.FOCUS.draw(g,x-21,y-21);
            }
            pose.popPose();
            g.disableScissor();
        }
        for (JsonElement el : elements) {
            JsonObject e = el.getAsJsonObject();
            if (!boolOf(e, "world", false) && visible(e)) {
                drawElement(g, e, lx, ly, true, false, tooltip);
            }
        }

        pose.popPose();

        if (minecraft != null && minecraft.player != null && anim >= 1f) {
            for (double[] m : models) {
                boolean world = m[5] > 0;
                float pcx = 0, pcy = 0;
                float f = scale;
                double x1 = m[0], y1 = m[1], x2 = m[0] + m[2], y2 = m[1] + m[3];
                double sc = m[4];
                if (world && pan != null) {
                    pcx = intOf(pan, "x", 0) + intOf(pan, "w", vw) / 2f;
                    pcy = intOf(pan, "y", 0) + intOf(pan, "h", vh) / 2f;
                    x1 = pcx + (x1 - camX) * zoom;
                    x2 = pcx + (x2 - camX) * zoom;
                    y1 = pcy + (y1 - camY) * zoom;
                    y2 = pcy + (y2 - camY) * zoom;
                    sc *= zoom;
                    g.enableScissor(Math.round(ox + intOf(pan, "x", 0) * scale), Math.round(oy + intOf(pan, "y", 0) * scale),
                            Math.round(ox + (intOf(pan, "x", 0) + intOf(pan, "w", vw)) * scale),
                            Math.round(oy + (intOf(pan, "y", 0) + intOf(pan, "h", vh)) * scale));
                }
                InventoryScreen.renderEntityInInventoryFollowsMouse(g,
                        (int) Math.round(ox + x1 * f), (int) Math.round(oy + y1 * f), (int) Math.round(ox + x2 * f), (int) Math.round(oy + y2 * f),
                        (int) Math.max(1, Math.round(sc * f)), 0.0625f, mouseX, mouseY, minecraft.player);
                if (world && pan != null) {
                    g.disableScissor();
                }
            }
        }

        if (preview != null && anim >= 1f) {
            float cx = ox + (intOf(preview, "x", 0) + intOf(preview, "w", 0) / 2f) * scale;
            float cy = oy + (intOf(preview, "y", 0) + intOf(preview, "h", 0) / 2f) * scale;
            float rot = 180f + 22f * (float) Math.sin(Util.getMillis() / 1300.0);
            SkinPreview.draw(g, data, str(preview, "part", "all"), trial, cx, cy,
                    intOf(preview, "h", 100) * scale, rot, menuId.equals("oficina"));
        }

        if (lastHover != hoveredRow) hoveredSince = Util.getMillis();
        if (hoveredRow != null && Util.getMillis() - hoveredSince < 350) return;
        if (tooltip[0] != null && !tooltip[0].isEmpty()) {
            List<Component> lines = new ArrayList<>();
            for (String line : tooltip[0].split("\\\\n|\n")) {
                for (var wrapped : font.getSplitter().splitLines(Component.literal(line), Math.min(245, width - 28), net.minecraft.network.chat.Style.EMPTY)) {
                    var composite = Component.empty();
                    wrapped.visit((style, content) -> {
                        composite.append(Component.literal(content).withStyle(style));
                        return java.util.Optional.empty();
                    }, net.minecraft.network.chat.Style.EMPTY);
                    lines.add(composite);
                }
            }
            g.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
    }

    private void refreshStock() {
        if (minecraft.player == null) return;
        int coal = 0, lava = 0, blaze = 0;
        for (ItemStack stack : minecraft.player.getInventory().items) {
            switch (br.minerp.menus.FuelTank.fuelType(stack)) {
                case 0 -> coal += stack.getCount();
                case 1 -> lava += stack.getCount();
                case 2 -> blaze += stack.getCount();
            }
        }
        numCache.put("inv_coal", (double) coal);
        numCache.put("inv_lava", (double) lava);
        numCache.put("inv_blaze", (double) blaze);
        numCache.put("inv_total", (double) (coal + lava + blaze));
    }

    private void drawElement(GuiGraphics g, JsonObject e, double lx, double ly, boolean canHover, boolean world, String[] tooltip) {
        int x = intOf(e, "x", 0);
        int y = intOf(e, "y", 0);
        int w = intOf(e, "w", 16);
        int h = intOf(e, "h", 16);
        boolean hover = canHover && lx >= x && lx < x + w && ly >= y && ly < y + h;
        String type = str(e, "type", "");
        switch (type) {
            case "image" -> {
                drawImage(g, e, x, y, w, h);
                if (hover && e.has("tooltip")) {
                    tooltip[0] = fill(str(e, "tooltip", ""));
                }
            }
            case "text" -> drawText(g, e, x, y);
            case "steam" -> drawSteam(g, e, x, y, w, h);
            case "line" -> drawLine(g, e);
            case "playermodel" -> models.add(new double[]{x, y, w, h, intOf(e, "scale", 40), world ? 1 : 0});
            case "skinmodel" -> preview = e;
            case "panel" -> {
                if (e.has("metal")) {
                    FoundryArt.Part part = switch (str(e, "metal", "")) {
                        case "blueprint" -> FoundryArt.Part.BLUEPRINT;
                        case "card" -> FoundryArt.Part.CARD;
                        default -> FoundryArt.Part.PANEL;
                    };
                    part.fit(g,x,y,w,h);
                    return;
                }
                g.fill(x, y, x + w, y + h, color(e, "border", 0xFF78512D));
                g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color(e, "color", 0xFF211A14));
            }
            case "fuelitem" -> {
                if (minecraft.player == null) return;
                ItemStack stack = minecraft.player.getInventory().items.get(intOf(e, "index", 0));
                boolean valid = br.minerp.menus.FuelTank.fuelType(stack) >= 0;
                (valid ? (hover ? FoundryArt.Part.TARGET : FoundryArt.Part.ACCEPT)
                        : FoundryArt.Part.SOCKET).draw(g, x, y);
                if (!stack.isEmpty()) {
                    g.renderItem(stack, x + 1, y + 1);
                    g.renderItemDecorations(font, stack, x + 1, y + 1);
                    if (hover) tooltip[0] = stack.getHoverName().getString() + (valid
                            ? "\n§aClique para guardar a pilha.\n§7Botão direito guarda uma unidade."
                            : "\n§7A caldeira não aceita este item.");
                }
                if (valid) buttons.add(new Btn(x, y, w, h, e, false));
            }
            case "face" -> drawFace(g, e, x, y, w);
            case "item" -> drawItem(g, e, x, y);
            case "bar" -> drawBar(g, e, x, y, w, h);
            case "button" -> {
                boolean clickable = e.has("action") && !boolOf(e, "disabled", false);
                if (clickable) buttons.add(new Btn(x, y, w, h, e, world));
                if (e.has("row")) {
                    if (hover) hoveredRow = e;
                    drawRow(g, e, x, y, w, h, hover && clickable);
                }
                else drawButton(g, e, x, y, w, h, hover && clickable);
                if (hover && e.has("trial")) trial = intOf(e, "trial", -1);
                if (hover && e.has("tooltip")) {
                    tooltip[0] = fill(str(e, "tooltip", ""));
                }
            }
            default -> {
            }
        }
    }

    private void drawImage(GuiGraphics g, JsonObject e, int x, int y, int w, int h) {
        if (!e.has("texture")) {
            return;
        }
        ResourceLocation tex = ResourceLocation.parse(str(e, "texture", ""));
        int tw = intOf(e, "tw", w);
        int th = intOf(e, "th", h);
        float spin = floatOf(e, "spin", 0f);
        float pulse = floatOf(e, "pulse", 0f);
        double t = Util.getMillis() / 1000.0;
        boolean fade = pulse > 0f;
        if (fade) {
            float a = (float) (0.55 + 0.45 * Math.sin(t * pulse * 2 * Math.PI));
            RenderSystem.enableBlend();
            g.setColor(1f, 1f, 1f, a);
        }
        if (spin != 0f) {
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(x + w / 2f, y + h / 2f, 0);
            pose.mulPose(Axis.ZP.rotationDegrees((float) (t * spin)));
            g.blit(tex, -w / 2, -h / 2, w, h, intOf(e, "u", 0), intOf(e, "v", 0), intOf(e, "uw", tw), intOf(e, "vh", th), tw, th);
            pose.popPose();
        } else {
            g.blit(tex, x, y, w, h, intOf(e, "u", 0), intOf(e, "v", 0), intOf(e, "uw", tw), intOf(e, "vh", th), tw, th);
        }
        if (fade) {
            g.setColor(1f, 1f, 1f, 1f);
            RenderSystem.disableBlend();
        }
    }

    /** Fumaça de vapor subindo dentro da área (x,y,w,h). Propriedade "count" = quantidade de baforadas. */
    private void drawSteam(GuiGraphics g, JsonObject e, int x, int y, int w, int h) {
        int n = intOf(e, "count", 8);
        double t = Util.getMillis() / (double) intOf(e, "period", 4000);
        int base = color(e, "color", 0xFFDDE6EA) & 0xFFFFFF;
        for (int i = 0; i < n; i++) {
            double phase = (t + i / (double) n) % 1.0;
            double fx = (i * 0.61803) % 1.0;
            double px = x + fx * w + Math.sin((t + i) * 6.0) * 3;
            double py = y + h - phase * h;
            int size = (int) (2 + phase * 6);
            int alpha = (int) ((1 - phase) * 70);
            if (alpha > 3) {
                g.fill((int) px, (int) py, (int) px + size, (int) py + size, (alpha << 24) | base);
            }
        }
    }

    /** Rosto da skin de um jogador (texto = nome, aceita {placeholders}). */
    private void drawFace(GuiGraphics g, JsonObject e, int x, int y, int size) {
        String name = fill(str(e, "text", ""));
        ResourceLocation skin = DefaultPlayerSkin.getDefaultTexture();
        if (minecraft != null && minecraft.getConnection() != null) {
            PlayerInfo info = minecraft.getConnection().getPlayerInfo(name);
            if (info != null) {
                skin = info.getSkin().texture();
            }
        }
        PlayerFaceRenderer.draw(g, skin, x, y, size);
    }

    /** Linha reta entre (x1,y1) e (x2,y2), com espessura "width" e cor "color". */
    private void drawLine(GuiGraphics g, JsonObject e) {
        float x1 = floatOf(e, "x1", 0), y1 = floatOf(e, "y1", 0);
        float x2 = floatOf(e, "x2", 0), y2 = floatOf(e, "y2", 0);
        int wd = Math.max(1, intOf(e, "width", 2));
        int color = color(e, "color", 0xFFFFFFFF);
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x1, y1, 0);
        pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        g.fill(0, -wd / 2, Math.round(len), -wd / 2 + wd, color);
        pose.popPose();
    }

    private void drawText(GuiGraphics g, JsonObject e, int x, int y) {
        String text = fill(str(e, "text", ""));
        float s = floatOf(e, "scale", 1f);
        int color = color(e, "color", 0xFFFFFFFF);
        int limit = intOf(e, "maxWidth", 0);
        if (limit > 0 && font.width(text) * s > limit) {
            text = font.plainSubstrByWidth(text, (int)(limit / s) - font.width("...")) + "...";
        }
        boolean shadow = boolOf(e, "shadow", true);
        String align = str(e, "align", "left");
        int lineHeight = intOf(e, "lineHeight", 10);

        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(s, s, 1f);
        int ly = 0;
        for (String line : text.split("\\\\n|\n")) {
            int w = font.width(line);
            int dx = switch (align) {
                case "center" -> -w / 2;
                case "right" -> -w;
                default -> 0;
            };
            g.drawString(font, line, dx, ly, color, shadow);
            ly += lineHeight;
        }
        pose.popPose();
    }

    private void drawItem(GuiGraphics g, JsonObject e, int x, int y) {
        String id = str(e, "item", "minecraft:air");
        ItemStack stack = itemCache.computeIfAbsent(id,
                key -> new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(key))));
        float s = floatOf(e, "scale", 1f);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(s, s, 1f);
        g.renderItem(stack, 0, 0);
        pose.popPose();
    }

    private void drawBar(GuiGraphics g, JsonObject e, int x, int y, int w, int h) {
        double value = number(fill(str(e, "value", "0")));
        double max = number(fill(str(e, "max", "1")));
        double ratio = max <= 0 ? 0 : Math.max(0, Math.min(1, value / max));
        int border = color(e, "border", 0xFF000000);
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color(e, "back", 0xFF202020));
        int filled = (int) Math.round((w - 2) * ratio);
        if (filled > 0) {
            g.fill(x + 1, y + 1, x + 1 + filled, y + h - 1, color(e, "color", 0xFF59D86B));
            g.fill(x + 1, y + 1, x + 1 + filled, y + 2, color(e, "shine", 0x55FFFFFF));
        }
        if (boolOf(e,"ticks",false)) {
            for (int i=1;i<10;i++) {
                int dx=x+1+(w-2)*i/10;
                g.fill(dx,y+1,dx+1,y+h-1,0x990D1115);
            }
        }
        if (e.has("text")) {
            String text = fill(str(e, "text", ""));
            g.drawString(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2 + 1, 0xFFFFFFFF, true);
        }
    }

    /** Linha de inventário com ícone e nome ajustado à largura disponível. */
    private void drawRow(GuiGraphics g, JsonObject e, int x, int y, int w, int h, boolean hover) {
        String kind = str(e, "row", "");
        boolean locked = kind.equals("locked"), equipped = kind.equals("equipped");
        FoundryArt.row(g, x, y, w, h, kind, hover);
        int left = x + 5, right = x + w - 5;
        if (locked) {
            FoundryArt.Part.LOCK.draw(g,x+4,y+(h-14)/2);
            left += 16;
        } else if (e.has("icon")) {
            int size = Math.min(16, h - 2);
            g.blit(ResourceLocation.parse(str(e, "icon", "")), x + 4, y + (h - size) / 2,
                    size, size, 0, 0, 16, 16, 16, 16);
            left += size + 1;
        }
        if (e.has("swatch")) {
            int c = color(e, "swatch", 0xFF694F34);
            g.fill(x + 5, y + 4, x + 12, y + h - 4, c);
            g.fill(x + 4, y + 4, x + 11, y + 5, 0x66FFFFFF);
            left += 11;
        }
        if (e.has("badge")) {
            String badge = fill(str(e, "badge", ""));
            int bw = Math.min(21, font.width(badge) + 4);
            if (boolOf(e,"keycap",false)) {
                bw = Math.max(13,bw);
                FoundryArt.Part.KEY.fit(g,right-bw,y+h/2-6,bw,12);
            }
            HudPlate.label(g, badge, right - bw / 2, y + h / 2, bw - 3, equipped ? HudPlate.READY : HudPlate.GOLD);
            right -= bw + 1;
        }
        int color = hover ? 0xFFFFF4D7 : (locked || kind.equals("disabled")) ? 0xFFAC9682 :
                kind.equals("empty") ? 0xFFC8B294 : equipped || kind.equals("selected") ? HudPlate.READY : 0xFFFFE8C3;
        String title = fill(str(e, "text", ""));
        float size = Math.min(floatOf(e, "scale", .85f), (right - left) / (float)Math.max(1, font.width(title)));
        float tx = boolOf(e, "center", !e.has("icon") && !e.has("swatch")) ?
                (left + right - size * font.width(title)) / 2f : left;
        g.pose().pushPose();
        g.pose().translate(tx, y + (h - 8 * size) / 2f, 0);
        g.pose().scale(size, size, 1f);
        g.drawString(font, title, 0, 0, color, true);
        g.pose().popPose();
    }

    private void drawButton(GuiGraphics g, JsonObject e, int x, int y, int w, int h, boolean hover) {
        if (e.has("texture")) {
            String key = hover && e.has("hover") ? "hover" : "texture";
            JsonObject img = new JsonObject();
            img.addProperty("texture", str(e, key, ""));
            img.addProperty("tw", intOf(e, "tw", w));
            img.addProperty("th", intOf(e, "th", h));
            drawImage(g, img, x, y, w, h);
        } else {
            g.fill(x, y, x + w, y + h, hover ? color(e, "hoverColor", 0xFF6E4A1C) : color(e, "color", 0xFF4A3214));
        }
        if (e.has("text")) {
            String text = fill(str(e, "text", ""));
            int tc = color(e, hover ? "hoverTextColor" : "textColor", hover ? 0xFFFFFFFF : 0xFFF2D9A6);
            float size = Math.min(floatOf(e, "scale", 1f), (w - 5f) / Math.max(1, font.width(text)));
            g.pose().pushPose();
            g.pose().translate(x + w / 2f, y + (h - 8 * size) / 2f, 0);
            g.pose().scale(size, size, 1);
            g.drawString(font, text, -font.width(text) / 2, 0, tc, true);
            g.pose().popPose();
        }
    }

    // ------------------------------------------------------------------ cliques

    private boolean inPan(double lx, double ly) {
        return pan != null && lx >= intOf(pan, "x", 0) && lx < intOf(pan, "x", 0) + intOf(pan, "w", vw)
                && ly >= intOf(pan, "y", 0) && ly < intOf(pan, "y", 0) + intOf(pan, "h", vh);
    }

    private Btn hit(double lx, double ly, boolean world) {
        for (int i = buttons.size() - 1; i >= 0; i--) {
            Btn b = buttons.get(i);
            if (b.world != world) {
                continue;
            }
            double px = lx, py = ly;
            if (world) {
                float pcx = intOf(pan, "x", 0) + intOf(pan, "w", vw) / 2f;
                float pcy = intOf(pan, "y", 0) + intOf(pan, "h", vh) / 2f;
                px = (lx - pcx) / zoom + camX;
                py = (ly - pcy) / zoom + camY;
            }
            if (px >= b.x && px < b.x + b.w && py >= b.y && py < b.y + b.h) {
                return b;
            }
        }
        return null;
    }

    private void click(Btn b) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        runAction(b.e);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1) {
            Btn b = hit((mouseX - ox) / scale, (mouseY - oy) / scale, false);
            if (b != null && b.e.has("right")) {
                JsonObject action = new JsonObject();
                action.addProperty("action", b.e.get("right").getAsString());
                runAction(action);
                return true;
            }
        }
        if (button == 0) {
            double lx = (mouseX - ox) / scale;
            double ly = (mouseY - oy) / scale;
            Btn fixed = hit(lx, ly, false);
            if (fixed != null) {
                click(fixed);
                return true;
            }
            if (inPan(lx, ly)) {
                pressing = true;
                dragged = false;
                pressX = mouseX;
                pressY = mouseY;
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (pressing && button == 0) {
            if (Math.abs(mouseX - pressX) + Math.abs(mouseY - pressY) > 4) {
                dragged = true;
            }
            if (dragged) {
                camX -= (float) (dx / (scale * zoom));
                camY -= (float) (dy / (scale * zoom));
                clampCam();
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (pressing && button == 0) {
            pressing = false;
            if (!dragged) {
                Btn b = hit((mouseX - ox) / scale, (mouseY - oy) / scale, true);
                if (b != null) {
                    click(b);
                }
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double lx = (mouseX - ox) / scale;
        double ly = (mouseY - oy) / scale;
        if (inPan(lx, ly)) {
            float pcx = intOf(pan, "x", 0) + intOf(pan, "w", vw) / 2f;
            float pcy = intOf(pan, "y", 0) + intOf(pan, "h", vh) / 2f;
            float before = zoom;
            zoom = Math.max(floatOf(pan, "min", 0.3f), Math.min(floatOf(pan, "max", 2f), zoom * (float) Math.pow(1.15, scrollY)));
            // mantém o ponto sob o mouse no mesmo lugar
            camX += (float) ((lx - pcx) * (1 / before - 1 / zoom));
            camY += (float) ((ly - pcy) * (1 / before - 1 / zoom));
            clampCam();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private boolean onScreen(JsonObject e, float minX, float maxX, float minY, float maxY) {
        float x0, x1, y0, y1;
        if (e.has("x1")) {
            x0 = Math.min(floatOf(e, "x1", 0), floatOf(e, "x2", 0));
            x1 = Math.max(floatOf(e, "x1", 0), floatOf(e, "x2", 0));
            y0 = Math.min(floatOf(e, "y1", 0), floatOf(e, "y2", 0));
            y1 = Math.max(floatOf(e, "y1", 0), floatOf(e, "y2", 0));
        } else {
            x0 = intOf(e, "x", 0);
            y0 = intOf(e, "y", 0);
            x1 = x0 + intOf(e, "w", 16);
            y1 = y0 + intOf(e, "h", 16);
        }
        return x1 >= minX && x0 <= maxX && y1 >= minY && y0 <= maxY;
    }

    private void clampCam() {
        if (pan == null || !pan.has("bw")) {
            return;
        }
        float bx = floatOf(pan, "bx", 0), by = floatOf(pan, "by", 0), bw = floatOf(pan, "bw", 0), bh = floatOf(pan, "bh", 0);
        camX = Math.max(bx, Math.min(bx + bw, camX));
        camY = Math.max(by, Math.min(by + bh, camY));
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (minecraft.options.keyInventory.matches(key, scan) && minecraft.player != null) {
            if (menuId.equals("tanque") && "1".equals(data.get("inventory"))) returnInventory();
            else onClose();
            return true;
        }
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            if (menuId.equals("equipamento") && minecraft.player != null && !"0".equals(data.getOrDefault("sel", "0"))) {
                minecraft.player.connection.sendCommand("modslot 0");
                return true;
            }
            if (menuId.equals("tanque") && "1".equals(data.get("sel"))) {
                data.put("sel", "0");
                numCache.clear();
                return true;
            }
            if (menuId.equals("ajuda_arvore") || menuId.equals("ajuda_equipamento")) {
                MenuManager.open(menuId.equals("ajuda_arvore") ? "modificacoes" : "equipamento", data);
                return true;
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private void returnInventory() {
        if (minecraft.player != null) minecraft.setScreen(new InventoryScreen(minecraft.player));
    }

    private void runAction(JsonObject e) {
        buttons.clear();
        String action = fill(str(e, "action", ""));
        Minecraft mc = Minecraft.getInstance();
        if (menuId.equals("equipamento")) treeTarget = e.has("focusX") ? e : null;
        if (action.equals("inventory") && menuId.equals("tanque")) {
            returnInventory();
        } else if (action.equals("close")) {
            onClose();
        } else if (action.startsWith("command:")) {
            String command = action.substring("command:".length()).trim();
            while (command.startsWith("/")) {
                command = command.substring(1);
            }
            if (!command.isEmpty() && mc.getConnection() != null) {
                mc.getConnection().sendCommand(command);
            }
            if (boolOf(e, "close", false)) {
                onClose();
            }
        } else if (action.startsWith("set:")) {
            for (String kv : action.substring(4).split("\\|")) {
                String[] p = kv.split("=", 2);
                if (p.length == 2) {
                    data.put(p[0].trim(), p[1].trim());
                }
            }
            numCache.clear();
        } else if (action.startsWith("menu:")) {
            MenuManager.open(action.substring("menu:".length()).trim(), data);
        }
    }

    // ------------------------------------------------------------------ utilidades

    private String fill(String text) {
        Matcher m = PLACEHOLDER.matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(data.getOrDefault(m.group(1), "-")));
        }
        m.appendTail(out);
        return out.toString().replace('&', '§');
    }

    private record Cond(String key, String op, double value) {
    }

    private final java.util.IdentityHashMap<JsonObject, Cond[]> condCache = new java.util.IdentityHashMap<>();
    private final Map<String, Double> numCache = new java.util.HashMap<>();

    private boolean visible(JsonObject e) {
        if (!e.has("if")) {
            return true;
        }
        Cond[] cs = condCache.get(e);
        if (cs == null) {
            List<Cond> list = new ArrayList<>();
            for (String part : str(e, "if", "").split("&&")) {
                Matcher m = CONDITION.matcher(part);
                if (m.matches()) {
                    list.add(new Cond(m.group(1), m.group(2), Double.parseDouble(m.group(3))));
                }
            }
            cs = list.toArray(new Cond[0]);
            condCache.put(e, cs);
        }
        for (Cond c : cs) {
            double left = numCache.computeIfAbsent(c.key(), k -> number(data.getOrDefault(k, "0")));
            boolean ok = switch (c.op()) {
                case ">" -> left > c.value();
                case ">=" -> left >= c.value();
                case "<" -> left < c.value();
                case "<=" -> left <= c.value();
                case "==" -> left == c.value();
                default -> left != c.value();
            };
            if (!ok) {
                return false;
            }
        }
        return true;
    }

    private static double number(String s) {
        try {
            return Double.parseDouble(s.replace(",", ".").trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static String str(JsonObject o, String key, String def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : def;
    }

    private static int intOf(JsonObject o, String key, int def) {
        return o.has(key) ? o.get(key).getAsInt() : def;
    }

    private static float floatOf(JsonObject o, String key, float def) {
        return o.has(key) ? o.get(key).getAsFloat() : def;
    }

    private static boolean boolOf(JsonObject o, String key, boolean def) {
        return o.has(key) ? o.get(key).getAsBoolean() : def;
    }

    private static int color(JsonObject o, String key, int def) {
        if (!o.has(key)) {
            return def;
        }
        String c = o.get(key).getAsString().trim();
        if (c.startsWith("#")) {
            c = c.substring(1);
        }
        try {
            long v = Long.parseLong(c, 16);
            return c.length() <= 6 ? (int) (0xFF000000L | v) : (int) v;
        } catch (NumberFormatException ex) {
            return def;
        }
    }
}
