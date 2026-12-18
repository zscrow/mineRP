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

    public NpcEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setNoAi(true);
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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setNpcName(tag.getString("NpcName"));
        setSubtitle(tag.getString("NpcSubtitle"));
        setSkin(tag.getString("NpcSkin"));
        setSkinValue(tag.getString("NpcSkinValue"), tag.getBoolean("NpcSlim"));
        action = tag.getString("NpcAction");
        setNoAi(true);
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
            if (near != null) {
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
