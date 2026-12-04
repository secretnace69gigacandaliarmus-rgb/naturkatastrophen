package de.naturkatastrophen.util;

import net.minecraft.block.BlockState;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

/** Hilfsfunktionen fuer Partikel, Toene und Blockabfragen. */
public final class Fx {
    private static final double SICHTWEITE_QUADRAT = 160.0 * 160.0;

    private Fx() {}

    /**
     * Partikel mit grosser Sichtweite (normale Server-Partikel sieht man nur bis 32 Bloecke).
     */
    public static void partikel(ServerWorld world, ParticleEffect effekt, double x, double y, double z,
                                int anzahl, double dx, double dy, double dz, double tempo) {
        for (ServerPlayerEntity spieler : world.getPlayers()) {
            if (spieler.squaredDistanceTo(x, y, z) < SICHTWEITE_QUADRAT) {
                world.spawnParticles(spieler, effekt, true, x, y, z, anzahl, dx, dy, dz, tempo);
            }
        }
    }

    public static void ton(ServerWorld world, double x, double y, double z, SoundEvent ton,
                           float lautstaerke, float tonhoehe) {
        world.playSound(null, x, y, z, ton, SoundCategory.WEATHER, lautstaerke, tonhoehe);
    }

    public static boolean geladen(ServerWorld world, int x, int z) {
        return world.getChunkManager().isChunkLoaded(x >> 4, z >> 4);
    }

    /** Erste freie Hoehe ueber dem Boden (Laub wird ignoriert). */
    public static int bodenY(ServerWorld world, int x, int z) {
        return world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Darf dieser Block von einer Katastrophe zerstoert werden? Keine Truhen, kein Grundgestein usw. */
    public static boolean zerstoerbar(ServerWorld world, BlockPos pos, BlockState state, float maxHaerte) {
        if (state.isAir() || !state.getFluidState().isEmpty()) return false;
        if (world.getBlockEntity(pos) != null) return false;
        float haerte = state.getHardness(world, pos);
        return haerte >= 0 && haerte <= maxHaerte;
    }
}
