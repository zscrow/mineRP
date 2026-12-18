package br.minerp.menus.npc;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * NPC com aparência de jogador: skin própria (textura do resource pack ou skin de um jogador de verdade),
 * nome, subtítulo e uma ação (ex.: "cirurgiao") executada quando clicam nele.
 */
public class NpcEntity extends PathfinderMob {

    private static final EntityDataAccessor<String> NAME = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SUBTITLE = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SKIN = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SKIN_VALUE = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> SLIM = SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.BOOLEAN);

    private String action = "";
    private net.minecraft.core.BlockPos home;

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.FloatGoal(this));
        goalSelector.addGoal(1, new HomeStrollGoal(this));
    }

    /** Dá uma voltinha por perto do ponto de origem e volta para ele; para quando tem jogador chegando perto. */
    private static final class HomeStrollGoal extends net.minecraft.world.entity.ai.goal.Goal {
        private final NpcEntity npc;
        private int wait = 100;
        private int stage; // 0 parado, 1 indo, 2 esperando lá, 3 voltando
        private int timeout;

        HomeStrollGoal(NpcEntity npc) {
            this.npc = npc;
            setFlags(java.util.EnumSet.of(Flag.MOVE));
        }

        private boolean playerClose() {
            return npc.level().getNearestPlayer(npc, 3.5) != null;
        }

        @Override
        public boolean canUse() {
            if (npc.home == null) {
                npc.home = npc.blockPosition();
            }
            if (playerClose()) {
                return false;
            }
            long t = npc.level().getDayTime() % 24000L;
            if (t >= 5500 && t < 12500) { // do meio-dia até o anoitecer fica no posto
                if (stage != 3 && npc.blockPosition().distSqr(npc.home) > 2) {
                    stage = 3;
                    timeout = 400;
                    npc.getNavigation().moveTo(npc.home.getX() + 0.5, npc.home.getY(), npc.home.getZ() + 0.5, 0.55);
                }
                return stage == 3;
            }
            return stage != 0 || --wait <= 0;
        }

        @Override
        public boolean canContinueToUse() {
            return !playerClose() && stage != 0;
        }

        @Override
        public void start() {
            if (stage == 0) {
                net.minecraft.world.phys.Vec3 t = net.minecraft.world.entity.ai.util.LandRandomPos.getPosTowards(npc, 5, 3,
                        net.minecraft.world.phys.Vec3.atBottomCenterOf(npc.home));
                if (t == null || t.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(npc.home)) > 36) {
                    wait = 80;
                    return;
                }
                npc.getNavigation().moveTo(t.x, t.y, t.z, 0.55);
                stage = 1;
                timeout = 200;
            }
        }

        @Override
        public void stop() {
            npc.getNavigation().stop();
            if (stage != 0 && stage != 2) {
                stage = 3;
            }
        }

        @Override
        public void tick() {
            if (--timeout <= 0 || npc.getNavigation().isDone()) {
                if (stage == 1) {
                    stage = 2;
                    timeout = 60 + npc.random.nextInt(60);
                    npc.getNavigation().stop();
                } else if (stage == 2) {
                    stage = 3;
                    timeout = 240;
                    npc.getNavigation().moveTo(npc.home.getX() + 0.5, npc.home.getY(), npc.home.getZ() + 0.5, 0.55);
                } else if (stage == 3) {
                    stage = 0;
                    wait = 200 + npc.random.nextInt(300);
                }
            }
        }
    }

    public NpcEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setSilent(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(NAME, "NPC");
        builder.define(SUBTITLE, "");
        builder.define(SKIN, "");
        builder.define(SKIN_VALUE, "");
        builder.define(SLIM, false);
    }

    public String npcName() { return entityData.get(NAME); }
    public String subtitle() { return entityData.get(SUBTITLE); }
    public String skin() { return entityData.get(SKIN); }
    public String skinValue() { return entityData.get(SKIN_VALUE); }
    public boolean slim() { return entityData.get(SLIM); }
    public String action() { return action; }

    public void setNpcName(String v) {
        entityData.set(NAME, v);
        setCustomName(Component.literal(v));
        setCustomNameVisible(false);
    }
    public void setSubtitle(String v) { entityData.set(SUBTITLE, v); }
    public void setSkin(String v) { entityData.set(SKIN, v); }
    public void setSkinValue(String v, boolean slim) {
        entityData.set(SKIN_VALUE, v);
        entityData.set(SLIM, slim);
    }
    public void setAction(String v) { action = v; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("NpcName", npcName());
        tag.putString("NpcSubtitle", subtitle());
        tag.putString("NpcSkin", skin());
        tag.putString("NpcSkinValue", skinValue());
        tag.putBoolean("NpcSlim", slim());
        tag.putString("NpcAction", action);
        if (home != null) {
            tag.putInt("HomeX", home.getX());
            tag.putInt("HomeY", home.getY());
            tag.putInt("HomeZ", home.getZ());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setNpcName(tag.getString("NpcName"));
        setSubtitle(tag.getString("NpcSubtitle"));
        setSkin(tag.getString("NpcSkin"));
        setSkinValue(tag.getString("NpcSkinValue"), tag.getBoolean("NpcSlim"));
        action = tag.getString("NpcAction");
        setNoAi(false);
        if (tag.contains("HomeX")) {
            home = new net.minecraft.core.BlockPos(tag.getInt("HomeX"), tag.getInt("HomeY"), tag.getInt("HomeZ"));
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** O NPC nunca some sozinho (nem em dificuldade pacífica). */
    @Override
    public void checkDespawn() {
    }

    @Override
    public boolean shouldDespawnInPeaceful() {
        return false;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand == InteractionHand.MAIN_HAND && !level().isClientSide && player instanceof ServerPlayer sp && !action.isEmpty()) {
            var server = sp.getServer();
            if (server != null) {
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                        "npcclick " + sp.getGameProfile().getName() + " " + action);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel sl) {
            Player near = level().getNearestPlayer(this, 6.0);
            if (near != null && getNavigation().isDone()) {
                double dx = near.getX() - getX();
                double dz = near.getZ() - getZ();
                float yaw = (float) (Math.atan2(dz, dx) * 57.29578) - 90.0f;
                setYRot(yaw);
                yBodyRot = yaw;
                yHeadRot = yaw;
            }
            if (tickCount % 7 == 0) {
                sl.sendParticles(ParticleTypes.CLOUD, getX() + (random.nextDouble() - 0.5) * 0.6, getY() + 0.1,
                        getZ() + (random.nextDouble() - 0.5) * 0.6, 1, 0.05, 0.02, 0.05, 0.01);
            }
            if (tickCount % 25 == 0) {
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX() + (random.nextDouble() - 0.5), getY() + 1.0 + random.nextDouble(),
                        getZ() + (random.nextDouble() - 0.5), 2, 0.1, 0.1, 0.1, 0.02);
            }
            if (tickCount % 40 == 0) {
                sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 2.6, getZ(), 2, 0.15, 0.05, 0.15, 0.005);
            }
        }
    }
}
