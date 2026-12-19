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

    public NpcEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setSilent(true);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.FloatGoal(this));
        goalSelector.addGoal(1, new HomeStrollGoal(this));
    }

    /**
     * Rotina do NPC: sai andando para lugares aleatórios ao redor do posto (até ~16 blocos, 1 a 3 paradas), volta ao posto e espera.
     * Do meio-dia ao anoitecer fica no posto. Para de andar quando um jogador chega bem perto.
     */
    private static final class HomeStrollGoal extends net.minecraft.world.entity.ai.goal.Goal {
        private static final int IDLE = 0, WALK = 1, PAUSE = 2, RETURN = 3;
        private final NpcEntity npc;
        private int state = IDLE;
        private int timer = 60;
        private int legs;
        private int sinceMove;

        HomeStrollGoal(NpcEntity npc) {
            this.npc = npc;
            setFlags(java.util.EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return true;
        }

        private boolean stayTime() {
            long t = npc.level().getDayTime() % 24000L;
            return t >= 5500 && t < 12500;
        }

        private net.minecraft.world.phys.Vec3 homeVec() {
            return net.minecraft.world.phys.Vec3.atBottomCenterOf(npc.home);
        }

        private boolean goTo(double x, double y, double z) {
            sinceMove = 0;
            return npc.getNavigation().moveTo(x, y, z, 0.4);
        }

        /** Escolhe um ponto de chão livre (4 a 14 blocos do NPC, no máximo 18 do posto) com caminho de verdade até ele. */
        private net.minecraft.world.phys.Vec3 pickSpot() {
            net.minecraft.world.level.Level lv = npc.level();
            double ang = npc.random.nextDouble() * Math.PI * 2;
            double dist = 4 + npc.random.nextDouble() * 10;
            int x = net.minecraft.util.Mth.floor(npc.getX() + Math.cos(ang) * dist);
            int z = net.minecraft.util.Mth.floor(npc.getZ() + Math.sin(ang) * dist);
            int y0 = npc.blockPosition().getY();
            for (int dy = 4; dy >= -6; dy--) {
                net.minecraft.core.BlockPos p = new net.minecraft.core.BlockPos(x, y0 + dy, z);
                if (lv.getBlockState(p.below()).isSolid() && lv.getBlockState(p).getCollisionShape(lv, p).isEmpty()
                        && lv.getBlockState(p.above()).getCollisionShape(lv, p.above()).isEmpty() && lv.getFluidState(p).isEmpty()) {
                    net.minecraft.world.phys.Vec3 t = net.minecraft.world.phys.Vec3.atBottomCenterOf(p);
                    if (t.distanceToSqr(homeVec()) > 18 * 18) {
                        return null;
                    }
                    net.minecraft.world.level.pathfinder.Path path = npc.getNavigation().createPath(p, 0);
                    return path != null && path.canReach() ? t : null;
                }
            }
            return null;
        }

        private void goHome() {
            net.minecraft.world.phys.Vec3 h = homeVec();
            if (goTo(h.x, h.y, h.z)) {
                state = RETURN;
                timer = 900;
            } else {
                state = IDLE;
                timer = 100;
            }
        }

        @Override
        public void tick() {
            if (npc.home == null) {
                npc.home = npc.blockPosition();
            }
            if (npc.level().getNearestPlayer(npc, 2.5) != null) {
                npc.getNavigation().stop(); // não foge de quem quer falar com ele
                return;
            }
            sinceMove++;
            boolean stay = stayTime();
            switch (state) {
                case IDLE -> {
                    if (stay) {
                        if (npc.blockPosition().distSqr(npc.home) > 3) {
                            goHome();
                        }
                        return;
                    }
                    if (--timer <= 0) {
                        legs = 1 + npc.random.nextInt(3);
                        state = PAUSE; // escolhe o primeiro destino já na próxima etapa
                        timer = 0;
                    }
                }
                case WALK -> {
                    if ((sinceMove > 10 && npc.getNavigation().isDone()) || --timer <= 0) {
                        npc.getNavigation().stop();
                        state = PAUSE;
                        timer = 50 + npc.random.nextInt(120);
                    }
                }
                case PAUSE -> {
                    if (--timer > 0) {
                        return;
                    }
                    if (stay || legs <= 0) {
                        goHome();
                        return;
                    }
                    int dbgNull = 0;
                    for (int i = 0; i < 30; i++) {
                        net.minecraft.world.phys.Vec3 t = pickSpot();
                        if (t == null) dbgNull++;
                        if (t != null && goTo(t.x, t.y, t.z)) {
                            legs--;
                            state = WALK;
                            timer = 600;
                            return;
                        }
                    }
                    if (System.getProperty("minerp.debugnpc") != null) br.minerp.menus.MinerpMenus.LOGGER.info("npc sem destino ({} nulos) em {}", dbgNull, npc.blockPosition());
                    goHome();
                }
                case RETURN -> {
                    if (npc.blockPosition().distSqr(npc.home) <= 4 || (sinceMove > 10 && npc.getNavigation().isDone()) || --timer <= 0) {
                        npc.getNavigation().stop();
                        state = IDLE;
                        timer = 100 + npc.random.nextInt(300);
                    }
                }
                default -> state = IDLE;
            }
        }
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
        if (!level().isClientSide && System.getProperty("minerp.debugnpc") != null && tickCount % 100 == 0) {
            br.minerp.menus.MinerpMenus.LOGGER.info("npc pos {} {}", blockPosition(), getNavigation().isDone());
        }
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
                sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 3.05, getZ(), 2, 0.15, 0.05, 0.15, 0.005);
            }
        }
    }
}
