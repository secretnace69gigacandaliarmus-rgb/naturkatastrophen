package de.naturkatastrophen.util;

import de.naturkatastrophen.registry.ModNetz;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import de.naturkatastrophen.registry.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/** Hilfsfunktionen fuer Partikel, Toene, Kamerawackeln und Blockabfragen. */
public final class Fx {
    private static final double SICHTWEITE_QUADRAT = 200.0 * 200.0;

    private Fx() {}

    /**
     * Partikel mit grosser Sichtweite. Mit anzahl &gt; 0 werden sie zufaellig verteilt
     * (dx/dy/dz = Streuung, tempo = zufaellige Geschwindigkeit).
     */
    public static void partikel(ServerWorld world, ParticleEffect effekt, double x, double y, double z,
                                int anzahl, double dx, double dy, double dz, double tempo) {
        for (ServerPlayerEntity spieler : world.getPlayers()) {
            if (spieler.squaredDistanceTo(x, y, z) < SICHTWEITE_QUADRAT) {
                world.spawnParticles(spieler, effekt, true, x, y, z, anzahl, dx, dy, dz, tempo);
            }
        }
    }

    /** Ein einzelnes Partikel mit genau dieser Geschwindigkeit. */
    public static void partikelGenau(ServerWorld world, ParticleEffect effekt, double x, double y, double z,
                                     double vx, double vy, double vz) {
        partikel(world, effekt, x, y, z, 0, vx, vy, vz, 1.0);
    }

    public static void ton(ServerWorld world, double x, double y, double z, SoundEvent ton,
                           float lautstaerke, float tonhoehe) {
        world.playSound(null, x, y, z, ton, SoundCategory.WEATHER, lautstaerke, tonhoehe);
    }

