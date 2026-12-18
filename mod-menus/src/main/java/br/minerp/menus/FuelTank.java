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

/** Tanque de combustível do jogador (propulsor): carvão, balde de lava e bastão de blaze, guardados no mod. */
public final class FuelTank {

    public static final class Tank {
        public int coal, lava, blaze, burn, pref;
    }

    private static final Path FILE = Path.of("config", "minerp-fuel.json");
    private static final Gson GSON = new Gson();
    private static Map<String, Tank> data;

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
            } catch (Exception ex) {
                data = new HashMap<>();
            }
            if (data == null) {
                data = new HashMap<>();
            }
        }
        return data.computeIfAbsent(id.toString(), k -> new Tank());
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(data));
        } catch (Exception ignored) {
        }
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

    /** Gasta 1 segundo de combustível. false = tanque vazio. */
    public static boolean burn(ServerPlayer p) {
        Tank t = of(p.getUUID());
        if (t.burn > 0) {
            t.burn--;
            return true;
        }
        for (int k = 0; k < 3; k++) {
            int i = (t.pref + k) % 3;
            if (get(t, i) > 0) {
                add(t, i, -1);
                t.burn = SECONDS[i] - 1;
                save();
                return true;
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

    private static void give(ServerPlayer p, ItemStack st) {
        if (!p.getInventory().add(st)) {
            p.drop(st, false);
        }
    }

    private static void deposit(ServerPlayer p, int i, int qtd) {
        Tank t = of(p.getUUID());
        int room = CAP[i] - get(t, i);
        int want = Math.min(qtd, room);
        int done = 0;
        for (ItemStack st : p.getInventory().items) {
            if (done >= want) {
                break;
            }
            if (matches(st, i) && !st.isEmpty()) {
                int take = i == 1 ? 1 : Math.min(st.getCount(), want - done);
                st.shrink(take);
                if (i == 1) {
                    give(p, new ItemStack(Items.BUCKET));
                }
                done += take;
            }
        }
        add(t, i, done);
        save();
        if (done == 0) {
            MinerpMenus.toast(p, "torso_9", "Tanque", room <= 0 ? "Esse compartimento está cheio." : "Você não tem esse combustível no inventário.");
        }
    }

    private static void withdraw(ServerPlayer p, int i, int qtd) {
        Tank t = of(p.getUUID());
        int n = Math.min(qtd, get(t, i));
        if (n <= 0) {
            return;
        }
        if (i == 1) {
            n = 1;
            boolean ok = false;
            for (ItemStack st : p.getInventory().items) {
                if (st.is(Items.BUCKET)) {
                    st.shrink(1);
                    ok = true;
                    break;
                }
            }
            if (!ok) {
                MinerpMenus.toast(p, "torso_9", "Tanque", "Precisa de um balde vazio para tirar a lava.");
                return;
            }
            give(p, new ItemStack(Items.LAVA_BUCKET));
        } else {
            var item = i == 0 ? Items.COAL : Items.BLAZE_ROD;
            int left = n;
            while (left > 0) {
                int s = Math.min(left, 64);
                give(p, new ItemStack(item, s));
                left -= s;
            }
        }
        add(t, i, -n);
        save();
    }

    public static void openMenu(ServerPlayer p) {
        if (!ServerPlayNetworking.canSend(p, OpenMenuPayload.TYPE)) {
            return;
        }
        Tank t = of(p.getUUID());
        String d = "coal=" + t.coal + "|lava=" + t.lava + "|blaze=" + t.blaze + "|pref=" + t.pref
                + "|burn=" + t.burn + "|secs=" + seconds(p) + "|mins=" + (seconds(p) / 60) + "|cap_coal=" + CAP[0] + "|cap_lava=" + CAP[1] + "|cap_blaze=" + CAP[2];
        ServerPlayNetworking.send(p, new OpenMenuPayload("tanque", d));
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("minerpfuel")
                .then(Commands.literal("menu").executes(c -> {
                    openMenu(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("dep").then(Commands.argument("tipo", StringArgumentType.word())
                        .then(Commands.argument("qtd", IntegerArgumentType.integer(1, 4096)).executes(c -> {
                            ServerPlayer p = c.getSource().getPlayerOrException();
                            int i = typeOf(StringArgumentType.getString(c, "tipo"));
                            if (i >= 0) {
                                deposit(p, i, IntegerArgumentType.getInteger(c, "qtd"));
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
                        of(p.getUUID()).pref = i;
                        save();
                    }
                    openMenu(p);
                    return 1;
                }))));
    }
}
