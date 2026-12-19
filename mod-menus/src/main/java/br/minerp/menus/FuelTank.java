package br.minerp.menus;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Tanque de combustível compartilhado pelas próteses do jogador: carvão, balde de lava e bastão de blaze, guardados no mod. */
public final class FuelTank {

    public static final class Tank {
        public int charcoal, coal, lava, blaze, burn, pref;
    }

    private static final Path FILE = Path.of("config", "minerp-fuel.json");
    private static final Gson GSON = new Gson();
    private static Map<String, Tank> data;
    private static boolean unavailable;

    /** segundos de voo que cada unidade rende */
    private static final int[] SECONDS = {1, 120, 20};
    private static final int[] CAP = {512, 8, 64};
    private static final String[] NAMES = {"coal", "lava", "blaze"};

    private FuelTank() {
    }

    private static synchronized Tank of(UUID id) {
        if (data == null) {
            try {
                data = Files.exists(FILE) ? GSON.fromJson(Files.readString(FILE), new TypeToken<HashMap<String, Tank>>() {
                }.getType()) : new HashMap<>();
                if (data == null) throw new IllegalStateException("Arquivo de combustível vazio");
            } catch (Exception ex) {
                unavailable = true;
                MinerpMenus.LOGGER.error("Falha ao carregar a caldeira. Gravação bloqueada.", ex);
            }
            if (data == null) {
                data = new HashMap<>();
            }
        }
        return data.computeIfAbsent(id.toString(), k -> new Tank());
    }

