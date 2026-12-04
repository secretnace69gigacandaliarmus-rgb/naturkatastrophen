package de.naturkatastrophen;

import de.naturkatastrophen.katastrophe.Katastrophe;
import de.naturkatastrophen.katastrophe.Typ;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

/**
 * Automatischer Test fuer GitHub: nur aktiv mit -Dnaturkatastrophen.selbsttest=true.
 * Startet alle 30 Katastrophen (in fuenf Wellen) nahe dem Spawn, laesst sie laufen und beendet den Server.
 */
public final class Selbsttest {
    private static final int DAUER = 9800;
    private static int tick;
    private static long startZeit;

    private Selbsttest() {}

    public static void init() {
        if (Boolean.getBoolean("naturkatastrophen.nurwelt")) {
            ServerTickEvents.END_SERVER_TICK.register(server -> {
                if (++tick == 40) server.stop(false);
            });
            return;
        }
        if (!Boolean.getBoolean("naturkatastrophen.selbsttest")) return;
        Naturkatastrophen.LOGGER.info("SELBSTTEST aktiviert");
        ServerTickEvents.END_SERVER_TICK.register(Selbsttest::tick);
    }

    private static void tick(MinecraftServer server) {
        tick++;
        ServerWorld world = server.getOverworld();
        Vec3d s = Vec3d.ofCenter(world.getSpawnPos());
        if (tick == 1) startZeit = System.currentTimeMillis();
        if (tick == 40) {
            starte(world, Typ.ERDBEBEN, s, null);
            starte(world, Typ.TORNADO, s.add(-60, 0, 60), "keil");
            starte(world, Typ.TSUNAMI, s.add(80, 0, -80), null);
            starte(world, Typ.VULKAN, s.add(-80, 0, -80), null);
            starte(world, Typ.METEOR, s.add(100, 0, 100), null);
        }
        if (tick == 1600) {
            starte(world, Typ.HURRIKAN, s, null);
            starte(world, Typ.WALDBRAND, s.add(60, 0, 0), null);
            starte(world, Typ.ERDFALL, s.add(-40, 0, 20), null);
            starte(world, Typ.BERGSTURZ, s.add(0, 0, -60), null);
            starte(world, Typ.TORNADO, s.add(40, 0, 80), "mehrfach");
        }
        if (tick == 3200) {
            starte(world, Typ.SUPERZELLE, s, null);
            starte(world, Typ.HAGELSTURM, s.add(30, 0, 30), null);
            starte(world, Typ.SCHNEESTURM, s.add(-30, 0, 30), null);
            starte(world, Typ.SANDSTURM, s.add(30, 0, -30), null);
            starte(world, Typ.STURZFLUT, s.add(-50, 0, -20), null);
            starte(world, Typ.FEUERWIRBEL, s.add(70, 0, 40), null);
            starte(world, Typ.METEOR, s.add(-90, 0, 90), "schauer");
            starte(world, Typ.TORNADO, s.add(-70, 0, 0), "seil");
        }
        if (tick == 4800) {
            starte(world, Typ.RIESENMETEOR, s, null);
            starte(world, Typ.ALIENS, s.add(40, 0, 0), null);
            starte(world, Typ.ZOMBIES, s.add(-40, 0, 0), null);
            starte(world, Typ.SCHWARZES_LOCH, s.add(0, 0, 60), null);
            starte(world, Typ.SONNENSTURM, s, null);
            starte(world, Typ.SAEUREREGEN, s.add(20, 0, 20), null);
            starte(world, Typ.EISSTURM, s.add(-20, 0, -20), null);
            starte(world, Typ.HEUSCHRECKEN, s.add(10, 0, -40), null);
        }
        if (tick == 6600) {
            starte(world, Typ.SONNENEXPLOSION, s, null);
            starte(world, Typ.HITZEWELLE, s.add(30, 0, 0), null);
            starte(world, Typ.SPALTENERUPTION, s.add(-30, 0, 30), null);
            starte(world, Typ.KUGELBLITZE, s.add(0, 0, -30), null);
            starte(world, Typ.SCHWERKRAFT, s.add(50, 0, 50), null);
            starte(world, Typ.TORNADO_AUSBRUCH, s, null);
            starte(world, Typ.DERECHO, s.add(-50, 0, -50), null);
        }
        if (tick % 400 == 0) {
            StringBuilder sb = new StringBuilder();
            for (Katastrophe k : KatastrophenManager.liste()) sb.append(k.getTyp()).append(' ');
            long ms = System.currentTimeMillis() - startZeit;
            Naturkatastrophen.LOGGER.info("SELBSTTEST t={} ({} ms, {} Ticks/s) aktiv=[{}]", tick, ms,
                    String.format("%.1f", tick * 1000.0 / Math.max(1, ms)), sb.toString().trim());
        }
        if (tick == DAUER) {
            Naturkatastrophen.LOGGER.info("SELBSTTEST OK nach {} Ticks, noch aktiv: {}", tick, KatastrophenManager.anzahl());
            KatastrophenManager.stoppeAlle();
            server.stop(false);
        }
    }

    private static void starte(ServerWorld world, Typ typ, Vec3d pos, @Nullable String option) {
        BlockPos b = BlockPos.ofFloored(pos);
        Vec3d p = new Vec3d(pos.x, world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, b.getX(), b.getZ()), pos.z);
        Katastrophe k = KatastrophenManager.starte(world, typ, p, null, true, option);
        Naturkatastrophen.LOGGER.info("SELBSTTEST {} gestartet: {}", typ, k != null ? k.getPosition() : "NICHT MOEGLICH");
    }
}
