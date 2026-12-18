package br.minerp.menus.client;

import br.minerp.menus.MinerpMenus;
import br.minerp.menus.OpenMenuPayload;
import br.minerp.menus.PartsPayload;
import br.minerp.menus.SkillHudPayload;
import br.minerp.menus.SkillKeyPayload;
import br.minerp.menus.ToastPayload;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import java.util.LinkedHashMap;
import java.util.Map;
import com.mojang.blaze3d.platform.InputConstants;
import br.minerp.menus.client.npc.NpcRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.packs.PackType;
import org.lwjgl.glfw.GLFW;

public class MinerpMenusClient implements ClientModInitializer {

    private static KeyMapping openProfileKey;
    private static KeyMapping wheelKey;
    private static final Map<String, KeyMapping> SKILL_KEYS = new LinkedHashMap<>();

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(MinerpMenus.NPC, NpcRenderer::new);

        // Menus definidos em assets/<namespace>/menus/*.json (vêm do resource pack do servidor).
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new MenuManager.Loader());

        // O servidor manda abrir um menu.
        ClientPlayNetworking.registerGlobalReceiver(OpenMenuPayload.TYPE, (payload, context) ->
                context.client().execute(() -> MenuManager.open(payload.menu(), payload.data())));

        // Peças ciborgue: o servidor informa e a skin do jogador é remendada (ver SkinPatcher).
        ClientPlayNetworking.registerGlobalReceiver(PartsPayload.TYPE, (payload, context) ->
                context.client().execute(() -> PartsState.set(payload.uuid(), payload.levels())));

        // Habilidades ativas: uma tecla por parte do corpo (Z X C V B N) + barra de recarga.
        String[] slots = {"head", "brain", "torso", "heart", "arms", "legs"};
        int[] keys = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_N};
        for (int i = 0; i < slots.length; i++) {
            KeyMapping km = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                    "key.minerpmenus." + slots[i], InputConstants.Type.KEYSYM, keys[i], "key.categories.minerpmenus"));
            SKILL_KEYS.put(slots[i], km);
            SkillHud.KEYS.put(slots[i], km);
        }
        ClientPlayNetworking.registerGlobalReceiver(SkillHudPayload.TYPE, (payload, context) ->
                context.client().execute(() -> SkillHud.set(payload.data())));
        MinerpParticle.register();
        ClientPlayNetworking.registerGlobalReceiver(br.minerp.menus.AnimPayload.TYPE, (payload, context) ->
                context.client().execute(() -> AnimState.start(payload.uuid(), payload.anim())));
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
            if (renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr) {
                helper.register(new CyborgLayer(pr));
            }
        });
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("minerpskin").executes(ctx -> {
                    boolean on = SkinOption.toggle();
                    ToastHud.show("gear", "Skin dos Cromos", on ? "Ligada" : "Desligada");
                    return 1;
                })));
        HudRenderCallback.EVENT.register((g, tracker) -> {
            SkillHud.draw(g);
            ToastHud.draw(g);
        });
        ClientPlayNetworking.registerGlobalReceiver(ToastPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ToastHud.show(payload.icon(), payload.title(), payload.text())));
        // Roda de habilidades: segure o botão do meio do mouse, arraste e solte.
        wheelKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.minerpmenus.roda", InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_MIDDLE, "key.categories.minerpmenus"));

        // Tecla para abrir o perfil (roda /me no servidor, que responde abrindo o menu).
        openProfileKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.minerpmenus.perfil", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, "key.categories.minerpmenus"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (Map.Entry<String, KeyMapping> en : SKILL_KEYS.entrySet()) {
                while (en.getValue().consumeClick()) {
                    if (client.player != null && client.screen == null && ClientPlayNetworking.canSend(SkillKeyPayload.TYPE)) {
                        ClientPlayNetworking.send(new SkillKeyPayload(en.getKey()));
                    }
                }
            }
            while (wheelKey.consumeClick()) {
                if (client.player != null && client.screen == null && SkillHud.any()) {
                    client.setScreen(new SkillWheelScreen());
                }
            }
            while (openProfileKey.consumeClick()) {
                if (client.player != null && client.screen == null) {
                    client.player.connection.sendCommand("me");
                }
            }
        });

        // Modo de teste (só com -Dminerp.debugmenu=<id>): abre o menu, tira um print e fecha o jogo.
        String debugMenu = System.getProperty("minerp.debugmenu");
        String debugCmd = System.getenv("MINERP_DEBUGCMD");
        if (debugMenu != null || debugCmd != null) {
            final int[] ticks = {0};
            ClientTickEvents.END_CLIENT_TICK.register(client -> {
                if (client.player == null || client.level == null) {
                    return;
                }
                ticks[0]++;
                if (ticks[0] == 5 && System.getProperty("minerp.debugparts") != null) {
                    PartsState.set(client.player.getUUID().toString(), System.getProperty("minerp.debugparts"));
                }
                if (ticks[0] == 40 && debugCmd != null && client.getSingleplayerServer() != null) {
                    var srv = client.getSingleplayerServer();
                    var sp = srv.getPlayerList().getPlayers().get(0);
                    for (String c : debugCmd.split(";;")) {
                        srv.getCommands().performPrefixedCommand(sp.createCommandSourceStack().withPermission(4), c.trim());
                    }
                }
                if (ticks[0] == 120 && debugMenu != null) {
                    MenuManager.open(debugMenu, MenuManager.parseData(System.getProperty("minerp.debugdata", "")));
                } else if (ticks[0] == 200) {
                    Screenshot.grab(client.gameDirectory, client.getMainRenderTarget(), c -> {
                    });
                } else if (ticks[0] == 260) {
                    client.stop();
                }
            });
        }

        MinerpMenus.LOGGER.info("Minerp Menus (cliente) pronto.");
    }
}
