package br.minerp.menus;

import br.minerp.menus.npc.NpcEntity;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Habilidades ativas das modificações corporais (lógica + efeitos especiais), barreiras, voo e segundo fôlego. */
public final class SkillManager {

    private record Def(String id, String slot, String name, int cd, String icon, boolean master) {
    }

    private record Task(int at, Runnable run) {
    }

    private static final class Shield {
        double hp;
        final double max;
        final int until;
        final boolean tesla;

        Shield(double hp, int until, boolean tesla) {
            this.hp = hp;
            this.max = hp;
            this.until = until;
            this.tesla = tesla;
        }
    }

    private static final Map<String, Def> DEFS = new HashMap<>();
    private static final Map<UUID, Map<String, String>> EQUIPPED = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<String, Integer>> COOLDOWN = new ConcurrentHashMap<>();
    private static final Map<UUID, Shield> SHIELDS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> FLIGHT = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> NOFALL = new ConcurrentHashMap<>();
    private static final List<Task> TASKS = new ArrayList<>();
    private static int now = 0;

    private static final net.minecraft.core.particles.ParticleOptions BRASS = FxParticles.EMBER;
    private static final net.minecraft.core.particles.ParticleOptions CYAN = FxParticles.VOLT;

    private SkillManager() {
    }

    // ------------------------------------------------------------------ inicialização