    /**
     * Laesst bei Spielern in der Naehe die Kamera wackeln (nimmt mit der Entfernung ab).
     * Spieler ohne Mod auf dem Client bekommen bei Erdbeben stattdessen Uebelkeit.
     */
    public static void wackeln(ServerWorld world, Vec3d zentrum, double radius, float staerke, byte art) {
        if (staerke <= 0.01f) return;
        for (ServerPlayerEntity spieler : world.getPlayers()) {
            double d = Math.sqrt(spieler.squaredDistanceTo(zentrum));
            if (d >= radius) continue;
            float f = staerke * (float) Math.pow(1 - d / radius, 1.3);
            if (f < 0.02f) continue;
            if (ServerPlayNetworking.canSend(spieler, ModNetz.WACKELN)) {
                PacketByteBuf buf = PacketByteBufs.create();
                buf.writeFloat(f);
                buf.writeByte(art);
                ServerPlayNetworking.send(spieler, ModNetz.WACKELN, buf);
            } else if (art == ModNetz.ART_ERDBEBEN && f > 0.4f && world.getTime() % 40 == 0) {
                spieler.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 140, 0, false, false));
            }
        }
    }

    /** Greller Lichtblitz auf dem Bildschirm (Einschlag, Explosion). farbe als 0xRRGGBB. */
    public static void blendung(ServerWorld world, Vec3d mitte, double radius, float staerke, int farbe) {
        for (ServerPlayerEntity spieler : world.getPlayers()) {
            double d = Math.sqrt(spieler.squaredDistanceTo(mitte));
            if (d > radius || !ServerPlayNetworking.canSend(spieler, ModNetz.BLENDUNG)) continue;
            PacketByteBuf buf = PacketByteBufs.create();
            buf.writeFloat(staerke * (float) Math.max(0.25, 1 - d / radius));
            buf.writeInt(farbe);
            ServerPlayNetworking.send(spieler, ModNetz.BLENDUNG, buf);
        }
    }

    /** Ist an dieser Stelle der Himmel zu sehen (also ungeschuetzt im Freien)? */
    public static boolean imFreien(ServerWorld world, net.minecraft.entity.Entity e) {
        return world.isSkyVisible(e.getBlockPos().up());
    }

    /** Waehlt eine Stelle auf der Oberflaeche in der Naehe (fuer Effekte auf dem Land). */
    public static BlockPos oberflaeche(ServerWorld world, double x, double z) {
        int bx = MathHelper.floor(x), bz = MathHelper.floor(z);
        return new BlockPos(bx, world.getTopY(Heightmap.Type.MOTION_BLOCKING, bx, bz) - 1, bz);
    }

    /** Unwetterwarnung: grosser Titel auf dem Bildschirm und Sirene. */
    public static void warnung(ServerWorld world, Vec3d mitte, double radius, String titel, String untertitel) {
        for (ServerPlayerEntity spieler : world.getPlayers()) {
            if (spieler.squaredDistanceTo(mitte) > radius * radius) continue;
            spieler.networkHandler.sendPacket(new TitleFadeS2CPacket(8, 70, 25));
            spieler.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal(untertitel).formatted(Formatting.GOLD)));
            spieler.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("\u26a0 " + titel + " \u26a0").formatted(Formatting.RED, Formatting.BOLD)));
            spieler.playSound(ModSounds.SIRENE, net.minecraft.sound.SoundCategory.MASTER, 0.9f, 1.0f);
        }
    }

    /**
     * Wind wirkt auf ein Wesen: die waagerechte Geschwindigkeit naehert sich dem Wind an.
     * Fliegende Spieler im Kreativmodus und Zuschauer bleiben unberuehrt.
     */
    public static void windSchieben(Entity e, double wx, double wz, double faktor) {
        if (e.isSpectator()) return;
        if (e instanceof PlayerEntity p && p.getAbilities().flying) return;
        var v = e.getVelocity();
        double k = e.isOnGround() ? faktor * 0.6 : faktor;
        e.setVelocity(v.x + (wx - v.x) * k, v.y, v.z + (wz - v.z) * k);
        e.velocityModified = true;
    }

    public static boolean geladen(ServerWorld world, int x, int z) {
        return world.getChunkManager().isChunkLoaded(x >> 4, z >> 4);
    }

    /** Erste freie Hoehe ueber dem Boden (Laub wird ignoriert). */
    public static int bodenY(ServerWorld world, int x, int z) {
        return world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /**
     * Erste freie Hoehe ueber dem echten Erdboden: Baeume, Pflanzen und Wasser werden uebersprungen.
     */
    public static int grundY(ServerWorld world, int x, int z) {
        int y = bodenY(world, x, z) - 1;
        BlockPos.Mutable p = new BlockPos.Mutable(x, y, z);
        int min = world.getBottomY() + 1;
        while (y > min) {
            p.setY(y);
            BlockState s = world.getBlockState(p);
            if (s.isAir() || s.isIn(BlockTags.LOGS) || s.isIn(BlockTags.LEAVES) || s.isReplaceable()) {
                y--;
            } else {
                break;
            }
        }
        return y + 1;
    }

    /** Glattes 2D-Rauschen (0..1) fuer zusammenhaengende Flaechen statt Zufallsflecken. */
    public static double rauschen2d(int x, int z, double skala, long seed) {
        double fx = x / skala, fz = z / skala;
        int x0 = (int) Math.floor(fx), z0 = (int) Math.floor(fz);
        double tx = fx - x0, tz = fz - z0;
        tx = tx * tx * (3 - 2 * tx);
        tz = tz * tz * (3 - 2 * tz);
        double a = hash(x0, z0, seed), b = hash(x0 + 1, z0, seed);
        double c = hash(x0, z0 + 1, seed), d = hash(x0 + 1, z0 + 1, seed);
        double oben = a + (b - a) * tx, unten = c + (d - c) * tx;
        return oben + (unten - oben) * tz;
    }

    private static double hash(int x, int z, long seed) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL);
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Darf dieser Block von einer Katastrophe zerstoert werden? Keine Truhen, kein Grundgestein usw. */
    public static boolean zerstoerbar(ServerWorld world, BlockPos pos, BlockState state, float maxHaerte) {
        if (state.isAir() || !state.getFluidState().isEmpty()) return false;
        if (world.getBlockEntity(pos) != null) return false;
        float haerte = state.getHardness(world, pos);
        return haerte >= 0 && haerte <= maxHaerte;
    }

    /** Glattes periodisches Rauschen ueber einen Winkel (Summe von Sinuswellen). */
    public static double winkelRauschen(double winkel, double[] phasen) {
        double s = 0, norm = 0;
        for (int k = 0; k < phasen.length; k++) {
            double amp = 1.0 / (k + 1);
            s += amp * Math.sin((k + 2) * winkel + phasen[k]);
            norm += amp;
        }
        return s / norm;
    }
}
