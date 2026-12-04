package de.naturkatastrophen.wetter;

import de.naturkatastrophen.registry.ModNetz;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

/** Verwaltet alle Wetterzellen und schickt sie regelmaessig an die Spieler. */
public final class WetterManager {
    private static final List<Wetterzelle> ZELLEN = new ArrayList<>();

    private WetterManager() {}

    public static Wetterzelle neu(ServerWorld world, WetterTyp typ, double x, double z, float radius) {
        Wetterzelle zelle = new Wetterzelle(world, typ, x, z, radius);
        ZELLEN.add(zelle);
        return zelle;
    }

    public static void entfernen(Wetterzelle zelle) {
        if (zelle != null) zelle.entfernt = true;
    }

    public static void alleEntfernen() {
        ZELLEN.clear();
    }

    public static void tick(MinecraftServer server) {
        ZELLEN.removeIf(z -> z.entfernt);
        if (server.getTicks() % 4 != 0) return;
        for (ServerWorld world : server.getWorlds()) {
            List<Wetterzelle> hier = new ArrayList<>();
            for (Wetterzelle z : ZELLEN) if (z.world == world) hier.add(z);
            for (ServerPlayerEntity spieler : world.getPlayers()) {
                if (!ServerPlayNetworking.canSend(spieler, ModNetz.WETTER)) continue;
                PacketByteBuf buf = PacketByteBufs.create();
                buf.writeVarInt(hier.size());
                for (Wetterzelle z : hier) {
                    buf.writeVarInt(z.id);
                    buf.writeByte(z.typ.ordinal());
                    buf.writeDouble(z.x);
                    buf.writeDouble(z.z);
                    buf.writeFloat(z.radius);
                    buf.writeFloat(z.staerke);
                    buf.writeFloat(z.windX);
                    buf.writeFloat(z.windZ);
                    buf.writeFloat(z.extra);
                }
                ServerPlayNetworking.send(spieler, ModNetz.WETTER, buf);
            }
        }
    }

    /** Staerkster Einfluss eines Wettertyps an einer Stelle (0..1). */
    public static float einfluss(ServerWorld world, WetterTyp typ, double x, double z) {
        float max = 0;
        for (Wetterzelle zelle : ZELLEN) {
            if (zelle.world == world && zelle.typ == typ && !zelle.entfernt) max = Math.max(max, zelle.einfluss(x, z));
        }
        return max;
    }
}
