package net.geforce.securitycraft.util;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;

/**
 * Ensures full runtime compatibility across PaperMC 1.20.x, 1.21.x, and 26.x+.
 * Handles Paper/Spigot Particle enum renames safely without NoSuchFieldError.
 */
public final class VersionCompat {

    private static final Particle DUST_PARTICLE = resolveParticle("DUST", "REDSTONE");
    private static final Particle EXPLOSION_PARTICLE = resolveParticle("EXPLOSION", "EXPLOSION_LARGE");
    private static final Particle SMOKE_PARTICLE = resolveParticle("LARGE_SMOKE", "SMOKE_LARGE");

    private VersionCompat() {}

    private static Particle resolveParticle(String primary, String legacy) {
        try {
            return Particle.valueOf(primary);
        } catch (IllegalArgumentException ignored) {
            try {
                return Particle.valueOf(legacy);
            } catch (IllegalArgumentException ignored2) {
                return Particle.FLAME;
            }
        }
    }

    public static void spawnRedstoneDust(World world, Location loc, Color color, float size) {
        if (world == null || loc == null) return;
        try {
            Particle.DustOptions options = new Particle.DustOptions(color, size);
            world.spawnParticle(DUST_PARTICLE, loc, 1, 0, 0, 0, options);
        } catch (Throwable ignored) {
            world.spawnParticle(Particle.CRIT, loc, 1, 0, 0, 0, 0);
        }
    }

    public static void spawnExplosionParticle(World world, Location loc) {
        if (world == null || loc == null) return;
        try {
            world.spawnParticle(EXPLOSION_PARTICLE, loc, 1);
        } catch (Throwable ignored) {
        }
    }

    public static void spawnSmokeParticle(World world, Location loc, int count) {
        if (world == null || loc == null) return;
        try {
            world.spawnParticle(SMOKE_PARTICLE, loc, count, 0.2, 0.2, 0.2, 0.02);
        } catch (Throwable ignored) {
        }
    }

    @SuppressWarnings("deprecation")
    public static org.bukkit.potion.PotionEffectType getSlownessEffect() {
        try {
            var field = org.bukkit.potion.PotionEffectType.class.getField("SLOWNESS");
            return (org.bukkit.potion.PotionEffectType) field.get(null);
        } catch (Throwable ignored) {
            return org.bukkit.potion.PotionEffectType.SLOW;
        }
    }
}
