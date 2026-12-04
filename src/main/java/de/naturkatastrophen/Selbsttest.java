package de.naturkatastrophen;

import de.naturkatastrophen.katastrophe.Katastrophe;
import de.naturkatastrophen.katastrophe.Typ;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Automatischer Test fuer GitHub: nur aktiv mit -Dnaturkatastrophen.selbsttest=true.
 * Startet alle Katastrophen nahe dem Spawn, laesst sie laufen und beendet den Server.
 */
public final class Selbsttest {
    private static final int DAUER = 4200;
    private static int tick;

    private Selbsttest() {}

    public static void init() {
        if (Boolean.getBoolean("naturkatastrophen.nurwelt")) {
            // nur eine Welt erzeugen (fuer die Demo) und sofort beenden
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
        if (tick == 40) {
            BlockPos spawn = world.getSpawnPos();
            starte(world, Typ.ERDBEBEN, Vec3d.ofCenter(spawn));
            starte(world, Typ.TORNADO, Vec3d.ofCenter(spawn).add(-40, 0, 40));
            starte(world, Typ.TSUNAMI, Vec3d.ofCenter(spawn).add(60, 0, -60));
            starte(world, Typ.VULKAN, Vec3d.ofCenter(spawn).add(-60, 0, -60));
        }
        if (tick % 400 == 0) {
            StringBuilder sb = new StringBuilder();
            for (Katastrophe k : KatastrophenManager.liste()) sb.append(k.getTyp()).append(' ');
            Naturkatastrophen.LOGGER.info("SELBSTTEST t={} aktiv=[{}] Entities={}", tick, sb.toString().trim(),
                    world.iterateEntities().spliterator().getExactSizeIfKnown());
        }
        if (tick == DAUER) {
            Naturkatastrophen.LOGGER.info("SELBSTTEST OK nach {} Ticks, noch aktiv: {}", tick, KatastrophenManager.anzahl());
            KatastrophenManager.stoppeAlle();
            server.stop(false);
        }
    }

    private static void starte(ServerWorld world, Typ typ, Vec3d pos) {
        Katastrophe k = KatastrophenManager.starte(world, typ, pos, null, true);
        Naturkatastrophen.LOGGER.info("SELBSTTEST {} gestartet: {}", typ, k != null ? k.getPosition() : "NICHT MOEGLICH");
    }
}