    public static void init() {
        try (var in = SkillManager.class.getResourceAsStream("/data/minerpmenus/skills.json")) {
            if (in != null) {
                JsonObject root = JsonParser.parseReader(new InputStreamReader(in)).getAsJsonObject();
                for (var e : root.entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    DEFS.put(e.getKey(), new Def(e.getKey(), o.get("slot").getAsString(), o.get("name").getAsString(),
                            o.get("cd").getAsInt(), o.get("icon").getAsString(), o.get("master").getAsBoolean()));
                }
            }
        } catch (Exception ex) {
            MinerpMenus.LOGGER.error("Falha ao ler skills.json", ex);
        }

        ServerTickEvents.END_SERVER_TICK.register(SkillManager::tick);
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> allowDamage(entity, source, amount));
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> allowDeath(entity, source));
    }

    public static void forget(UUID id) {
        EQUIPPED.remove(id);
        COOLDOWN.remove(id);
        SHIELDS.remove(id);
        FLIGHT.remove(id);
    }

    /** csv: "head=sonar,torso=barreira" ("-" = nada). */
    public static void setEquipped(ServerPlayer p, String csv) {
        Map<String, String> m = new HashMap<>();
        if (!csv.equals("-") && !csv.isEmpty()) {
            for (String part : csv.split(",")) {
                String[] kv = part.split("=");
                if (kv.length == 2 && DEFS.containsKey(kv[1])) {
                    m.put(kv[0], kv[1]);
                }
            }
        }
        EQUIPPED.put(p.getUUID(), m);
        sendHud(p);
    }

    public static void sendHud(ServerPlayer p) {
        if (!ServerPlayNetworking.canSend(p, SkillHudPayload.TYPE)) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        Map<String, String> eq = EQUIPPED.getOrDefault(p.getUUID(), Map.of());
        for (String slot : new String[]{"head", "brain", "torso", "heart", "arms", "legs"}) {
            String act = eq.get(slot);
            if (act == null) {
                continue;
            }
            Def d = DEFS.get(act);
            int rem = remaining(p.getUUID(), act);
            sb.append(slot).append(',').append(act).append(',').append(d.name()).append(',').append(d.icon()).append(',')
                    .append(d.cd() * 1000).append(',').append(rem * 50).append(';');
        }
        ServerPlayNetworking.send(p, new SkillHudPayload(sb.toString()));
    }

    private static int remaining(UUID id, String act) {
        Integer end = COOLDOWN.getOrDefault(id, Map.of()).get(act);
        return end == null ? 0 : Math.max(0, end - now);
    }

    // ------------------------------------------------------------------ tick

    private static void tick(MinecraftServer server) {
        now = server.getTickCount();
        Iterator<Task> it = TASKS.iterator();
        List<Runnable> due = new ArrayList<>();
        while (it.hasNext()) {
            Task t = it.next();
            if (t.at() <= now) {
                due.add(t.run());
                it.remove();
            }
        }
        for (Runnable r : due) {
            try {
                r.run();
            } catch (Exception ex) {
                MinerpMenus.LOGGER.warn("Erro em efeito de habilidade", ex);
            }
        }

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            UUID id = p.getUUID();
            Shield sh = SHIELDS.get(id);
            if (sh != null) {
                if (now >= sh.until || !p.isAlive()) {
                    SHIELDS.remove(id);
                    shieldBreak(p, false);
                } else if (now % 3 == 0) {
                    shieldAura(p, sh);
                }
            }
            Integer fe = FLIGHT.get(id);
            if (fe != null) {
                if (now >= fe || !p.isAlive()) {
                    endFlight(p);
                } else if (now % 20 == 0 && takeCoal(p) < 0) {
                    endFlight(p);
                } else {
                    if (!p.getAbilities().mayfly) {
                        p.getAbilities().mayfly = true;
                        p.onUpdateAbilities();
                    }
                    if (now % 2 == 0) {
                        flightSteam(p);
                    }
                    if (now % 20 == 0) {
                        int left = countCoal(p);
                        if (left <= 5) {
                            MinerpMenus.toast(p, "torso_9", "Propulsor", "Carvão restante: " + left);
                        }
                    }
                }
            }
        }
    }

    private static void later(int ticks, Runnable r) {
        TASKS.add(new Task(now + ticks, r));
    }

    // ------------------------------------------------------------------ dano / morte

    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (!(entity instanceof ServerPlayer p)) {
            return true;
        }
        UUID id = p.getUUID();
        if (source.is(DamageTypeTags.IS_FALL) && NOFALL.getOrDefault(id, 0) > now) {
            return false;
        }
        Shield sh = SHIELDS.get(id);
        if (sh != null && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && amount > 0) {
            sh.hp -= amount;
            ServerLevel l = p.serverLevel();
            Vec3 c = p.position().add(0, 1, 0);
            fx(l, sh.tesla ? FxParticles.VOLT : FxParticles.VOLT, c, 18, 0.5, 0.7, 0.5, 0.3);
            fx(l, sh.tesla ? CYAN : BRASS, c, 12, 0.5, 0.7, 0.5, 0.1);
            sound(l, c, SoundEvents.ANVIL_PLACE, 0.5f, 1.8f);
            sound(l, c, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.25f, 2.0f);
            if (sh.tesla && source.getEntity() instanceof LivingEntity atk && atk != p && !(atk instanceof NpcEntity)) {
                atk.hurt(l.damageSources().magic(), 4.0f);
                arc(l, c, atk.position().add(0, atk.getBbHeight() / 2, 0));
            }
            if (sh.hp <= 0) {
                SHIELDS.remove(id);
                shieldBreak(p, true);
            } else {
                MinerpMenus.toast(p, sh.tesla ? "torso_16" : "torso_4", "Barreira", (int) Math.ceil(sh.hp) + " / " + (int) sh.max);
            }
            return false;
        }
        return true;
    }

    private static boolean allowDeath(LivingEntity entity, DamageSource source) {
        if (entity instanceof ServerPlayer p && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            String act = EQUIPPED.getOrDefault(p.getUUID(), Map.of()).get("heart");
            if ("folego".equals(act) && remaining(p.getUUID(), "folego") == 0) {
                Def d = DEFS.get("folego");
                startCooldown(p, d);
                p.setHealth(p.getMaxHealth() * 0.6f);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1));
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
                p.invulnerableTime = 40;
                ServerLevel l = p.serverLevel();
                Vec3 c = p.position().add(0, 1, 0);
                fx(l, FxParticles.GEAR, c, 60, 0.5, 0.9, 0.5, 0.5);
                fx(l, FxParticles.STEAM, c, 30, 0.6, 0.2, 0.6, 0.15);
                fx(l, ParticleTypes.EXPLOSION, c, 3, 0.4, 0.4, 0.4, 0);
                sound(l, c, SoundEvents.TOTEM_USE, 1f, 0.9f);
                sound(l, c, SoundEvents.PISTON_EXTEND, 1f, 0.6f);
                MinerpMenus.toast(p, "heart_16", "Segundo Fôlego", "Seu coração mecânico reiniciou!");
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ lançamento

    public static void cast(ServerPlayer p, String slot) {
        if (!p.isAlive() || p.isSpectator()) {
            return;
        }
        String act = EQUIPPED.getOrDefault(p.getUUID(), Map.of()).get(slot);
        if (act == null) {
            MinerpMenus.toast(p, "gear", "Sem habilidade", "Nenhuma ativa equipada nessa parte.");
            return;
        }
        Def d = DEFS.get(act);
        if (act.equals("propulsor") && FLIGHT.containsKey(p.getUUID())) {
            endFlight(p); // a mesma tecla desliga o voo
            return;
        }
        int rem = remaining(p.getUUID(), act);
        if (rem > 0) {
            MinerpMenus.toast(p, d.icon(), d.name(), "Recarregando: " + (rem / 20 + 1) + "s");
            return;
        }
        if (act.equals("folego")) {
            MinerpMenus.toast(p, d.icon(), d.name(), "Ativa sozinho num golpe fatal.");
            return;
        }
        boolean ok = run(p, act);
        if (ok && !act.equals("propulsor")) {
            startCooldown(p, d);
        }
    }

    private static void startCooldown(ServerPlayer p, Def d) {
        COOLDOWN.computeIfAbsent(p.getUUID(), k -> new ConcurrentHashMap<>()).put(d.id(), now + d.cd() * 20);
        sendHud(p);
    }

    /** Pose de cada habilidade (tocada em todo mundo que está vendo o jogador). */
    private static String animFor(String act) {
        return switch (act) {
            case "jato", "lanca", "onda", "pulso", "tesla", "pistao", "arrancada", "locomotiva", "barreira", "propulsor",
                 "reanimar", "folego", "sonar", "visor", "olho", "foco", "conhecimento", "overclock" -> act;
            default -> null;
        };
    }

    private static void sendAnim(ServerPlayer p, String a) {
        AnimPayload payload = new AnimPayload(p.getUUID().toString(), a);
        if (ServerPlayNetworking.canSend(p, AnimPayload.TYPE)) {
            ServerPlayNetworking.send(p, payload);
        }
        for (ServerPlayer o : net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(p)) {
            if (ServerPlayNetworking.canSend(o, AnimPayload.TYPE)) {
                ServerPlayNetworking.send(o, payload);
            }
        }
    }

    private static void playAnim(ServerPlayer p, String act) {
        String a = animFor(act);
        if (a == null) {
            return;
        }
        AnimPayload payload = new AnimPayload(p.getUUID().toString(), a);
        if (ServerPlayNetworking.canSend(p, AnimPayload.TYPE)) {
            ServerPlayNetworking.send(p, payload);
        }
        for (ServerPlayer o : net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(p)) {
            if (ServerPlayNetworking.canSend(o, AnimPayload.TYPE)) {
                ServerPlayNetworking.send(o, payload);
            }
        }
    }

    private static boolean run(ServerPlayer p, String act) {
        playAnim(p, act);
        ServerLevel l = p.serverLevel();
        Vec3 pos = p.position();
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        switch (act) {
            case "jato" -> jato(p, l, eye, look);
            case "lanca" -> lanca(p, l, eye, look);
            case "onda" -> onda(p, l);
            case "pistao" -> {
                Vec3 dm = p.getDeltaMovement();
                p.setDeltaMovement(dm.x * 0.3, 1.05, dm.z * 0.3);
                p.hurtMarked = true;
                NOFALL.put(p.getUUID(), now + 160);
                fx(l, FxParticles.STEAM, pos, 30, 0.35, 0.05, 0.35, 0.12);
                fx(l, BRASS, pos.add(0, 0.1, 0), 14, 0.4, 0.05, 0.4, 0.2);
                fx(l, FxParticles.STEAM, pos, 10, 0.3, 0.05, 0.3, 0.15);
                sound(l, pos, SoundEvents.PISTON_EXTEND, 1f, 0.8f);
                sound(l, pos, SoundEvents.FIRECHARGE_USE, 0.6f, 1.6f);
                for (int i = 1; i <= 10; i++) {
                    later(i, () -> fx(l, FxParticles.STEAM, p.position(), 4, 0.15, 0.05, 0.15, 0.03));
                }
                later(6, () -> sound(l, p.position(), SoundEvents.PISTON_CONTRACT, 0.7f, 1.2f));
            }
            case "arrancada" -> {
                Vec3 dir = new Vec3(look.x, 0, look.z).normalize().scale(1.9);
                p.setDeltaMovement(dir.x, 0.25, dir.z);
                p.hurtMarked = true;
                NOFALL.put(p.getUUID(), now + 60);
                sound(l, pos, SoundEvents.FIRECHARGE_USE, 1f, 0.7f);
                sound(l, pos, SoundEvents.PISTON_EXTEND, 0.7f, 1.4f);
                for (int i = 0; i < 10; i++) {
                    later(i, () -> {
                        fx(l, FxParticles.STEAM, p.position().add(0, 0.2, 0), 5, 0.2, 0.1, 0.2, 0.02);
                        fx(l, FxParticles.SOOT, p.position().add(0, 0.3, 0), 3, 0.2, 0.1, 0.2, 0.02);
                        fx(l, FxParticles.VOLT, p.position().add(0, 0.1, 0), 3, 0.2, 0.05, 0.2, 0.2);
                    });
                }
            }
            case "locomotiva" -> {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 160, 3));
                NOFALL.put(p.getUUID(), now + 200);
                sound(l, pos, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.4f, 1.6f);
                for (int i = 0; i < 80; i++) {
                    final int k = i;
                    later(i * 2, () -> {
                        Vec3 pp = p.position();
                        fx(l, FxParticles.STEAM, pp.add(0, 0.15, 0), 4, 0.25, 0.05, 0.25, 0.04);
                        fx(l, FxParticles.SOOT, pp.add(0, 0.4, 0), 1, 0.2, 0.1, 0.2, 0.02);
                        fx(l, FxParticles.VOLT, pp.add(0, 0.1, 0), 2, 0.3, 0.05, 0.3, 0.2);
                        if (k % 4 == 0) {
                            sound(l, pp, SoundEvents.PISTON_EXTEND, 0.35f, 1.8f);
                        }
                    });
                }
            }
            case "barreira" -> shield(p, l, 12, 240, false);
            case "tesla" -> shield(p, l, 40, 400, true);
            case "propulsor" -> {
                if (takeCoal(p) < 0) {
                    MinerpMenus.toast(p, "torso_9", "Propulsor", "Precisa de carvão no inventário.");
                    return false;
                }
                FLIGHT.put(p.getUUID(), now + 24000);
                later(8, () -> {
                    if (FLIGHT.containsKey(p.getUUID())) {
                        sendAnim(p, "fly");
                    }
                });
                p.getAbilities().mayfly = true;
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                p.setDeltaMovement(p.getDeltaMovement().add(0, 0.6, 0));
                p.hurtMarked = true;
                fx(l, FxParticles.STEAM, pos, 40, 0.4, 0.1, 0.4, 0.2);
                fx(l, FxParticles.SOOT, pos, 10, 0.4, 0.1, 0.4, 0.1);
                sound(l, pos, SoundEvents.FIRECHARGE_USE, 1f, 0.6f);
                sound(l, pos, SoundEvents.PISTON_EXTEND, 1f, 0.5f);
            }
            case "reanimar" -> {
                p.heal(8f);
                Vec3 c = pos.add(0, 1, 0);
                fx(l, FxParticles.EMBER, c, 8, 0.4, 0.6, 0.4, 0.1);
                fx(l, FxParticles.GEAR, c, 20, 0.4, 0.8, 0.4, 0.3);
                fx(l, BRASS, c, 14, 0.5, 0.8, 0.5, 0.1);
                sound(l, c, SoundEvents.PISTON_EXTEND, 0.8f, 1.2f);
                sound(l, c, SoundEvents.PLAYER_LEVELUP, 0.8f, 1.4f);
            }
            case "pulso" -> {
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1));
                p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 1));
                spiral(l, p, FxParticles.GEAR, 24);
                sound(l, pos, SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.3f);
                sound(l, pos, SoundEvents.PISTON_CONTRACT, 0.8f, 0.8f);
            }
            case "sonar" -> sonar(p, l);
            case "visor" -> {
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0, false, false));
                for (LivingEntity e : near(p, 20)) {
                    if (e instanceof Monster) {
                        e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
                    }
                }
                fx(l, FxParticles.VOLT, eye, 40, 0.4, 0.3, 0.4, 0.5);
                fx(l, CYAN, eye.add(look.scale(0.6)), 10, 0.15, 0.1, 0.15, 0.05);
                sound(l, pos, SoundEvents.SPYGLASS_USE, 1f, 1.2f);
                sound(l, pos, SoundEvents.BEACON_ACTIVATE, 0.5f, 1.8f);
            }
            case "olho" -> {
                Vec3 c = eye.add(look.scale(1.2));
                fx(l, ParticleTypes.SONIC_BOOM, c, 1, 0, 0, 0, 0);
                for (int r = 1; r <= 10; r++) {
                    final int rr = r;
                    later(r, () -> ring(l, pos.add(0, 1, 0), rr, FxParticles.VOLT, 40));
                }
                for (LivingEntity e : near(p, 10)) {
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                }
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 400, 0, false, false));
                sound(l, pos, SoundEvents.WARDEN_SONIC_BOOM, 0.8f, 1.2f);
            }
            case "foco" -> {
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 1));
                p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 200, 1));
                spiral(l, p, FxParticles.VOLT, 24);
                sound(l, pos, SoundEvents.BEACON_ACTIVATE, 0.7f, 1.6f);
                sound(l, pos, SoundEvents.UI_BUTTON_CLICK.value(), 1f, 0.7f);
            }
            case "conhecimento" -> {
                p.giveExperiencePoints(40);
                spiral(l, p, FxParticles.VOLT, 20);
                fx(l, FxParticles.VOLT, pos.add(0, 1.8, 0), 30, 0.4, 0.2, 0.4, 0.6);
                sound(l, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, 1f, 1.2f);
                sound(l, pos, SoundEvents.PLAYER_LEVELUP, 0.6f, 1.6f);
            }
            case "overclock" -> {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 1));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 2));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 0));
                spiral(l, p, FxParticles.VOLT, 30);
                fx(l, ParticleTypes.FLASH, pos.add(0, 1, 0), 1, 0, 0, 0, 0);
                sound(l, pos, SoundEvents.TRIDENT_THUNDER.value(), 0.7f, 1.4f);
                sound(l, pos, SoundEvents.BEACON_POWER_SELECT, 1f, 0.7f);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ habilidades maiores

    private static void jato(ServerPlayer p, ServerLevel l, Vec3 eye, Vec3 look) {
        sound(l, eye, SoundEvents.BLAZE_SHOOT, 1f, 0.7f);
        sound(l, eye, SoundEvents.FIRECHARGE_USE, 1f, 0.6f);
        for (int t = 0; t < 12; t++) {
            final int tt = t;
            later(t, () -> {
                Vec3 e = p.getEyePosition();
                Vec3 lk = p.getLookAngle();
                for (int k = 0; k < 6; k++) {
                    double d = 1.0 + k * 1.15 + p.getRandom().nextDouble() * 0.5;
                    double s = d * 0.14;
                    Vec3 at = e.add(lk.scale(d)).add(0, -0.25, 0);
                    fx(l, FxParticles.EMBER, at, 2, s, s, s, 0.02);
                    if (k % 2 == 0) {
                        fx(l, FxParticles.STEAM, at, 1, s, s, s, 0.04);
                    }
                    if (k > 2) {
                        fx(l, FxParticles.SOOT, at, 1, s, s, s, 0.03);
                    }
                }
                if (tt % 3 == 2) {
                    sound(l, e, SoundEvents.FIRE_AMBIENT, 1f, 1.3f);
                    for (LivingEntity t2 : near(p, 8)) {
                        Vec3 to = t2.position().add(0, t2.getBbHeight() / 2, 0).subtract(e);
                        double dist = to.length();
                        if (dist < 7.5 && dist > 0.01 && to.normalize().dot(lk) > 0.82) {
                            t2.hurt(l.damageSources().playerAttack(p), 3.5f);
                            t2.igniteForSeconds(4);
                            t2.push(lk.x * 0.5, 0.12, lk.z * 0.5);
                            t2.hurtMarked = true;
                        }
                    }
                }
            });
        }
    }

    private static void lanca(ServerPlayer p, ServerLevel l, Vec3 eye, Vec3 look) {
        sound(l, eye, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1f, 0.7f);
        sound(l, eye, SoundEvents.PISTON_EXTEND, 0.7f, 1.5f);
        Vec3 start = eye.add(look.scale(0.8)).add(0, -0.2, 0);
        int steps = 44;
        LivingEntity hit = null;
        int endStep = steps;
        for (int i = 0; i < steps; i++) {
            Vec3 pt = start.add(look.scale(i * 0.5));
            BlockPos bp = BlockPos.containing(pt);
            if (!l.getBlockState(bp).getCollisionShape(l, bp).isEmpty()) {
                endStep = i;
                break;
            }
            for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(pt, pt).inflate(0.8))) {
                if (e != p && !(e instanceof NpcEntity)) {
                    hit = e;
                    break;
                }
            }
            if (hit != null) {
                endStep = i;
                break;
            }
        }
        final int end = endStep;
        final LivingEntity target = hit;
        for (int i = 0; i <= end; i++) {
            final int k = i;
            later(i / 3, () -> {
                Vec3 pt = start.add(look.scale(k * 0.5));
                fx(l, FxParticles.STEAM, pt, 2, 0.08, 0.08, 0.08, 0.01);
                fx(l, FxParticles.VOLT, pt, 2, 0.12, 0.12, 0.12, 0.05);
                fx(l, BRASS, pt, 1, 0.05, 0.05, 0.05, 0);
            });
        }
        later(end / 3 + 1, () -> {
            Vec3 pt = start.add(look.scale(end * 0.5));
            fx(l, ParticleTypes.EXPLOSION, pt, 1, 0, 0, 0, 0);
            fx(l, FxParticles.EMBER, pt, 18, 0.4, 0.4, 0.4, 0.1);
            fx(l, FxParticles.STEAM, pt, 14, 0.4, 0.4, 0.4, 0.1);
            sound(l, pt, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.6f);
            if (target != null && target.isAlive()) {
                target.hurt(l.damageSources().playerAttack(p), 9f);
                target.igniteForSeconds(3);
                target.push(look.x * 0.8, 0.25, look.z * 0.8);
                target.hurtMarked = true;
            }
        });
    }

    private static void onda(ServerPlayer p, ServerLevel l) {
        p.setDeltaMovement(0, 0.85, 0);
        p.hurtMarked = true;
        NOFALL.put(p.getUUID(), now + 200);
        sound(l, p.position(), SoundEvents.PISTON_EXTEND, 1f, 0.5f);
        fx(l, FxParticles.STEAM, p.position(), 20, 0.4, 0.1, 0.4, 0.1);
        later(9, () -> {
            p.setDeltaMovement(0, -1.6, 0);
            p.hurtMarked = true;
        });
        later(14, () -> {
            Vec3 c = p.position();
            BlockState under = l.getBlockState(BlockPos.containing(c.add(0, -0.5, 0)));
            fx(l, new BlockParticleOption(ParticleTypes.BLOCK, under), c, 60, 1.2, 0.2, 1.2, 0.3);
            fx(l, ParticleTypes.EXPLOSION, c, 4, 1.0, 0.1, 1.0, 0);
            sound(l, c, SoundEvents.GENERIC_EXPLODE.value(), 1f, 0.7f);
            sound(l, c, SoundEvents.ANVIL_LAND, 1f, 0.6f);
            sound(l, c, SoundEvents.PISTON_CONTRACT, 1f, 0.5f);
            for (int r = 1; r <= 7; r++) {
                final int rr = r;
                later(r, () -> {
                    ring(l, c.add(0, 0.2, 0), rr, FxParticles.STEAM, 8 + rr * 5);
                    ring(l, c.add(0, 0.1, 0), rr, FxParticles.STEAM, 6 + rr * 3);
                    ring(l, c.add(0, 0.3, 0), rr, BRASS, 6 + rr * 3);
                });
            }
            for (LivingEntity e : near(p, 7)) {
                Vec3 away = e.position().subtract(c);
                double d = Math.max(0.5, away.length());
                Vec3 dir = away.normalize();
                e.hurt(l.damageSources().playerAttack(p), (float) Math.max(5, 12 - d));
                e.push(dir.x * 1.5, 0.7, dir.z * 1.5);
                e.hurtMarked = true;
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            }
        });
    }

    private static void sonar(ServerPlayer p, ServerLevel l) {
        Vec3 c = p.position().add(0, 0.2, 0);
        sound(l, c, SoundEvents.BELL_BLOCK, 1f, 1.5f);
        sound(l, c, SoundEvents.SCULK_CLICKING, 1f, 1f);
        for (int r = 2; r <= 24; r += 2) {
            final int rr = r;
            later(r / 2, () -> {
                ring(l, c, rr, FxParticles.VOLT, 20 + rr * 3);
                ring(l, c.add(0, 0.5, 0), rr, FxParticles.VOLT, 12 + rr * 2);
            });
        }
        for (LivingEntity e : near(p, 24)) {
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0));
        }
    }

    private static void shield(ServerPlayer p, ServerLevel l, int hp, int ticks, boolean tesla) {
        SHIELDS.put(p.getUUID(), new Shield(hp, now + ticks, tesla));
        Vec3 c = p.position().add(0, 1, 0);
        sound(l, c, SoundEvents.BEACON_ACTIVATE, 1f, tesla ? 0.8f : 1.2f);
        sound(l, c, SoundEvents.PISTON_EXTEND, 0.8f, 1.2f);
        if (tesla) {
            sound(l, c, SoundEvents.TRIDENT_THUNDER.value(), 0.5f, 1.8f);
        }
        for (int i = 0; i < 6; i++) {
            final int k = i;
            later(i, () -> ring(l, p.position().add(0, 0.2 + k * 0.3, 0), 1.1, tesla ? FxParticles.VOLT : FxParticles.VOLT, 14));
        }
    }

    private static void shieldAura(ServerPlayer p, Shield sh) {
        ServerLevel l = p.serverLevel();
        Vec3 c = p.position().add(0, 1, 0);
        for (int i = 0; i < 6; i++) {
            double a = p.getRandom().nextDouble() * Math.PI * 2;
            double b = (p.getRandom().nextDouble() - 0.5) * Math.PI;
            Vec3 pt = c.add(Math.cos(a) * Math.cos(b) * 1.15, Math.sin(b) * 1.25, Math.sin(a) * Math.cos(b) * 1.15);
            fx(l, sh.tesla ? FxParticles.VOLT : (i % 2 == 0 ? BRASS : CYAN), pt, 1, 0, 0, 0, 0);
        }
    }

    private static void shieldBreak(ServerPlayer p, boolean broken) {
        ServerLevel l = p.serverLevel();
        Vec3 c = p.position().add(0, 1, 0);
        if (broken) {
            fx(l, ParticleTypes.EXPLOSION, c, 2, 0.4, 0.6, 0.4, 0);
            fx(l, FxParticles.VOLT, c, 40, 0.7, 0.9, 0.7, 0.5);
            fx(l, BRASS, c, 30, 0.7, 0.9, 0.7, 0.4);
            sound(l, c, SoundEvents.SHIELD_BREAK, 1f, 0.8f);
            sound(l, c, SoundEvents.GLASS_BREAK, 1f, 0.7f);
            MinerpMenus.toast(p, "gear", "Barreira", "Rompida!");
        } else {
            fx(l, FxParticles.STEAM, c, 20, 0.5, 0.8, 0.5, 0.05);
            sound(l, c, SoundEvents.BEACON_DEACTIVATE, 0.8f, 1.4f);
        }
    }

    private static boolean isCoal(net.minecraft.world.item.ItemStack st) {
        return st.is(net.minecraft.world.item.Items.COAL) || st.is(net.minecraft.world.item.Items.CHARCOAL);
    }

    private static int countCoal(ServerPlayer p) {
        int n = 0;
        for (net.minecraft.world.item.ItemStack st : p.getInventory().items) {
            if (isCoal(st)) {
                n += st.getCount();
            }
        }
        return n;
    }

    /** Gasta 1 carvão (ou carvão vegetal) do inventário; devolve quantos sobraram, ou -1 se não havia. */
    private static int takeCoal(ServerPlayer p) {
        for (net.minecraft.world.item.ItemStack st : p.getInventory().items) {
            if (isCoal(st)) {
                st.shrink(1);
                return countCoal(p);
            }
        }
        return -1;
    }

    private static void endFlight(ServerPlayer p) {
        FLIGHT.remove(p.getUUID());
        sendAnim(p, "fly_stop");
        Def fd = DEFS.get("propulsor");
        if (fd != null) {
            COOLDOWN.computeIfAbsent(p.getUUID(), k -> new ConcurrentHashMap<>()).put("propulsor", now + 60);
            sendHud(p);
        }
        GameType gm = p.gameMode.getGameModeForPlayer();
        if (gm != GameType.CREATIVE && gm != GameType.SPECTATOR) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }
        NOFALL.put(p.getUUID(), now + 120);
        ServerLevel l = p.serverLevel();
        fx(l, FxParticles.STEAM, p.position(), 20, 0.4, 0.3, 0.4, 0.05);
        sound(l, p.position(), SoundEvents.FIRE_EXTINGUISH, 1f, 0.8f);
        MinerpMenus.toast(p, "torso_9", "Propulsor", p.isAlive() ? "Propulsor desligado." : "Propulsor parou.");
    }

    public static void resetFlight(ServerPlayer p) {
        FLIGHT.remove(p.getUUID());
        GameType gm = p.gameMode.getGameModeForPlayer();
        if (gm != GameType.CREATIVE && gm != GameType.SPECTATOR && p.getAbilities().mayfly) {
            p.getAbilities().mayfly = false;
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        }
    }

    private static void flightSteam(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        Vec3 back = p.position().add(0, 0.9, 0).subtract(new Vec3(p.getLookAngle().x, 0, p.getLookAngle().z).normalize().scale(0.35));
        fx(l, FxParticles.STEAM, back, 3, 0.12, 0.1, 0.12, 0.03);
        fx(l, FxParticles.STEAM, p.position().add(0, 0.1, 0), 3, 0.2, 0.05, 0.2, 0.04);
        fx(l, FxParticles.SOOT, back, 2, 0.1, 0.1, 0.1, 0.02);
        fx(l, FxParticles.EMBER, p.position().add(0, 0.2, 0), 1, 0.15, 0.02, 0.15, 0.01);
        if (now % 10 == 0) {
            sound(l, p.position(), SoundEvents.FIRE_EXTINGUISH, 0.25f, 1.6f);
        }
    }

    // ------------------------------------------------------------------ utilidades

    private static List<LivingEntity> near(ServerPlayer p, double r) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r))) {
            if (e != p && !(e instanceof NpcEntity) && e.position().distanceTo(p.position()) <= r) {
                out.add(e);
            }
        }
        return out;
    }

    private static void fx(ServerLevel l, ParticleOptions o, Vec3 v, int n, double dx, double dy, double dz, double speed) {
        l.sendParticles(o, v.x, v.y, v.z, n, dx, dy, dz, speed);
    }

    private static void ring(ServerLevel l, Vec3 c, double r, ParticleOptions o, int points) {
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2 / points;
            l.sendParticles(o, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    private static void spiral(ServerLevel l, ServerPlayer p, ParticleOptions o, int ticks) {
        for (int t = 0; t < ticks; t++) {
            final int k = t;
            later(t, () -> {
                Vec3 c = p.position();
                for (int j = 0; j < 2; j++) {
                    double a = k * 0.55 + j * Math.PI;
                    fx(l, o, c.add(Math.cos(a) * 0.8, k * 0.09, Math.sin(a) * 0.8), 1, 0, 0, 0, 0);
                }
            });
        }
    }

    private static void arc(ServerLevel l, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a);
        int n = Math.max(2, (int) (d.length() * 3));
        for (int i = 0; i <= n; i++) {
            Vec3 pt = a.add(d.scale(i / (double) n)).add((Math.random() - 0.5) * 0.3, (Math.random() - 0.5) * 0.3, (Math.random() - 0.5) * 0.3);
            l.sendParticles(FxParticles.VOLT, pt.x, pt.y, pt.z, 1, 0, 0, 0, 0);
        }
    }

    private static void sound(ServerLevel l, Vec3 v, SoundEvent s, float vol, float pitch) {
        l.playSound(null, v.x, v.y, v.z, s, SoundSource.PLAYERS, vol, pitch);
    }
}
