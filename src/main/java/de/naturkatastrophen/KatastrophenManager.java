package de.naturkatastrophen;

import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.katastrophe.Bergsturz;
import de.naturkatastrophen.katastrophe.Erdbeben;
import de.naturkatastrophen.katastrophe.Erdfall;
import de.naturkatastrophen.katastrophe.Hagelsturm;
import de.naturkatastrophen.katastrophe.Hurrikan;
import de.naturkatastrophen.katastrophe.Katastrophe;
import de.naturkatastrophen.katastrophe.Meteor;
import de.naturkatastrophen.katastrophe.Sandsturm;
import de.naturkatastrophen.katastrophe.Schneesturm;
import de.naturkatastrophen.katastrophe.Sturzflut;
import de.naturkatastrophen.katastrophe.Superzelle;
import de.naturkatastrophen.katastrophe.Tornado;
import de.naturkatastrophen.katastrophe.Tsunami;
import de.naturkatastrophen.katastrophe.Typ;
import de.naturkatastrophen.katastrophe.Vulkan;
import de.naturkatastrophen.katastrophe.Waldbrand;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterManager;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import org.jetbrains.annotations.Nullable;

/** Verwaltet laufende Katastrophen und loest zufaellige, zum Gelaende passende Ereignisse aus. */
public final class KatastrophenManager {
    private static final int MAX_AKTIV = 16;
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
        WetterManager.tick(server);
        for (ServerWorld world : server.getWorlds()) zufallsEreignisse(world);
    }

    /** Fuer Katastrophen, die weitere ausloesen (z. B. Tornado aus einer Superzelle). */
    public static void hinzufuegen(Katastrophe k) {
        if (AKTIV.size() < MAX_AKTIV) AKTIV.add(k);
        else k.stoppen();
    }

    // ---------------- Zufallsereignisse ----------------

    private static void zufallsEreignisse(ServerWorld world) {
        if (world.getRegistryKey() != World.OVERWORLD) return;
        GameRules regeln = world.getGameRules();
        if (!regeln.getBoolean(ModRegeln.AKTIV)) return;
        List<ServerPlayerEntity> spieler = world.getPlayers(p -> !p.isSpectator() && p.isAlive());
        if (spieler.isEmpty()) return;

        int intervall = Math.max(1, regeln.getInt(ModRegeln.INTERVALL)) * 1200;
        Random random = world.getRandom();
        int rest = COUNTDOWN.getOrDefault(world.getRegistryKey(), -1);
        // die erste Katastrophe kommt nach 2 bis 4 Minuten
        if (rest < 0) rest = 2400 + random.nextInt(2400);
        if (rest > intervall * 2) rest = intervall;
        rest--;
        if (rest <= 0) {
            ServerPlayerEntity ziel = spieler.get(random.nextInt(spieler.size()));
            Typ typ = zufallsTyp(world, ziel, random);
            Katastrophe k = starte(world, typ, ziel.getPos(), ziel, false, null);
            if (k == null) starte(world, Typ.ERDBEBEN, ziel.getPos(), ziel, false, null);
            rest = (int) (intervall * (0.6 + random.nextDouble() * 0.8));
        }
        COUNTDOWN.put(world.getRegistryKey(), rest);
    }

    /** Waehlt eine Katastrophe, die zur Umgebung passt (Wueste: Sandsturm, Schnee: Blizzard, Kueste: Tsunami ...). */
    private static Typ zufallsTyp(ServerWorld world, ServerPlayerEntity sp, Random random) {
        BlockPos p = sp.getBlockPos();
        RegistryEntry<Biome> biom = world.getBiome(p);
        boolean kalt = biom.value().getTemperature() < 0.15f;
        boolean wueste = biom.matchesKey(BiomeKeys.DESERT) || biom.isIn(BiomeTags.IS_BADLANDS);
        boolean wald = biom.isIn(BiomeTags.IS_FOREST) || biom.isIn(BiomeTags.IS_TAIGA) || biom.isIn(BiomeTags.IS_JUNGLE)
                || biom.isIn(BiomeTags.IS_SAVANNA);
        boolean berg = biom.isIn(BiomeTags.IS_MOUNTAIN) || biom.isIn(BiomeTags.IS_HILL) || p.getY() > 105;
        boolean ebene = biom.matchesKey(BiomeKeys.PLAINS) || biom.matchesKey(BiomeKeys.SUNFLOWER_PLAINS) || biom.isIn(BiomeTags.IS_SAVANNA);
        boolean meer = findeOzean(world, p) != null;
        boolean fluss = findeWasser(world, p) != null;

        Map<Typ, Integer> g = new EnumMap<>(Typ.class);
        g.put(Typ.TORNADO, kalt ? 3 : 10 + (ebene ? 8 : 0));
        g.put(Typ.FEUERWIRBEL, kalt ? 0 : 2 + (wald ? 2 : 0));
        g.put(Typ.HURRIKAN, meer && !kalt ? 10 : 1);
        g.put(Typ.SUPERZELLE, kalt ? 2 : 9 + (ebene ? 4 : 0));
        g.put(Typ.HAGELSTURM, kalt ? 3 : 7);
        g.put(Typ.SCHNEESTURM, kalt ? 20 : 2);
        g.put(Typ.SANDSTURM, wueste ? 22 : 1);
        g.put(Typ.WALDBRAND, wald && !kalt ? 13 : (wueste || kalt ? 0 : 2));
        g.put(Typ.TSUNAMI, meer ? 9 : 0);
        g.put(Typ.STURZFLUT, fluss ? 11 : (wueste ? 3 : 1));
        g.put(Typ.ERDBEBEN, 9);
        g.put(Typ.ERDFALL, 6);
        g.put(Typ.BERGSTURZ, berg ? 14 : 1);
        g.put(Typ.VULKAN, 4);
        g.put(Typ.METEOR, 5);

        int summe = 0;
        for (int w : g.values()) summe += w;
        int r = random.nextInt(summe);
        for (Map.Entry<Typ, Integer> e : g.entrySet()) {
            r -= e.getValue();
            if (r < 0) return e.getKey();
        }
        return Typ.ERDBEBEN;
    }

    // ---------------- Starten ----------------

    /**
     * Startet eine Katastrophe in der Naehe von {@code pos}. Per Befehl erscheinen Tornado, Vulkan usw.
     * in Blickrichtung. {@code option}: Tornado-Form (seil, kegel, keil, mehrfach, wasserhose) oder "schauer" beim Meteor.
     */
    @Nullable
    public static Katastrophe starte(ServerWorld world, Typ typ, Vec3d pos, @Nullable ServerPlayerEntity spieler,
                                     boolean perBefehl, @Nullable String option) {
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
        double zumSpieler = winkel + Math.PI; // Richtung von "vorne" zurueck zum Spieler

        Katastrophe k = switch (typ) {
            case TORNADO, FEUERWIRBEL -> {
                double d = perBefehl ? 55 : 70 + random.nextInt(25);
                Vec3d start = new Vec3d(pos.x + rx * d, pos.y, pos.z + rz * d);
                int sx = MathHelper.floor(start.x), sz = MathHelper.floor(start.z);
                if (!Fx.geladen(world, sx, sz)) yield null;
                int form;
                if (typ == Typ.FEUERWIRBEL) {
                    form = TornadoEntity.FEUER;
                } else if (option != null) {
                    form = formAusName(option);
                } else {
                    BlockState unten = world.getBlockState(new BlockPos(sx, Fx.bodenY(world, sx, sz) - 1, sz));
                    if (unten.isOf(Blocks.WATER)) form = TornadoEntity.WASSERHOSE;
                    else {
                        int r = random.nextInt(100);
                        form = r < 22 ? TornadoEntity.SEIL : r < 55 ? TornadoEntity.KEGEL : r < 80 ? TornadoEntity.KEIL : TornadoEntity.MEHRFACH;
                    }
                }
                float groesse = form == TornadoEntity.KEIL ? 1.0f + random.nextFloat() * 0.3f : 0.85f + random.nextFloat() * 0.35f;
                Tornado t = new Tornado(world, start, zumSpieler + random.nextGaussian() * 0.2,
                        spieler != null ? spieler.getUuid() : null, form, groesse);
                if (typ == Typ.FEUERWIRBEL) hinzufuegen(new Waldbrand(world, BlockPos.ofFloored(start)));
                yield t;
            }
            case HURRIKAN -> {
                Direction ozean = findeOzean(world, spielerPos);
                double w = ozean != null ? Math.atan2(-ozean.getOffsetZ(), -ozean.getOffsetX()) : (perBefehl ? zumSpieler : winkel);
                yield new Hurrikan(world, pos, w);
            }
            case SUPERZELLE -> new Superzelle(world, pos, perBefehl ? zumSpieler : winkel);
            case HAGELSTURM -> new Hagelsturm(world, pos, perBefehl ? zumSpieler : winkel);
            case SCHNEESTURM -> new Schneesturm(world, pos);
            case SANDSTURM -> new Sandsturm(world, pos, perBefehl ? zumSpieler : winkel);
            case WALDBRAND -> {
                BlockPos ort = findeWald(world, spielerPos, random);
                if (ort == null) {
                    if (!perBefehl) yield null;
                    int x = MathHelper.floor(pos.x + rx * 30), z = MathHelper.floor(pos.z + rz * 30);
                    if (!Fx.geladen(world, x, z)) yield null;
                    ort = new BlockPos(x, Fx.bodenY(world, x, z), z);
                }
                yield new Waldbrand(world, ort);
            }
            case TSUNAMI -> {
                Direction ozean = findeOzean(world, spielerPos);
                Direction laufrichtung;
                if (ozean != null) laufrichtung = ozean.getOpposite();
                else if (perBefehl) laufrichtung = (spieler != null ? spieler.getHorizontalFacing()
                        : Direction.Type.HORIZONTAL.random(random)).getOpposite();
                else yield null;
                int boden = Fx.bodenY(world, spielerPos.getX(), spielerPos.getZ());
                int pegel = perBefehl ? Math.max(world.getSeaLevel(), boden - 2) : world.getSeaLevel();
                yield new Tsunami(world, spielerPos, laufrichtung, pegel);
            }
            case STURZFLUT -> {
                BlockPos wasser = findeWasser(world, spielerPos);
                if (wasser != null) yield new Sturzflut(world, wasser, wasser.getY());
                if (!perBefehl) yield null;
                BlockPos tief = tiefsterPunkt(world, spielerPos, 30);
                yield new Sturzflut(world, tief, tief.getY());
            }
            case ERDBEBEN -> {
                int x = spielerPos.getX() + (perBefehl ? 0 : random.nextInt(31) - 15);
                int z = spielerPos.getZ() + (perBefehl ? 0 : random.nextInt(31) - 15);
                if (!Fx.geladen(world, x, z)) yield null;
                yield new Erdbeben(world, new BlockPos(x, Fx.bodenY(world, x, z), z));
            }
            case ERDFALL -> {
                double d = perBefehl ? 16 : 16 + random.nextInt(12);
                int x = MathHelper.floor(pos.x + rx * d), z = MathHelper.floor(pos.z + rz * d);
                if (!Fx.geladen(world, x, z)) yield null;
                yield new Erdfall(world, new BlockPos(x, Fx.grundY(world, x, z), z));
            }
            case BERGSTURZ -> {
                BlockPos hang = findeHang(world, spielerPos, random, perBefehl);
                yield hang == null ? null : new Bergsturz(world, hang);
            }
            case VULKAN -> {
                // so weit weg wie moeglich, aber in geladenen Chunks (kleine Sichtweite auf Servern)
                double d = perBefehl ? 125 : 135 + random.nextInt(20);
                int x = MathHelper.floor(pos.x + rx * d), z = MathHelper.floor(pos.z + rz * d);
                while (d > 70 && !(Fx.geladen(world, x, z) && Fx.geladen(world, x + 60, z + 60) && Fx.geladen(world, x - 60, z - 60))) {
                    d -= 10;
                    x = MathHelper.floor(pos.x + rx * d);
                    z = MathHelper.floor(pos.z + rz * d);
                }
                if (!Fx.geladen(world, x, z)) yield null;
                yield new Vulkan(world, new BlockPos(x, world.getTopY(Heightmap.Type.OCEAN_FLOOR, x, z), z));
            }
            case METEOR -> {
                double d = perBefehl ? 65 : 55 + random.nextInt(40);
                Vec3d ziel = new Vec3d(pos.x + rx * d, pos.y, pos.z + rz * d);
                boolean schauer = "schauer".equals(option) || (option == null && !perBefehl && random.nextInt(3) == 0);
                yield new Meteor(world, ziel, schauer);
            }
        };

        if (k == null) return null;
        AKTIV.add(k);
        if (typ != Typ.METEOR) Fx.warnung(world, pos, 350, typ.warnung, typ.rat);
        return k;
    }

    public static int formAusName(String name) {
        for (int i = 0; i < TornadoEntity.FORM_NAMEN.length; i++) {
            if (TornadoEntity.FORM_NAMEN[i].equalsIgnoreCase(name)) return i;
        }
        return TornadoEntity.KEGEL;
    }

    // ---------------- Gelaende suchen ----------------

    @Nullable
    private static Direction findeOzean(ServerWorld world, BlockPos pos) {
        for (int d = 16; d <= 112; d += 16) {
            for (Direction r : Direction.Type.HORIZONTAL) {
                if (world.getBiome(pos.offset(r, d)).isIn(BiomeTags.IS_OCEAN)) return r;
            }
        }
        return null;
    }

    /** Sucht eine Wasseroberflaeche (Fluss, See) in der Naehe; Rueckgabe: erste Luft ueber dem Wasser. */
    @Nullable
    private static BlockPos findeWasser(ServerWorld world, BlockPos pos) {
        int meer = world.getSeaLevel();
        for (int r = 4; r <= 72; r += 4) {
            for (int i = 0; i < 16; i++) {
                double a = i / 16.0 * Math.PI * 2;
                int x = pos.getX() + (int) (Math.cos(a) * r), z = pos.getZ() + (int) (Math.sin(a) * r);
                if (!Fx.geladen(world, x, z)) continue;
                int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
                BlockPos w = new BlockPos(x, y - 1, z);
                if (world.getBlockState(w).isOf(Blocks.WATER) && y >= meer - 2 && y <= meer + 45
                        && !world.getBiome(w).isIn(BiomeTags.IS_OCEAN)) {
                    return new BlockPos(x, y, z);
                }
            }
        }
        return null;
    }

    private static BlockPos tiefsterPunkt(ServerWorld world, BlockPos pos, int r) {
        BlockPos best = pos;
        int bestY = Integer.MAX_VALUE;
        for (int dx = -r; dx <= r; dx += 3) {
            for (int dz = -r; dz <= r; dz += 3) {
                int x = pos.getX() + dx, z = pos.getZ() + dz;
                if (!Fx.geladen(world, x, z)) continue;
                int y = Fx.grundY(world, x, z);
                if (y < bestY) {
                    bestY = y;
                    best = new BlockPos(x, y, z);
                }
            }
        }
        return best;
    }

    @Nullable
    private static BlockPos findeWald(ServerWorld world, BlockPos pos, Random random) {
        for (int i = 0; i < 120; i++) {
            double a = random.nextDouble() * Math.PI * 2, d = 25 + random.nextDouble() * 45;
            int x = pos.getX() + (int) (Math.cos(a) * d), z = pos.getZ() + (int) (Math.sin(a) * d);
            if (!Fx.geladen(world, x, z)) continue;
            BlockPos p = new BlockPos(x, world.getTopY(Heightmap.Type.WORLD_SURFACE, x, z) - 1, z);
            if (world.getBlockState(p).isIn(BlockTags.LEAVES)) return p;
        }
        return null;
    }

    /** Sucht einen steilen Hang oberhalb des Spielers. */
    @Nullable
    private static BlockPos findeHang(ServerWorld world, BlockPos pos, Random random, boolean perBefehl) {
        BlockPos best = null;
        double bestWert = 0;
        for (int i = 0; i < 260; i++) {
            double a = random.nextDouble() * Math.PI * 2, d = 25 + random.nextDouble() * 70;
            int x = pos.getX() + (int) (Math.cos(a) * d), z = pos.getZ() + (int) (Math.sin(a) * d);
            if (!Fx.geladen(world, x + 4, z + 4) || !Fx.geladen(world, x - 4, z - 4)) continue;
            int y = Fx.grundY(world, x, z);
            int steil = 0;
            for (int[] o : new int[][]{{4, 0}, {-4, 0}, {0, 4}, {0, -4}}) {
                steil = Math.max(steil, y - Fx.grundY(world, x + o[0], z + o[1]));
            }
            double wert = steil * 3 + (y - pos.getY());
            if (steil >= 4 && y > pos.getY() + 10 && wert > bestWert) {
                bestWert = wert;
                best = new BlockPos(x, y, z);
            }
        }
        if (best == null && perBefehl) {
            // kein Hang: der hoechste Punkt in der Naehe
            int bestY = Integer.MIN_VALUE;
            for (int i = 0; i < 200; i++) {
                double a = random.nextDouble() * Math.PI * 2, d = 20 + random.nextDouble() * 60;
                int x = pos.getX() + (int) (Math.cos(a) * d), z = pos.getZ() + (int) (Math.sin(a) * d);
                if (!Fx.geladen(world, x, z)) continue;
                int y = Fx.grundY(world, x, z);
                if (y > bestY && y > pos.getY() + 6) {
                    bestY = y;
                    best = new BlockPos(x, y, z);
                }
            }
        }
        return best;
    }

    // ---------------- Verwaltung ----------------

    public static void stoppeAlle() {
        for (Katastrophe k : new ArrayList<>(AKTIV)) k.stoppen();
        AKTIV.clear();
        WetterManager.alleEntfernen();
    }

    public static int anzahl() {
        return AKTIV.size();
    }

    public static List<Katastrophe> liste() {
        return new ArrayList<>(AKTIV);
    }

    /** Sofort eine zufaellige, passende Katastrophe beim Spieler ausloesen. */
    @Nullable
    public static Katastrophe zufallJetzt(ServerWorld world, ServerPlayerEntity spieler) {
        Typ typ = zufallsTyp(world, spieler, world.getRandom());
        Katastrophe k = starte(world, typ, spieler.getPos(), spieler, false, null);
        return k != null ? k : starte(world, Typ.ERDBEBEN, spieler.getPos(), spieler, false, null);
    }
}
