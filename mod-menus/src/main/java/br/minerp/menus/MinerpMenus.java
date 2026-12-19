package br.minerp.menus;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import br.minerp.menus.npc.NpcEntity;
import com.mojang.authlib.properties.Property;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.phys.AABB;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.entity.player.Inventory;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class MinerpMenus implements ModInitializer {

    public static final String MOD_ID = "minerpmenus";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** Peças de cada jogador online (uuid -> "head=1,arms=2"). */
    private static final Map<UUID, String> PARTS = new ConcurrentHashMap<>();

    public static final EntityType<NpcEntity> NPC = Registry.register(BuiltInRegistries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "npc"),
            EntityType.Builder.of(NpcEntity::new, MobCategory.MISC).sized(0.6f, 1.8f).clientTrackingRange(10).build("npc"));

    public static final Item CROMO = Registry.register(BuiltInRegistries.ITEM,
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "cromo"),
            new CromoItem(new Item.Properties().stacksTo(64).rarity(Rarity.RARE)));

    public static final CreativeModeTab TAB = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "geral"),
            FabricItemGroup.builder().title(Component.translatable("itemGroup.minerpmenus"))
                    .icon(() -> new ItemStack(CROMO))
                    .displayItems((params, out) -> out.accept(CROMO)).build());

    /** Pop-up estilizado no canto da tela do jogador. */
    public static void toast(ServerPlayer p, String icon, String title, String text) {
        if (ServerPlayNetworking.canSend(p, ToastPayload.TYPE)) {
            ServerPlayNetworking.send(p, new ToastPayload(icon, title, text));
        } else {
            p.sendSystemMessage(Component.literal("§6" + title + " §7" + text));
        }
    }

    public static int countCromos(ServerPlayer p) {
        int n = 0;
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(CROMO)) {
                n += st.getCount();
            }
        }
        return n;
    }

    @Override
    public void onInitialize() {
        FabricDefaultAttributeRegistry.register(NPC, Mob.createMobAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED, 0.25));
        PayloadTypeRegistry.playS2C().register(PartsPayload.TYPE, PartsPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SkillHudPayload.TYPE, SkillHudPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ToastPayload.TYPE, ToastPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AnimPayload.TYPE, AnimPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SkillKeyPayload.TYPE, SkillKeyPayload.CODEC);
        FxParticles.init();
        SkillManager.init();
        ServerPlayNetworking.registerGlobalReceiver(SkillKeyPayload.TYPE, (payload, ctx) ->
                ctx.server().execute(() -> SkillManager.cast(ctx.player(), payload.slot())));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            SkillManager.resetFlight(handler.getPlayer());
            for (Map.Entry<UUID, String> e : PARTS.entrySet()) {
                sender.sendPacket(new PartsPayload(e.getKey().toString(), e.getValue()));
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.getPlayer().getUUID();
            PARTS.remove(id);
            SkillManager.forget(id);
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (ServerPlayNetworking.canSend(p, PartsPayload.TYPE)) {
                    ServerPlayNetworking.send(p, new PartsPayload(id.toString(), ""));
                }
            }
        });
        PayloadTypeRegistry.playS2C().register(OpenMenuPayload.TYPE, OpenMenuPayload.CODEC);
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            register(dispatcher);
            FuelTank.register(dispatcher);
        });
        LOGGER.info("Lost Foundry carregado. Use /minerpmenu open <jogador> <menu> [dados].");
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("minerpmenu")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("npc")
                        .then(Commands.literal("create")
                                .then(Commands.argument("acao", StringArgumentType.word())
                                        .then(Commands.argument("skin", StringArgumentType.word())
                                                .then(Commands.argument("nome", StringArgumentType.greedyString())
                                                        .executes(MinerpMenus::npcCreate)))))
                        .then(Commands.literal("remove").executes(MinerpMenus::npcRemove))
                        .then(Commands.literal("click")
                                .then(Commands.argument("jogador", StringArgumentType.word())
                                        .then(Commands.argument("acao", StringArgumentType.word())
                                                .executes(ctx -> {
                                                    var server = ctx.getSource().getServer();
                                                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                                                            "npcclick " + StringArgumentType.getString(ctx, "jogador") + " " + StringArgumentType.getString(ctx, "acao"));
                                                    return 1;
                                                })))))
                .then(Commands.literal("cromo")
                        .then(Commands.literal("give")
                                .then(Commands.argument("alvo", EntityArgument.player())
                                        .then(Commands.argument("qtd", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 2304))
                                                .executes(ctx -> {
                                                    ServerPlayer t = EntityArgument.getPlayer(ctx, "alvo");
                                                    int q = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "qtd");
                                                    ItemStack st = new ItemStack(CROMO, q);
                                                    if (!t.getInventory().add(st)) {
                                                        t.drop(st, false);
                                                    }
                                                    return q;
                                                }))))
                        .then(Commands.literal("take")
                                .then(Commands.argument("alvo", EntityArgument.player())
                                        .then(Commands.argument("qtd", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 2304))
                                                .then(Commands.argument("depois", StringArgumentType.greedyString())
                                                        .executes(MinerpMenus::cromoTake))))))
                .then(Commands.literal("toast")
                        .then(Commands.argument("alvo", EntityArgument.player())
                                .then(Commands.argument("icone", StringArgumentType.word())
                                        .then(Commands.argument("texto", StringArgumentType.greedyString())
                                                .executes(ctx -> {
                                                    String[] tt = StringArgumentType.getString(ctx, "texto").split("\\|", 2);
                                                    toast(EntityArgument.getPlayer(ctx, "alvo"), StringArgumentType.getString(ctx, "icone"), tt[0].trim(), tt.length > 1 ? tt[1].trim() : "");
                                                    return 1;
                                                })))))
                .then(Commands.literal("skills")
                        .then(Commands.argument("alvo", EntityArgument.player())
                                .then(Commands.argument("lista", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            SkillManager.setEquipped(EntityArgument.getPlayer(ctx, "alvo"), StringArgumentType.getString(ctx, "lista"));
                                            return 1;
                                        }))))
                .then(Commands.literal("parts")
                        .then(Commands.argument("alvo", EntityArgument.player())
                                .then(Commands.argument("niveis", StringArgumentType.greedyString())
                                        .executes(ctx -> parts(ctx)))))
                .then(Commands.literal("open")
                        .then(Commands.argument("alvos", EntityArgument.players())
                                .then(Commands.argument("menu", StringArgumentType.word())
                                        .executes(ctx -> open(ctx, ""))
                                        .then(Commands.argument("dados", StringArgumentType.greedyString())
                                                .executes(ctx -> open(ctx, StringArgumentType.getString(ctx, "dados"))))))));
    }

    /** minerpmenu npc create <acao> <skin> <Nome | Subtítulo>  (skin: "cirurgiao", "tex:ns:caminho", ou nome de um jogador). */
    private static int npcCreate(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        String action = StringArgumentType.getString(ctx, "acao");
        String skin = StringArgumentType.getString(ctx, "skin");
        String[] nm = StringArgumentType.getString(ctx, "nome").split("\\|", 2);
        NpcEntity npc = NPC.create(p.serverLevel());
        if (npc == null) {
            return 0;
        }
        npc.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot() + 180f, 0f);
        npc.setNpcName(nm[0].trim());
        npc.setSubtitle(nm.length > 1 ? nm[1].trim() : "");
        npc.setAction(action);
        if (skin.equals("cirurgiao")) {
            npc.setSkin("minerpmenus:textures/entity/npc/cirurgiao.png");
        } else if (skin.startsWith("tex:")) {
            npc.setSkin(skin.substring(4));
        } else {
            npc.setSkin("player:" + skin);
            SkullBlockEntity.fetchGameProfile(skin).thenAccept(opt -> ctx.getSource().getServer().execute(() ->
                    opt.ifPresent(profile -> profile.getProperties().get("textures").stream().findFirst().ifPresent((Property prop) -> {
                        String decoded = new String(java.util.Base64.getDecoder().decode(prop.value()), java.nio.charset.StandardCharsets.UTF_8);
                        npc.setSkinValue(prop.value(), decoded.contains("\"slim\""));
                    }))));
        }
        p.serverLevel().addFreshEntity(npc);
        ctx.getSource().sendSuccess(() -> Component.literal("NPC criado: " + npc.npcName()), false);
        return 1;
    }

    private static int npcRemove(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = ctx.getSource().getPlayerOrException();
        int n = 0;
        for (NpcEntity e : p.serverLevel().getEntitiesOfClass(NpcEntity.class, new AABB(p.blockPosition()).inflate(5))) {
            e.discard();
            n++;
        }
        final int removed = n;
        ctx.getSource().sendSuccess(() -> Component.literal("NPCs removidos: " + removed), false);
        return n;
    }

    /** Cobra Cromos do jogador; se tiver o bastante, roda o comando "depois" como console (ex.: uma confirmação do Skript). */
    private static int cromoTake(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer t = EntityArgument.getPlayer(ctx, "alvo");
        int q = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "qtd");
        String then = StringArgumentType.getString(ctx, "depois");
        if (countCromos(t) < q) {
            toast(t, "cromo", "Cromos insuficientes", "Você precisa de " + q + " (tem " + countCromos(t) + ")");
            return 0;
        }
        int left = q;
        Inventory inv = t.getInventory();
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(CROMO)) {
                int take = Math.min(left, st.getCount());
                st.shrink(take);
                left -= take;
            }
        }
        var server = ctx.getSource().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), then);
        return 1;
    }

    private static int parts(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "alvo");
        String levels = StringArgumentType.getString(ctx, "niveis");
        PARTS.put(target.getUUID(), levels);
        PartsPayload payload = new PartsPayload(target.getUUID().toString(), levels);
        for (ServerPlayer p : ctx.getSource().getServer().getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(p, PartsPayload.TYPE)) {
                ServerPlayNetworking.send(p, payload);
            }
        }
        return 1;
    }

    private static int open(CommandContext<CommandSourceStack> ctx, String data) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "alvos");
        String menu = StringArgumentType.getString(ctx, "menu");
        int sent = 0;
        for (ServerPlayer player : targets) {
            if (ServerPlayNetworking.canSend(player, OpenMenuPayload.TYPE)) {
                String d = (data.isEmpty() ? "" : data + "|") + "cromos=" + countCromos(player);
                if (menu.equals("perfil") && data.endsWith("|self=1")) d += "|secs=" + FuelTank.seconds(player);
                ServerPlayNetworking.send(player, new OpenMenuPayload(menu, d));
                sent++;
            } else {
                player.sendSystemMessage(Component.literal("§cVocê precisa do mod §eLost Foundry §cpara abrir esse menu."));
            }
        }
        return sent;
    }
}
