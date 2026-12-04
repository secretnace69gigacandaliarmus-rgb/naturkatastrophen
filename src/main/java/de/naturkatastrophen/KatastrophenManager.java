package de.naturkatastrophen;

import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.katastrophe.AlienInvasion;
import de.naturkatastrophen.katastrophe.Bergsturz;
import de.naturkatastrophen.katastrophe.Derecho;
import de.naturkatastrophen.katastrophe.Eissturm;
import de.naturkatastrophen.katastrophe.Heuschrecken;
import de.naturkatastrophen.katastrophe.Hitzewelle;
import de.naturkatastrophen.katastrophe.Kugelblitze;
import de.naturkatastrophen.katastrophe.Riesenmeteor;
import de.naturkatastrophen.katastrophe.Saeureregen;
import de.naturkatastrophen.katastrophe.SchwarzesLoch;
import de.naturkatastrophen.katastrophe.Schwerkraft;
import de.naturkatastrophen.katastrophe.Sonnenexplosion;
import de.naturkatastrophen.katastrophe.Sonnensturm;
import de.naturkatastrophen.katastrophe.Spalteneruption;
import de.naturkatastrophen.katastrophe.TornadoAusbruch;
import de.naturkatastrophen.katastrophe.ZombieInvasion;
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
import de.naturkatastrophen.physik.Kraftfelder;
import de.naturkatastrophen.registry.ModEffekte;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.util.Fx;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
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
    private static final int MAX_AKTIV = 24;
    private static final List<Katastrophe> AKTIV = new ArrayList<>();
    /** Geplante naechste Zufallskatastrophe je Welt (fuer die Vorahnung schon im Voraus festgelegt). */
    private static final class Plan {
        int rest = -1;
        @Nullable Typ typ;
        @Nullable Typ letzter;
    }

    private static final Map<RegistryKey<World>, Plan> PLAENE = new HashMap<>();
    private static int takt;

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
        if (++takt % 20 == 0) vorahnungSenden(server);
    }

    /** Fuer Katastrophen, die weitere ausloesen (z. B. Tornado aus einer Superzelle). */
    public static void hinzufuegen(Katastrophe k) {
        if (AKTIV.size() < MAX_AKTIV) AKTIV.add(k);
        else k.stoppen();
    }

    private static boolean laeuftIn(ServerWorld world) {
        for (Katastrophe k : AKTIV) if (k.getWorld() == world && !k.istBeendet()) return true;
        return false;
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
        Plan plan = PLAENE.computeIfAbsent(world.getRegistryKey(), k -> new Plan());
        // die erste Katastrophe kommt nach 1 bis 2 Minuten
        if (plan.rest < 0) plan.rest = 1200 + random.nextInt(1200);
        if (plan.rest > intervall * 2) plan.rest = intervall;
        if (plan.typ == null) plan.typ = zufallsTyp(world, spieler.get(random.nextInt(spieler.size())), random, plan.letzter);
        // nie zwei zufaellige Katastrophen gleichzeitig: der Countdown laeuft erst weiter, wenn alles vorbei ist
        if (laeuftIn(world)) return;
        if (--plan.rest > 0) return;

        ServerPlayerEntity ziel = spieler.get(random.nextInt(spieler.size()));
        Katastrophe k = starte(world, plan.typ, ziel.getPos(), ziel, false, null);
        for (int versuch = 0; k == null && versuch < 4; versuch++) {
            k = starte(world, zufallsTyp(world, ziel, random, plan.letzter), ziel.getPos(), ziel, false, null);
        }
        if (k == null) k = starte(world, Typ.ERDBEBEN, ziel.getPos(), ziel, false, null);
        plan.letzter = k != null ? k.getTyp() : plan.typ;
        plan.typ = null;
        plan.rest = (int) (intervall * (0.85 + random.nextDouble() * 0.3));
    }

    /** Schickt Spielern mit Vorahnung, was als naechstes kommt. */
    private static void vorahnungSenden(MinecraftServer server) {
        for (ServerWorld world : server.getWorlds()) {
            Plan plan = PLAENE.get(world.getRegistryKey());
            boolean aktiv = world.getGameRules().getBoolean(ModRegeln.AKTIV);
            for (ServerPlayerEntity sp : world.getPlayers()) {
                if (!sp.hasStatusEffect(ModEffekte.VORAHNUNG) || !ServerPlayNetworking.canSend(sp, ModNetz.VORAHNUNG)) continue;
                PacketByteBuf buf = PacketByteBufs.create();
                buf.writeInt(aktiv && plan != null && plan.typ != null ? plan.typ.ordinal() : -1);
                buf.writeInt(plan != null ? Math.max(0, plan.rest) : 0);
                buf.writeBoolean(laeuftIn(world));
                ServerPlayNetworking.send(sp, ModNetz.VORAHNUNG, buf);
            }
        }
    }

    /** Vision beim Essen des Nutellabrots: grosser Titel mit der naechsten Katastrophe. */
    public static void visionZeigen(ServerPlayerEntity sp) {
        ServerWorld world = sp.getServerWorld();
        Plan plan = PLAENE.get(world.getRegistryKey());
        String unter;
        if (!world.getGameRules().getBoolean(ModRegeln.AKTIV)) {
            unter = "Zufällige Katastrophen sind ausgeschaltet";
        } else if (plan == null || plan.typ == null) {
            unter = "Die Zukunft ist noch ungewiss ...";
        } else {
            int sek = Math.max(0, plan.rest) / 20;
            String zeit = String.format("%d:%02d", sek / 60, sek % 60);
            unter = plan.typ.anzeigename + (laeuftIn(world) ? " – nach der laufenden Katastrophe + " : " in ") + zeit;
        }
        sp.networkHandler.sendPacket(new TitleFadeS2CPacket(10, 60, 20));
        sp.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal(unter).formatted(Formatting.GOLD)));
        sp.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("\u2728 VISION \u2728").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD)));
    }

    /** Waehlt eine Katastrophe, die zur Umgebung passt (Wueste: Sandsturm, Schnee: Blizzard, Kueste: Tsunami ...). */
    private static Typ zufallsTyp(ServerWorld world, ServerPlayerEntity sp, Random random, @Nullable Typ letzter) {
        BlockPos p = sp.getBlockPos();
        RegistryEntry<Biome> biom = world.getBiome(p);
        boolean kalt = biom.value().getTemperature() < 0.15f;
        boolean wueste = biom.matchesKey(BiomeKeys.DESERT) || biom.isIn(BiomeTags.IS_BADLANDS);
        boolean savanne = biom.isIn(BiomeTags.IS_SAVANNA);
        boolean wald = biom.isIn(BiomeTags.IS_FOREST) || biom.isIn(BiomeTags.IS_TAIGA) || biom.isIn(BiomeTags.IS_JUNGLE) || savanne;
        boolean berg = biom.isIn(BiomeTags.IS_MOUNTAIN) || biom.isIn(BiomeTags.IS_HILL) || p.getY() > 105;
        boolean ebene = biom.matchesKey(BiomeKeys.PLAINS) || biom.matchesKey(BiomeKeys.SUNFLOWER_PLAINS) || savanne;
        boolean meer = findeOzean(world, p) != null;
        boolean fluss = findeWasser(world, p) != null;

        Map<Typ, Integer> g = new EnumMap<>(Typ.class);
        g.put(Typ.TORNADO, kalt ? 3 : 10 + (ebene ? 8 : 0));
        g.put(Typ.FEUERWIRBEL, kalt ? 0 : 2 + (wald ? 2 : 0));
        g.put(Typ.HURRIKAN, meer && !kalt ? 10 : 1);
        g.put(Typ.SUPERZELLE, kalt ? 2 : 8 + (ebene ? 4 : 0));
        g.put(Typ.HAGELSTURM, kalt ? 3 : 6);
        g.put(Typ.SCHNEESTURM, kalt ? 20 : 2);
        g.put(Typ.SANDSTURM, wueste ? 22 : 1);
        g.put(Typ.WALDBRAND, wald && !kalt ? 12 : (wueste || kalt ? 0 : 2));
        g.put(Typ.TSUNAMI, meer ? 10 : 0);
        g.put(Typ.STURZFLUT, fluss ? 10 : (wueste ? 3 : 1));
        g.put(Typ.ERDBEBEN, 8);
        g.put(Typ.ERDFALL, 5);
        g.put(Typ.BERGSTURZ, berg ? 14 : 1);
        g.put(Typ.VULKAN, 5);
        g.put(Typ.METEOR, 6);
        g.put(Typ.RIESENMETEOR, 3);
        g.put(Typ.SONNENEXPLOSION, 2);
        g.put(Typ.ALIENS, 6);
        g.put(Typ.ZOMBIES, 7);
        g.put(Typ.SCHWARZES_LOCH, 4);
        g.put(Typ.SONNENSTURM, 5);
        g.put(Typ.SAEUREREGEN, 6);
        g.put(Typ.EISSTURM, kalt ? 12 : 3);
        g.put(Typ.HEUSCHRECKEN, kalt ? 0 : 5 + (ebene ? 5 : 0));
        g.put(Typ.HITZEWELLE, kalt ? 0 : (wueste || savanne ? 12 : 4));
        g.put(Typ.SPALTENERUPTION, 4);
        g.put(Typ.KUGELBLITZE, 5);
        g.put(Typ.SCHWERKRAFT, 4);
        g.put(Typ.TORNADO_AUSBRUCH, kalt ? 0 : (ebene ? 6 : 2));
        g.put(Typ.DERECHO, kalt ? 1 : 5 + (wald || ebene ? 3 : 0));
        // nicht zweimal hintereinander dasselbe
        if (letzter != null && g.get(letzter) != null) g.put(letzter, g.get(letzter) / 5);

        int summe = 0;
        for (int w : g.values()) summe += w;
        int r = random.nextInt(Math.max(1, summe));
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
                float groesse = switch (form) {
                    case TornadoEntity.KEIL -> 1.3f + random.nextFloat() * 0.6f;
                    case TornadoEntity.MEHRFACH -> 1.1f + random.nextFloat() * 0.4f;
                    case TornadoEntity.SEIL -> 0.9f + random.nextFloat() * 0.3f;
                    default -> 0.95f + random.nextFloat() * 0.4f;
                };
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
            case RIESENMETEOR -> {
                double d = perBefehl ? 170 : 170 + random.nextInt(50);
                int x = MathHelper.floor(pos.x + rx * d), z = MathHelper.floor(pos.z + rz * d);
                while (d > 90 && !(Fx.geladen(world, x, z) && Fx.geladen(world, x + 50, z + 50) && Fx.geladen(world, x - 50, z - 50))) {
                    d -= 10;
                    x = MathHelper.floor(pos.x + rx * d);
                    z = MathHelper.floor(pos.z + rz * d);
                }
                if (!Fx.geladen(world, x, z)) yield null;
                yield new Riesenmeteor(world, new Vec3d(x + 0.5, Fx.grundY(world, x, z), z + 0.5), pos);
            }
            case SONNENEXPLOSION -> new Sonnenexplosion(world, pos);
            case ALIENS -> new AlienInvasion(world, pos, winkel);
            case ZOMBIES -> new ZombieInvasion(world, pos);
            case SCHWARZES_LOCH -> {
                double d = perBefehl ? 45 : 45 + random.nextInt(20);
                int x = MathHelper.floor(pos.x + rx * d), z = MathHelper.floor(pos.z + rz * d);
                if (!Fx.geladen(world, x, z)) yield null;
                yield new SchwarzesLoch(world, new Vec3d(x + 0.5, Fx.grundY(world, x, z) + 14, z + 0.5));
            }
            case SONNENSTURM -> new Sonnensturm(world, pos);
            case SAEUREREGEN -> new Saeureregen(world, pos, perBefehl ? zumSpieler : winkel);
            case EISSTURM -> new Eissturm(world, pos);
            case HEUSCHRECKEN -> new Heuschrecken(world, pos, winkel);
            case HITZEWELLE -> new Hitzewelle(world, pos);
            case SPALTENERUPTION -> {
                // moeglichst auf festem Land aufreissen, nicht mitten in einem See
                BlockPos ort = null;
                for (int versuch = 0; versuch < 16 && ort == null; versuch++) {
                    double d = (perBefehl ? 45 : 45 + random.nextInt(20)) + versuch * 4;
                    double w = Math.atan2(rz, rx) + (versuch == 0 ? 0 : random.nextGaussian() * 0.9);
                    int x = MathHelper.floor(pos.x + Math.cos(w) * d), z = MathHelper.floor(pos.z + Math.sin(w) * d);
                    if (!Fx.geladen(world, x + 40, z + 40) || !Fx.geladen(world, x - 40, z - 40)) continue;
                    BlockPos kandidat = new BlockPos(x, Fx.grundY(world, x, z), z);
                    int trocken = 0;
                    for (int i = -3; i <= 3; i++) {
                        int qx = MathHelper.floor(x + Math.cos(winkel + Math.PI / 2) * i * 6), qz = MathHelper.floor(z + Math.sin(winkel + Math.PI / 2) * i * 6);
                        if (world.getFluidState(new BlockPos(qx, Fx.grundY(world, qx, qz), qz)).isEmpty()
                                && world.getFluidState(new BlockPos(qx, Fx.grundY(world, qx, qz) + 1, qz)).isEmpty()) trocken++;
                    }
                    if (trocken >= 6 || versuch == 15) ort = kandidat;
                }
                yield ort == null ? null : new Spalteneruption(world, ort, winkel + Math.PI / 2);
            }
            case KUGELBLITZE -> new Kugelblitze(world, pos);
            case SCHWERKRAFT -> {
                double d = perBefehl ? 28 : 25 + random.nextInt(12);
                int x = MathHelper.floor(pos.x + rx * d), z = MathHelper.floor(pos.z + rz * d);
                if (!Fx.geladen(world, x, z)) yield null;
                yield new Schwerkraft(world, new BlockPos(x, Fx.grundY(world, x, z), z));
            }
            case TORNADO_AUSBRUCH -> new TornadoAusbruch(world, pos, perBefehl ? zumSpieler : winkel);
            case DERECHO -> new Derecho(world, pos, perBefehl ? zumSpieler : winkel);
        };

        if (k == null) return null;
        AKTIV.add(k);
        if (!k.warntSelbst()) Fx.warnung(world, pos, 400, k.warnTitel(), typ.rat);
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
        Kraftfelder.alleEntfernen();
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
        Typ typ = zufallsTyp(world, spieler, world.getRandom(), null);
        Katastrophe k = starte(world, typ, spieler.getPos(), spieler, false, null);
        return k != null ? k : starte(world, Typ.ERDBEBEN, spieler.getPos(), spieler, false, null);
    }
}
