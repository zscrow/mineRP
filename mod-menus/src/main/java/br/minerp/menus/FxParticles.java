package br.minerp.menus;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** Partículas próprias do mod (vapor, fuligem, engrenagem, raio, brasa). Os visuais vivem no cliente. */
public final class FxParticles {

    public static final SimpleParticleType STEAM = reg("steam");
    public static final SimpleParticleType SOOT = reg("soot");
    public static final SimpleParticleType GEAR = reg("gear");
    public static final SimpleParticleType VOLT = reg("volt");
    public static final SimpleParticleType EMBER = reg("ember");

    private FxParticles() {
    }

    private static SimpleParticleType reg(String name) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                ResourceLocation.fromNamespaceAndPath(MinerpMenus.MOD_ID, name), FabricParticleTypes.simple(true));
    }

    public static void init() {
        // só para forçar o carregamento da classe
    }
}
