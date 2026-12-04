package de.naturkatastrophen;

import de.naturkatastrophen.katastrophe.Erdbeben;
import de.naturkatastrophen.katastrophe.Katastrophe;
import de.naturkatastrophen.katastrophe.Tornado;
import de.naturkatastrophen.katastrophe.Tsunami;
import de.naturkatastrophen.katastrophe.Typ;
import de.naturkatastrophen.katastrophe.Vulkan;
import de.naturkatastrophen.util.Fx;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/** Verwaltet laufende Katastrophen und loest zufaellige Ereignisse aus. */
public final class KatastrophenManager {
    private static final int MAX_AKTIV = 12;
    private static final List<Katastrophe> AKTIV = new ArrayList<>();
    private static final Map<RegistryKey<World>, Integer> COUNTDOWN = new HashMap<>();

    private KatastrophenManager() {}

    public static void tick(MinecraftServer server) {
        for (Katastrophe k : new ArrayList<>(AKTIV)) {
            try {
                k.tick();
            } catch (Exception ex) {
                Naturkatastrophen.LOGGER.error("Fehler in Katastrophe {}", k.getTyp(), ex);
                k.stoppen();
            }
        }
        AKTIV.removeIf(Katastrophe::istBeendet);

        for (ServerWorld world : server.getWorlds()) {
            zufallsEreignisse(world);
        }
    }

    // ---------------- Zufallsereignisse ----------------

    private static void zufallsEreignisse(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) return;
        GameRules regeln = world.getGameRules();
        if (!regeln.getBoolean(ModRegeln.AKTIV)) return;

        List<ServerPlayerEntity> spieler = world.getPlayers(p -> !p.isSpectator() && p.isAlive());
        if (spieler.isEmpty()) return;

        int intervall = Math.max(1, regeln.getInt(ModRegeln.INTERVALL)) * 1200; // Minuten -> Ticks
        int rest = COUNTDOWN.getOrDefault(world.getRegistryKey(), -1);
        if (rest < 0 || rest > intervall * 2) rest = zufallsWartezeit(world.getRandom(), intervall);

        rest--;
        if (rest <= 0) {
            Random random = world.getRandom();
            ServerPlayerEntity ziel = spieler.get(random.nextInt(spieler.size()));
            int r = random.nextInt(100);
            Typ typ = r < 35 ? Typ.ERDBEBEN : r < 70 ? Typ.TORNADO : r < 85 ? Typ.TSUNAMI : Typ.VULKAN;
            Katastrophe k = starte(world, typ, ziel.getPos(), ziel, false);
            if (k == null && typ == Typ.TSUNAMI) {
                starte(world, Typ.ERDBEBEN, ziel.getPos(), ziel, false); // kein Meer in der Naehe
            }
            rest = zufallsWartezeit(random, intervall);
        }
        COUNTDOWN.put(world.getRegistryKey(), rest);
    }

    private static int zufallsWartezeit(Random random, int intervall) {
        return intervall / 2 + random.nextInt(intervall);
    }

    // ---------------- Starten ----------------

    /**
     * Startet eine Katastrophe in der Naehe von {@code pos}.
     * Per Befehl: Tornado und Vulkan erscheinen in Blickrichtung, der Tsunami kommt von vorne
     * (oder vom Meer, falls eines in der Naehe ist).
     */
    @Nullable
    public static Katastrophe starte(ServerWorld world, Typ typ, Vec3d pos,
                                     @Nullable ServerPlayerEntity spieler, boolean perBefehl) {
        if (AKTIV.size() >= MAX_AKTIV) return null;
        Random random = world.getRandom();

        double winkel;
        if (spieler != null && perBefehl) {
            Vec3d blick = spieler.getRotationVector();
            winkel = Math.atan2(blick.z, blick.x);
        } else {
            winkel = random.nextDouble() * Math.PI * 2;
        }
        double rx = Math.cos(winkel), rz = Math.sin(winkel);
        BlockPos spielerPos = BlockPos.ofFloored(pos);

        Katastrophe k = switch (typ) {
            case TORNADO -> {
                double d = perBefehl ? 45 : 60 + random.nextInt(25);
                Vec3d start = new Vec3d(pos.x + rx * d, pos.y, pos.z + rz * d);
                if (!Fx.geladen(world, MathHelper.floor(start.x), MathHelper.floor(start.z))) yield null;
                double richtungZumSpieler = winkel + Math.PI + random.nextGaussian() * 0.25;
                yield new Tornado(world, start, richtungZumSpieler, spieler != null ? spieler.getUuid() : null);
            }
            case ERDBEBEN -> {
                int x = spielerPos.getX() + (perBefehl ? 0 : random.nextInt(25) - 12);
                int z = spielerPos.getZ() + (perBefehl ? 0 : random.nextInt(25) - 12);
                if (!Fx.geladen(world, x, z)) yield null;
                yield new Erdbeben(world, new BlockPos(x, Fx.bodenY(world, x, z), z));
            }
            case VULKAN -> {
                double d = perBefehl ? 95 : 110 + random.nextInt(15);
                int x = MathHelper.floor(pos.x + rx * d);
                int z = MathHelper.floor(pos.z + rz * d);
                if (!Fx.geladen(world, x, z)) yield null;
                yield new Vulkan(world, new BlockPos(x, world.getTopY(Heightmap.Type.OCEAN_FLOOR, x, z), z));
            }
            case TSUNAMI -> {
                Direction ozean = findeOzean(world, spielerPos);
                Direction laufrichtung;
                if (ozean != null) {
                    laufrichtung = ozean.getOpposite();
                } else if (perBefehl) {
                    Direction blick = spieler != null
                            ? spieler.getHorizontalFacing()
                            : Direction.Type.HORIZONTAL.random(random);
                    laufrichtung = blick.getOpposite(); // Welle kommt dir entgegen
                } else {
                    yield null;
                }
                int boden = Fx.bodenY(world, spielerPos.getX(), spielerPos.getZ());
                int pegel = perBefehl ? Math.max(world.getSeaLevel(), boden - 2) : world.getSeaLevel();
                yield new Tsunami(world, spielerPos, laufrichtung, pegel);
            }
        };

        if (k == null) return null;
        AKTIV.add(k);
        ankuendigen(world, k);
        return k;
    }

    @Nullable
    private static Direction findeOzean(ServerWorld world, BlockPos pos) {
        for (int d = 16; d <= 96; d += 16) {
            for (Direction r : Direction.Type.HORIZONTAL) {
                if (world.getBiome(pos.offset(r, d)).isIn(BiomeTags.IS_OCEAN)) return r;
            }
        }
        return null;
    }

    private static void ankuendigen(ServerWorld world, Katastrophe k) {
        Vec3d p = k.getPosition();
        Text text = Text.literal("⚠ ").formatted(Formatting.RED)
                .append(Text.literal(k.getTyp().warnung).formatted(Formatting.GOLD, Formatting.BOLD));
        for (ServerPlayerEntity s : world.getPlayers()) {
            if (s.squaredDistanceTo(p) < 250 * 250) {
                s.sendMessage(text, false);
                s.playSound(SoundEvents.BLOCK_BELL_USE, SoundCategory.MASTER, 1f, 0.6f);
            }
        }
    }

    // ---------------- Verwaltung ----------------

    public static void stoppeAlle() {
        for (Katastrophe k : new ArrayList<>(AKTIV)) k.stoppen();
        AKTIV.clear();
    }

    public static int anzahl() {
        return AKTIV.size();
    }

    public static List<Katastrophe> liste() {
        return new ArrayList<>(AKTIV);
    }
}
