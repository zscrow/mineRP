package br.minerp.menus.client;

import br.minerp.menus.FxParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** Partículas steampunk: vapor que cresce e some, fuligem, engrenagens que giram, raios e brasas luminosas. */
public class MinerpParticle extends TextureSheetParticle {

    enum Kind { STEAM, SOOT, GEAR, VOLT, EMBER }

    private final Kind kind;
    private final float startSize;
    private final float spin;

    MinerpParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, Kind kind) {
        super(level, x, y, z);
        this.kind = kind;
        this.xd = vx;
        this.yd = vy;
        this.zd = vz;
        this.hasPhysics = false;
        this.pickSprite(sprites);
        float spinVal = 0f;
        switch (kind) {
            case STEAM -> {
                lifetime = 24 + random.nextInt(18);
                quadSize = 0.14f + random.nextFloat() * 0.1f;
                gravity = -0.02f;
                float g = 0.9f + random.nextFloat() * 0.1f;
                rCol = g;
                gCol = g;
                bCol = g;
                alpha = 0.85f;
                spinVal = (random.nextFloat() - 0.5f) * 0.1f;
                roll = random.nextFloat() * 6.28f;
            }
            case SOOT -> {
                lifetime = 22 + random.nextInt(16);
                quadSize = 0.12f + random.nextFloat() * 0.08f;
                gravity = -0.012f;
                float g = 0.18f + random.nextFloat() * 0.12f;
                rCol = g;
                gCol = g;
                bCol = g;
                alpha = 0.75f;
                spinVal = (random.nextFloat() - 0.5f) * 0.1f;
                roll = random.nextFloat() * 6.28f;
            }
            case GEAR -> {
                lifetime = 16 + random.nextInt(12);
                quadSize = 0.08f + random.nextFloat() * 0.05f;
                gravity = 0.45f;
                hasPhysics = true;
                spinVal = (random.nextFloat() - 0.5f) * 0.9f;
                rCol = 1f;
                gCol = 0.8f;
                bCol = 0.45f;
            }
            case VOLT -> {
                lifetime = 4 + random.nextInt(5);
                quadSize = 0.1f + random.nextFloat() * 0.12f;
                gravity = 0f;
                rCol = 0.55f;
                gCol = 0.95f;
                bCol = 1f;
            }
            case EMBER -> {
                lifetime = 10 + random.nextInt(12);
                quadSize = 0.08f + random.nextFloat() * 0.06f;
                gravity = -0.03f;
                rCol = 1f;
                gCol = 0.55f + random.nextFloat() * 0.2f;
                bCol = 0.15f;
            }
            default -> {
            }
        }
        this.spin = spinVal;
        this.startSize = quadSize;
        this.oRoll = roll;
    }

    @Override
    public void tick() {
        this.oRoll = roll;
        roll += spin;
        super.tick();
        float t = age / (float) lifetime;
        switch (kind) {
            case STEAM, SOOT -> {
                quadSize = startSize * (1f + t * 3.2f);
                alpha = (kind == Kind.STEAM ? 0.85f : 0.75f) * (1f - t * t);
                xd *= 0.94;
                zd *= 0.94;
            }
            case GEAR -> alpha = 1f - t * t * t;
            case VOLT -> {
                roll = random.nextFloat() * 6.28f;
                oRoll = roll;
                alpha = 1f - t;
            }
            case EMBER -> {
                quadSize = startSize * (1f - t * 0.8f);
                alpha = 1f - t * 0.6f;
            }
            default -> {
            }
        }
    }

    @Override
    public void render(com.mojang.blaze3d.vertex.VertexConsumer buffer, net.minecraft.client.Camera camera, float partialTick) {
        // Vapor perto dos olhos não deve esconder a mira durante o voo ou um disparo.
        float opacity = alpha;
        if (kind == Kind.STEAM || kind == Kind.SOOT) {
            double distance = camera.getPosition().distanceToSqr(x, y, z);
            if (distance < 1.0) return;
            alpha *= (float) Math.min(1.0, (distance - 1.0) / 4.0);
        }
        super.render(buffer, camera, partialTick);
        alpha = opacity;
    }

    @Override
    public int getLightColor(float partialTick) {
        return switch (kind) {
            case GEAR, VOLT, EMBER -> 0xF000F0;
            default -> super.getLightColor(partialTick);
        };
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    static void register() {
        ParticleFactoryRegistry reg = ParticleFactoryRegistry.getInstance();
        reg.register(FxParticles.STEAM, s -> (t, l, x, y, z, vx, vy, vz) -> new MinerpParticle(l, x, y, z, vx, vy, vz, s, Kind.STEAM));
        reg.register(FxParticles.SOOT, s -> (t, l, x, y, z, vx, vy, vz) -> new MinerpParticle(l, x, y, z, vx, vy, vz, s, Kind.SOOT));
        reg.register(FxParticles.GEAR, s -> (t, l, x, y, z, vx, vy, vz) -> new MinerpParticle(l, x, y, z, vx, vy, vz, s, Kind.GEAR));
        reg.register(FxParticles.VOLT, s -> (t, l, x, y, z, vx, vy, vz) -> new MinerpParticle(l, x, y, z, vx, vy, vz, s, Kind.VOLT));
        reg.register(FxParticles.EMBER, s -> (t, l, x, y, z, vx, vy, vz) -> new MinerpParticle(l, x, y, z, vx, vy, vz, s, Kind.EMBER));
    }
}
