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
    private static boolean middleDown;
    private static boolean PAL = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("playeranimator");
    private static final Map<String, KeyMapping> SKILL_KEYS = new LinkedHashMap<>();

    private static void refreshSkinData() {
        if (MenuManager.lastData != null) {
            for (String k : PartsState.KEYS) {
                MenuManager.lastData.put("skin_" + k, SkinOption.enabled(k) ? "1" : "0");
            }
        }
    }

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
        if (PAL) {
            try {
                PalAnim.init();
            } catch (Throwable t) {
                PAL = false;
            }
        }
        String dbgAnim = System.getProperty("minerp.debuganim");
        if (dbgAnim != null) {
            final int shotAt = Integer.getInteger("minerp.debugshot", 10);
            final int[] tk = {0};
            ClientTickEvents.END_CLIENT_TICK.register(c -> {
                if (c.player == null) {
                    return;
                }
                tk[0]++;
                if (tk[0] == 60) {
                    c.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                }
                if (tk[0] == 100) {
                    boolean ok = PAL && PalAnim.play(c.player.getUUID(), dbgAnim);
                    br.minerp.menus.MinerpMenus.LOGGER.info("debuganim {} -> {}", dbgAnim, ok);
                }
                if (tk[0] == 100 + shotAt) {
                    Screenshot.grab(c.gameDirectory, c.getMainRenderTarget(), x -> {
                    });
                }
                if (tk[0] == 140) {
                    c.stop();
                }
            });
        }

        ClientPlayNetworking.registerGlobalReceiver(br.minerp.menus.AnimPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    boolean ok = false;
                    if (payload.anim().equals("fly_stop")) {
                        if (PAL) {
                            try {
                                PalAnim.stop(java.util.UUID.fromString(payload.uuid()));
                            } catch (Throwable ignored) {
                            }
                        }
                        return;
                    }
                    if (PAL) {
                        try {
                            ok = PalAnim.play(java.util.UUID.fromString(payload.uuid()), payload.anim());
                        } catch (Throwable ignored) {
                        }
                    }
                    if (!ok) {
                        AnimState.start(payload.uuid(), payload.anim());
                    }
                }));
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("minerpskin")
                        .executes(ctx -> {
                            boolean on = SkinOption.toggleAll();
                            ToastHud.show("gear", "Skin de cromo", on ? "Todas as partes ligadas" : "Todas as partes desligadas");
                            refreshSkinData();
                            return 1;
                        })
                        .then(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument("parte", com.mojang.brigadier.arguments.StringArgumentType.word())
                                .executes(ctx -> {
                                    String slot = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "parte");
                                    if (java.util.Arrays.asList(PartsState.KEYS).contains(slot)) {
                                        boolean on = SkinOption.toggle(slot);
                                        ToastHud.show("gear", "Skin de cromo", (on ? "Ligada: " : "Desligada: ") + slot);
                                        refreshSkinData();
                                    }
                                    return 1;
                                }))));
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) ->
                net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((sc, g, mx, my, dt) -> ToastHud.draw(g)));
        HudRenderCallback.EVENT.register((g, tracker) -> {
            SkillHud.draw(g);
            if (Minecraft.getInstance().screen == null) {
                ToastHud.draw(g);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(ToastPayload.TYPE, (payload, context) ->
                context.client().execute(() -> ToastHud.show(payload.icon(), payload.title(), payload.text())));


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
            // Roda de habilidades: botão do meio (scroll) apertado. Lido direto do mouse porque o "pegar bloco" já usa essa tecla.
            boolean mid = org.lwjgl.glfw.GLFW.glfwGetMouseButton(client.getWindow().getWindow(), org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_MIDDLE) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
            if (mid && !middleDown && client.player != null && client.screen == null) {
                if (SkillHud.any()) {
                    client.setScreen(new SkillWheelScreen());
                } else {
                    ToastHud.show("gear", "Roda de habilidades", "Equipe uma habilidade ativa no Equipamento.");
                }
            }
            middleDown = mid;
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
                } else if (ticks[0] == Integer.getInteger("minerp.debugstop", 260)) {
                    client.stop();
                }
            });
        }

        MinerpMenus.LOGGER.info("Minerp Menus (cliente) pronto.");
    }
}
