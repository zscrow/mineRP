package br.minerp.menus.client;

import br.minerp.menus.MinerpMenus;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;

/** Guarda as definições de menu carregadas dos resource packs e abre as telas. */
public final class MenuManager {

    private static final Map<String, JsonObject> MENUS = new HashMap<>();

    private MenuManager() {
    }

    public static boolean has(String id) {
        return MENUS.containsKey(id);
    }

    /** Abre o menu {@code id}. {@code data} vem no formato "chave=valor|chave=valor". */
    public static void open(String id, String data) {
        open(id, parseData(data));
    }

    public static void open(String id, Map<String, String> data) {
        Minecraft mc = Minecraft.getInstance();
        SkillHud.KEYS.forEach((slot, key) -> {
            data.put("key_" + slot, key.getTranslatedKeyMessage().getString());
            data.put("short_" + slot, SkillHud.shortKey(key));
        });
        if (id.equals("tanque")) {
            if (mc.screen instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen) data.put("inventory", "1");
            if (mc.screen instanceof JsonMenuScreen cur && cur.menuId().equals("tanque")) {
                data.put("inventory", "1".equals(cur.value("inventory")) ? "1" : "0");
            }
        }
        if (id.equals("tanque") && mc.screen instanceof JsonMenuScreen cur) {
            data.put("clinic", cur.menuId().equals("equipamento") || (cur.menuId().equals("tanque")
                    && "1".equals(cur.value("clinic"))) ? "1" : "0");
        }
        if (mc.screen instanceof JsonMenuScreen cur && cur.menuId().equals(id)) {
            String sel = cur.selection();
            if (sel != null) {
                data.putIfAbsent("sel", sel);
            }
            JsonMenuScreen.skipAnim = true;
        }
        JsonObject def = MENUS.get(id);
        if (def == null) {
            if (mc.player != null) {
                mc.player.sendSystemMessage(Component.literal("§c[Menus] Menu não encontrado: " + id));
            }
            return;
        }
        mc.setScreen(new JsonMenuScreen(id, def, data));
    }

    public static Map<String, String> parseData(String data) {
        Map<String, String> map = new HashMap<>();
        if (data == null || data.isBlank()) {
            return map;
        }
        for (String part : data.split("\\|")) {
            int eq = part.indexOf('=');
            if (eq > 0) {
                map.put(part.substring(0, eq).trim(), part.substring(eq + 1).trim());
            }
        }
        return map;
    }

    /** Recarrega os menus sempre que os resource packs recarregam (F3+T ou troca de pack). */
    public static class Loader implements SimpleSynchronousResourceReloadListener {

        @Override
        public ResourceLocation getFabricId() {
            return ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, "menus");
        }

        @Override
        public void onResourceManagerReload(ResourceManager manager) {
            MENUS.clear();
            SkinPatcher.clear();
            SkinPatches.clearCache();
            Map<ResourceLocation, Resource> found =
                    manager.listResources("menus", id -> id.getPath().endsWith(".json"));
            for (Map.Entry<ResourceLocation, Resource> entry : found.entrySet()) {
                String path = entry.getKey().getPath();
                String name = path.substring(path.lastIndexOf('/') + 1, path.length() - ".json".length());
                try (Reader reader = entry.getValue().openAsReader()) {
                    JsonElement parsed = JsonParser.parseReader(reader);
                    if (parsed.isJsonObject()) {
                        MENUS.put(name, parsed.getAsJsonObject());
                    }
                } catch (Exception e) {
                    MinerpMenus.LOGGER.error("Erro ao ler o menu {}: {}", entry.getKey(), e.toString());
                }
            }
            MinerpMenus.LOGGER.info("Menus carregados: {}", MENUS.keySet());
        }
    }
}