    // Só altera o inventário após gravar. Uma falha restaura o saldo anterior.
    private static boolean save(ServerPlayer player, Tank before) {
        try {
            if (unavailable) throw new IllegalStateException("Arquivo indisponível");
            Path tmp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
            Files.createDirectories(FILE.getParent());
            Files.writeString(tmp, GSON.toJson(data));
            // Um leitor de arquivos no Windows pode bloquear a troca por alguns milissegundos.
            for (int retry = 0; ; retry++) {
                try {
                    Files.move(tmp, FILE, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    break;
                } catch (java.nio.file.AccessDeniedException locked) {
                    if (retry == 3) throw locked;
                    java.util.concurrent.locks.LockSupport.parkNanos(2_000_000L << retry);
                }
            }
            return true;
        } catch (Exception ex) {
            data.put(player.getUUID().toString(), before);
            MinerpMenus.LOGGER.error("Não foi possível salvar a caldeira", ex);
            MinerpMenus.toast(player, "gear", "Caldeira indisponível", "Avise a administração.");
            return false;
        }
    }

    private static Tank snapshot(Tank t) {
        Tank copy = new Tank();
        copy.coal = t.coal;
        copy.charcoal = t.charcoal;
        copy.lava = t.lava;
        copy.blaze = t.blaze;
        copy.pref = t.pref;
        copy.burn = t.burn;
        return copy;
    }

    private static int get(Tank t, int i) {
        return i == 0 ? t.coal : i == 1 ? t.lava : t.blaze;
    }

    private static void add(Tank t, int i, int n) {
        switch (i) {
            case 0 -> t.coal += n;
            case 1 -> t.lava += n;
            default -> t.blaze += n;
        }
    }

    /** Segundos de voo que ainda há no tanque. */
    public static int seconds(ServerPlayer p) {
        Tank t = of(p.getUUID());
        return t.burn + t.coal * SECONDS[0] + t.lava * SECONDS[1] + t.blaze * SECONDS[2];
    }

    static String status(ServerPlayer p) {
        Tank t = of(p.getUUID());
        return "fuel," + seconds(p) + "," + t.coal + "," + t.lava + "," + t.blaze;
    }

    /** Uma carga por segundo de voo ou por disparo. */
    public static boolean burn(ServerPlayer p) {
        Tank t = of(p.getUUID());
        Tank before = snapshot(t);
        if (t.burn > 0) {
            t.burn--;
            return save(p, before);
        }
        for (int k = 0; k < 3; k++) {
            int i = (t.pref + k) % 3;
            if (get(t, i) > 0) {
                if (i == 0 && t.charcoal > 0) t.charcoal--;
                add(t, i, -1);
                t.burn = SECONDS[i] - 1;
                return save(p, before);
            }
        }
        return false;
    }

    private static boolean isCoal(ItemStack st) {
        return st.is(Items.COAL) || st.is(Items.CHARCOAL);
    }

    private static boolean matches(ItemStack st, int i) {
        return i == 0 ? isCoal(st) : i == 1 ? st.is(Items.LAVA_BUCKET) : st.is(Items.BLAZE_ROD);
    }

    private static int typeOf(String s) {
        for (int i = 0; i < 3; i++) {
            if (NAMES[i].equals(s)) {
                return i;
            }
        }
        return -1;
    }

    public static int fuelType(ItemStack st) {
        if (st.isEmpty() || !st.getComponentsPatch().isEmpty()) return -1;
        for (int i = 0; i < NAMES.length; i++) if (matches(st, i)) return i;
        return -1;
    }

    private static void deposit(ServerPlayer p, int i, int qtd, int slot) {
        Tank t = of(p.getUUID());
        Tank before = snapshot(t);
        int room = CAP[i] - get(t, i);
        int want = Math.min(qtd, room);
        var items = p.getInventory().items;
        int[] moves = new int[items.size()];
        int done = 0;
        for (int k = 0; k < items.size() && done < want; k++) {
            if (slot >= 0 && slot != k) continue;
            ItemStack st = items.get(k);
            if (fuelType(st) != i) continue;
            int n = Math.min(want - done, st.getCount());
            if (i == 1 && st.getCount() != 1) continue;
            moves[k] = n;
            done += n;
            if (st.is(Items.CHARCOAL)) t.charcoal += n;
        }
        if (done == 0) {
            MinerpMenus.toast(p, "torso_9", "Caldeira", room <= 0 ? "Compartimento cheio." : "Nenhum combustível compatível.");
            return;
        }
        add(t, i, done);
        if (!save(p, before)) return;
        for (int k = 0; k < moves.length; k++) {
            if (moves[k] == 0) continue;
            if (i == 1) items.set(k, new ItemStack(Items.BUCKET));
            else items.get(k).shrink(moves[k]);
        }
    }

    private static void withdraw(ServerPlayer p, int i, int qtd) {
        Tank t = of(p.getUUID());
        Tank before = snapshot(t);
        int n = Math.min(qtd, get(t, i));
        if (n <= 0) {
            MinerpMenus.toast(p, "gear", "Caldeira", "Compartimento vazio.");
            return;
        }
        var inv = p.getInventory();
        int bucket = -1;
        boolean vegetal = i == 0 && t.charcoal > 0;
        ItemStack result = new ItemStack(i == 1 ? Items.LAVA_BUCKET : i == 2 ? Items.BLAZE_ROD
                : vegetal ? Items.CHARCOAL : Items.COAL);
        if (i == 1) {
            for (int k = 0; k < inv.items.size(); k++) {
                ItemStack st = inv.items.get(k);
                if (st.is(Items.BUCKET) && st.getComponentsPatch().isEmpty()) {
                    bucket = k;
                    if (st.getCount() == 1) break;
                }
            }
            if (bucket < 0) {
                MinerpMenus.toast(p, "gear", "Caldeira", "Leve um balde vazio para retirar lava.");
                return;
            }
        }
        int space = 0;
        for (ItemStack st : inv.items) {
            if (st.isEmpty()) space += result.getMaxStackSize();
            else if (ItemStack.isSameItemSameComponents(st, result)) space += st.getMaxStackSize() - st.getCount();
        }
        if (bucket >= 0 && inv.items.get(bucket).getCount() == 1) space++;
        n = Math.min(n, Math.min(space, result.getMaxStackSize()));
        if (vegetal) n = Math.min(n, t.charcoal);
        if (n <= 0) {
            MinerpMenus.toast(p, "gear", "Caldeira", "Libere espaço no inventário.");
            return;
        }
        if (vegetal) t.charcoal -= n;
        add(t, i, -n);
        if (!save(p, before)) return;
        if (bucket >= 0) inv.items.get(bucket).shrink(1);
        result.setCount(n);
        if (!inv.add(result) && !result.isEmpty()) p.drop(result, false);
    }

    public static void openMenu(ServerPlayer p) {
        if (!ServerPlayNetworking.canSend(p, OpenMenuPayload.TYPE)) {
            return;
        }
        Tank t = of(p.getUUID());
        String d = "coal=" + t.coal + "|lava=" + t.lava + "|blaze=" + t.blaze + "|pref=" + t.pref
                + "|burn=" + t.burn + "|secs=" + seconds(p) + "|mins=" + (seconds(p) / 60) + "|cap_coal=" + CAP[0] + "|cap_lava=" + CAP[1] + "|cap_blaze=" + CAP[2];
        p.getInventory().setChanged();
        p.inventoryMenu.broadcastChanges();
        SkillManager.sendHud(p);
        ServerPlayNetworking.send(p, new OpenMenuPayload("tanque", d + SkillManager.backpack(p)));
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("mochila").executes(c -> {
            openMenu(c.getSource().getPlayerOrException());
            return 1;
        }));
        d.register(Commands.literal("minerpfuel")
                .requires(source -> source.getEntity() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator())
                .then(Commands.literal("slot").then(Commands.argument("index", IntegerArgumentType.integer(0, 35))
                        .then(Commands.argument("qtd", IntegerArgumentType.integer(1, 64)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            int k = IntegerArgumentType.getInteger(c, "index");
                            int i = fuelType(p.getInventory().items.get(k));
                            if (i >= 0) deposit(p, i, IntegerArgumentType.getInteger(c, "qtd"), k);
                            openMenu(p);
                            return 1;
                        }))))
                .then(Commands.literal("menu").executes(c -> {
                    openMenu(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("dep").then(Commands.argument("tipo", StringArgumentType.word())
                        .then(Commands.argument("qtd", IntegerArgumentType.integer(1, 4096)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            int i = typeOf(StringArgumentType.getString(c, "tipo"));
                            if (i >= 0) {
                                deposit(p, i, IntegerArgumentType.getInteger(c, "qtd"), -1);
                            }
                            openMenu(p);
                            return 1;
                        }))))
                .then(Commands.literal("ret").then(Commands.argument("tipo", StringArgumentType.word())
                        .then(Commands.argument("qtd", IntegerArgumentType.integer(1, 4096)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            int i = typeOf(StringArgumentType.getString(c, "tipo"));
                            if (i >= 0) {
                                withdraw(p, i, IntegerArgumentType.getInteger(c, "qtd"));
                            }
                            openMenu(p);
                            return 1;
                        }))))
                .then(Commands.literal("pref").then(Commands.argument("tipo", StringArgumentType.word()).executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    int i = typeOf(StringArgumentType.getString(c, "tipo"));
                    if (i >= 0) {
                        Tank t = of(p.getUUID());
                        Tank before = snapshot(t);
                        t.pref = i;
                        save(p, before);
                    }
                    openMenu(p);
                    return 1;
                }))));
    }
}
