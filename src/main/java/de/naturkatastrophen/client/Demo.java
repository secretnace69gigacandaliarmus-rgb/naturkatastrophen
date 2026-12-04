package de.naturkatastrophen.client;

import de.naturkatastrophen.KatastrophenManager;
import de.naturkatastrophen.ModRegeln;
import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.katastrophe.Katastrophe;
import de.naturkatastrophen.katastrophe.Meteor;
import de.naturkatastrophen.katastrophe.Tornado;
import de.naturkatastrophen.katastrophe.Typ;
import de.naturkatastrophen.util.Fx;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.registry.tag.StructureTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;

/**
 * Automatische Vorfuehrung fuer GitHub (nur mit -Dnaturkatastrophen.demo=...):
 * sucht passendes Gelaende, loest die Katastrophen aus, laesst die Kamera folgen und macht Screenshots.
 */
public final class Demo {
    private interface Schritt {
        /** @return true, wenn der Schritt fertig ist */
        boolean tick(MinecraftClient client, MinecraftServer server, int t);
    }

    private static final List<RegistryKey<Biome>> OFFEN = List.of(BiomeKeys.PLAINS, BiomeKeys.SUNFLOWER_PLAINS);
    private static final List<RegistryKey<Biome>> BERGE = List.of(BiomeKeys.JAGGED_PEAKS, BiomeKeys.STONY_PEAKS,
            BiomeKeys.FROZEN_PEAKS, BiomeKeys.SNOWY_SLOPES, BiomeKeys.GROVE, BiomeKeys.WINDSWEPT_HILLS,
            BiomeKeys.WINDSWEPT_GRAVELLY_HILLS);
    private static final List<RegistryKey<Biome>> KUESTENLAND = List.of(BiomeKeys.PLAINS, BiomeKeys.SUNFLOWER_PLAINS,
            BiomeKeys.BEACH, BiomeKeys.SNOWY_BEACH, BiomeKeys.SNOWY_PLAINS, BiomeKeys.DESERT, BiomeKeys.SAVANNA);
    private static final List<RegistryKey<Biome>> WUESTE = List.of(BiomeKeys.DESERT, BiomeKeys.BADLANDS);
    private static final List<RegistryKey<Biome>> KALT = List.of(BiomeKeys.SNOWY_PLAINS, BiomeKeys.ICE_SPIKES);

    private static final List<Schritt> SCHRITTE = new ArrayList<>();
    private static int index;
    private static int schrittZeit;
    private static int warten;

    private static BlockPos basis = BlockPos.ORIGIN;
    private static Vec3d letztesZiel = Vec3d.ZERO;
    private static Typ letzterTyp = Typ.TORNADO;
    private static Direction meer = Direction.EAST;
    private static int versatz;

    private Demo() {}

    public static void init() {
        String wunsch = System.getProperty("naturkatastrophen.demo");
        if (wunsch == null) return;
        Naturkatastrophen.LOGGER.info("DEMO aktiviert: {}", wunsch);
        for (String s : wunsch.split(",")) {
            versatz += 700;
            switch (s.trim()) {
                case "tornado" -> tornado("kegel", false);
                case "keil" -> tornado("keil", true);
                case "seil" -> tornado("seil", false);
                case "mehrfach" -> tornado("mehrfach", false);
                case "wasserhose" -> wasserhose();
                case "feuerwirbel" -> feuerwirbel();
                case "hurrikan" -> hurrikan();
                case "superzelle" -> superzelle();
                case "hagelsturm" -> hagelsturm();
                case "schneesturm" -> schneesturm();
                case "sandsturm" -> sandsturm();
                case "waldbrand" -> waldbrand();
                case "tsunami" -> tsunami();
                case "sturzflut" -> sturzflut();
                case "erdbeben" -> erdbeben();
                case "erdfall" -> erdfall();
                case "bergsturz" -> bergsturz();
                case "vulkan" -> vulkan();
                case "meteor" -> meteor();
                case "riesenmeteor" -> riesenmeteor();
                case "sonnenexplosion" -> sonnenexplosion();
                case "aliens" -> aliens();
                case "zombies" -> zombies();
                case "schwarzesloch" -> schwarzesLoch();
                case "sonnensturm" -> sonnensturm();
                case "saeureregen" -> saeureregen();
                case "eissturm" -> eissturm();
                case "heuschrecken" -> heuschrecken();
                case "hitzewelle" -> hitzewelle();
                case "spalteneruption" -> spalteneruption();
                case "kugelblitze" -> kugelblitze();
                case "schwerkraft" -> schwerkraft();
                case "tornadoausbruch" -> tornadoAusbruch();
                case "derecho" -> derecho();
                case "nutella" -> nutella();
                default -> { }
            }
        }
        SCHRITTE.add((c, s, t) -> {
            Naturkatastrophen.LOGGER.info("DEMO fertig");
            c.scheduleStop();
            return true;
        });
        ClientTickEvents.END_CLIENT_TICK.register(Demo::tick);
    }

    private static void tick(MinecraftClient client) {
        MinecraftServer server = client.getServer();
        if (client.world == null || client.player == null || server == null) return;
        if (warten < 120) {
            warten++;
            if (warten == 120) server.execute(() -> vorbereiten(server));
            return;
        }
        if (index >= SCHRITTE.size()) return;
        if (SCHRITTE.get(index).tick(client, server, schrittZeit++)) {
            index++;
            schrittZeit = 0;
        }
    }

    private static void vorbereiten(MinecraftServer server) {
        ServerWorld w = server.getOverworld();
        w.getGameRules().get(GameRules.DO_DAYLIGHT_CYCLE).set(false, server);
        w.getGameRules().get(GameRules.DO_WEATHER_CYCLE).set(false, server);
        w.getGameRules().get(GameRules.DO_MOB_SPAWNING).set(false, server);
        w.getGameRules().get(ModRegeln.AKTIV).set(false, server);
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) p.changeGameMode(GameMode.SPECTATOR);
    }

    // ------------------------------------------------------------ Bausteine

    private static ServerPlayerEntity spieler(MinecraftServer server) {
        return server.getPlayerManager().getPlayerList().get(0);
    }

    private static Predicate<RegistryEntry<Biome>> eines(List<RegistryKey<Biome>> keys) {
        return b -> {
            for (RegistryKey<Biome> k : keys) if (b.matchesKey(k)) return true;
            return false;
        };
    }

    private static void neueSzene(ServerWorld w, long uhrzeit) {
        KatastrophenManager.stoppeAlle();
        w.setTimeOfDay(uhrzeit);
        w.setWeather(24000, 0, false, false);
    }

    /** Sucht Gelaende, auf das {@code passt} in einem Umkreis von {@code umkreis} zutrifft, und fliegt hoch darueber. */
    private static void anreise(String was, Predicate<RegistryEntry<Biome>> passt, int umkreis, long uhrzeit, int flughoehe) {
        final int dx = versatz, dz = versatz / 2;
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    neueSzene(w, uhrzeit);
                    BlockPos start = w.getSpawnPos().add(dx, 0, dz).withY(70);
                    BlockPos gefunden = null;
                    suche:
                    for (int r = 0; r <= 4000; r += 48) {
                        int schritte = Math.max(1, r / 24);
                        for (int i = 0; i < schritte; i++) {
                            double a = i / (double) schritte * Math.PI * 2;
                            BlockPos p = start.add((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r));
                            if (passt.test(w.getBiome(p)) && passt.test(w.getBiome(p.add(umkreis, 0, 0)))
                                    && passt.test(w.getBiome(p.add(-umkreis, 0, 0))) && passt.test(w.getBiome(p.add(0, 0, umkreis)))
                                    && passt.test(w.getBiome(p.add(0, 0, -umkreis)))) {
                                gefunden = p;
                                break suche;
                            }
                        }
                    }
                    if (gefunden == null) gefunden = start;
                    basis = gefunden;
                    Naturkatastrophen.LOGGER.info("DEMO {}: Gelaende bei {} ({})", was, basis,
                            w.getBiome(basis).getKey().map(k -> k.getValue().toString()).orElse("?"));
                    spieler(s).teleport(w, basis.getX() + 0.5, flughoehe, basis.getZ() + 0.5, -90f, 70f);
                });
            }
            return t > 450;
        });
        bodenFinden();
    }

    private static void anreise(String was, List<RegistryKey<Biome>> biome, int umkreis) {
        anreise(was, eines(biome), umkreis, 6000, 190);
    }

    /** Sucht ein Dorf (fuer Erdbeben und Keiltornado), sonst offenes Gelaende. */
    private static void dorf(String was) {
        final int dx = versatz, dz = -versatz / 2;
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    neueSzene(w, 6000);
                    BlockPos start = w.getSpawnPos().add(dx, 0, dz);
                    BlockPos d = w.locateStructure(StructureTags.VILLAGE, start, 60, false);
                    basis = d != null ? d : start;
                    Naturkatastrophen.LOGGER.info("DEMO {}: Dorf bei {}", was, d);
                    spieler(s).teleport(w, basis.getX() + 0.5, 190, basis.getZ() + 0.5, -90f, 70f);
                });
            }
            return t > 450;
        });
        bodenFinden();
    }

    private static void bodenFinden() {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    basis = basis.withY(Math.max(w.getSeaLevel(), Fx.bodenY(w, basis.getX(), basis.getZ())));
                });
            }
            return t > 2;
        });
    }

    /** Kueste suchen: Land, das in einer Richtung an den Ozean grenzt. */
    private static void kueste(String was) {
        final int dx = versatz, dz = versatz;
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    neueSzene(w, 6000);
                    BlockPos start = w.getSpawnPos().add(dx, 0, dz);
                    BlockPos gefunden = null;
                    suche:
                    for (int r = 0; r <= 4000; r += 100) {
                        int n = Math.max(1, r / 60);
                        for (int i = 0; i < n; i++) {
                            double a = i / (double) n * Math.PI * 2;
                            BlockPos p = start.add((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)).withY(64);
                            if (!eines(KUESTENLAND).test(w.getBiome(p))) continue;
                            for (Direction d : Direction.Type.HORIZONTAL) {
                                if (w.getBiome(p.offset(d, 30)).isIn(BiomeTags.IS_OCEAN)
                                        && w.getBiome(p.offset(d, 80)).isIn(BiomeTags.IS_OCEAN)
                                        && w.getBiome(p.offset(d, 140)).isIn(BiomeTags.IS_OCEAN)
                                        && !w.getBiome(p.offset(d.getOpposite(), 40)).isIn(BiomeTags.IS_OCEAN)
                                        && eines(KUESTENLAND).test(w.getBiome(p.offset(d.getOpposite(), 35)))
                                        && eines(KUESTENLAND).test(w.getBiome(p.offset(d.getOpposite(), 30).offset(d.rotateYCounterclockwise(), 30)))) {
                                    gefunden = p;
                                    meer = d;
                                    break suche;
                                }
                            }
                        }
                    }
                    if (gefunden == null) gefunden = start;
                    basis = gefunden;
                    Naturkatastrophen.LOGGER.info("DEMO {}: Kueste bei {} Meer {}", was, basis, meer);
                    spieler(s).teleport(w, basis.getX() + 0.5, 190, basis.getZ() + 0.5, yaw(meer), 70f);
                });
            }
            return t > 450;
        });
        bodenFinden();
    }

    private static float yaw(Direction d) {
        return (float) Math.toDegrees(Math.atan2(-d.getOffsetX(), d.getOffsetZ()));
    }

    /** Spieler steht auf der Basis, schaut in Richtung blickYaw und startet die Katastrophe. */
    private static void starten(Typ typ, String option, float blickYaw) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    ServerPlayerEntity p = spieler(s);
                    p.teleport(w, basis.getX() + 0.5, basis.getY() + 2, basis.getZ() + 0.5, blickYaw, 0f);
                    letzterTyp = typ;
                    Katastrophe k = KatastrophenManager.starte(w, typ, p.getPos(), p, true, option);
                    if (k != null) letztesZiel = k.getPosition();
                    // die Kamera ist der Spieler: der Tornado soll ihr nicht hinterherjagen
                    for (Katastrophe a : KatastrophenManager.liste()) if (a instanceof Tornado tor) tor.zielLoeschen();
                    Naturkatastrophen.LOGGER.info("DEMO {} gestartet bei {}", typ, k != null ? k.getPosition() : "nein");
                });
            }
            return t > 2;
        });
    }

    private static void starten(Typ typ) {
        starten(typ, null, -90f);
    }

    private static Vec3d ziel() {
        for (Katastrophe k : KatastrophenManager.liste()) {
            if (k.getTyp() == letzterTyp) return letztesZiel = k.getPosition();
        }
        List<Katastrophe> aktiv = KatastrophenManager.liste();
        if (!aktiv.isEmpty()) letztesZiel = aktiv.get(0).getPosition();
        return letztesZiel;
    }

    /**
     * Kamera auf die Katastrophe richten: aus Richtung winkel (Grad, 0 = Osten, 90 = Sueden),
     * im Abstand abstand, hoehe ueber dem Gelaende, Blick auf zielHoehe ueber der Katastrophe.
     */
    private static void kamera(double abstand, double hoehe, double winkel, double zielHoehe) {
        kamera(abstand, hoehe, winkel, zielHoehe, 100); // Chunks am neuen Kamerastandort fertig zeichnen lassen
    }

    private static void kamera(double abstand, double hoehe, double winkel, double zielHoehe, int wartezeit) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    Vec3d z = ziel();
                    double a = Math.toRadians(winkel);
                    double ax = z.x + Math.cos(a) * abstand, az = z.z + Math.sin(a) * abstand;
                    BlockPos ap = BlockPos.ofFloored(ax, 0, az);
                    int boden = w.getTopY(Heightmap.Type.MOTION_BLOCKING, ap.getX(), ap.getZ());
                    Vec3d auge = new Vec3d(ax, freieHoehe(w, ap, Math.max(boden, z.y) + hoehe), az);
                    double zy = Math.max(z.y, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, MathHelper.floor(z.x), MathHelper.floor(z.z)));
                    schauen(s, auge, new Vec3d(z.x, zy + zielHoehe, z.z));
                });
            }
            return t > wartezeit;
        });
    }

    /** Kamera am Standort des Spielers (Basis), Blick zur Katastrophe, um yawVersatz gedreht. */
    private static void standort(double hoehe, float yawVersatz, float pitch) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    Vec3d z = ziel();
                    Vec3d auge = new Vec3d(basis.getX() + 0.5, freieHoehe(s.getOverworld(), basis, basis.getY() + hoehe), basis.getZ() + 0.5);
                    Vec3d d = z.subtract(auge);
                    float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)) + yawVersatz;
                    float p = Float.isNaN(pitch) ? (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))) : pitch;
                    spieler(s).teleport(s.getOverworld(), auge.x, auge.y, auge.z, yaw, p);
                });
            }
            return t > 15;
        });
    }

    /** Hoehe ueber allen Baumkronen in der Naehe (damit die Kamera nicht in Blaettern steckt). */
    private static double freieHoehe(ServerWorld w, BlockPos p, double wunsch) {
        int top = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) top = Math.max(top, w.getTopY(Heightmap.Type.MOTION_BLOCKING, p.getX() + dx, p.getZ() + dz));
        }
        return Math.max(wunsch, top + 1.6);
    }

    /** Kamera zwischen Katastrophe und Basis (z. B. Hurrikan): abstand vom Zentrum in Richtung Basis. */
    private static void kameraZurBasis(double abstand, double hoehe, float yawVersatz, double zielHoehe) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    Vec3d z = ziel();
                    double a = Math.atan2(basis.getZ() - z.z, basis.getX() - z.x) + Math.toRadians(yawVersatz);
                    double ax = z.x + Math.cos(a) * abstand, az = z.z + Math.sin(a) * abstand;
                    int boden = Math.max(w.getSeaLevel(), w.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(ax), MathHelper.floor(az)));
                    schauen(s, new Vec3d(ax, boden + hoehe, az), new Vec3d(z.x, w.getSeaLevel() + zielHoehe, z.z));
                });
            }
            return t > 100;
        });
    }

    /** Kamera bleibt stehen und richtet sich auf die Katastrophe aus (z. B. den fliegenden Meteor). */
    private static void blickAufZiel(double hoeher) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> {
                ServerPlayerEntity p = spieler(s);
                schauen(s, p.getPos(), ziel().add(0, hoeher, 0));
            });
            return t > 3;
        });
    }

    private static void schauen(MinecraftServer s, Vec3d auge, Vec3d blick) {
        Vec3d d = blick.subtract(auge);
        float yaw = (float) (Math.toDegrees(Math.atan2(-d.x, d.z)));
        float pitch = (float) (-Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
        spieler(s).teleport(s.getOverworld(), auge.x, auge.y, auge.z, yaw, pitch);
    }

    private static void warte(int ticks) {
        SCHRITTE.add((c, s, t) -> t >= ticks);
    }

    private static void foto(String name) {
        foto(name, false);
    }

    /** Screenshot; mit hud = true sieht man auch die Warnung (Titel). */
    private static void foto(String name, boolean hud) {
        SCHRITTE.add((c, s, t) -> {
            c.options.hudHidden = !hud;
            if (t < 6) return false; // ein paar Frames nach dem Kamerawechsel
            ScreenshotRecorder.saveScreenshot(c.runDirectory, name + ".png", c.getFramebuffer(), text -> {});
            Naturkatastrophen.LOGGER.info("DEMO Screenshot {}", name);
            c.options.hudHidden = true;
            return true;
        });
    }

    // ------------------------------------------------------------ Szenarien

    private static void tornado(String form, boolean imDorf) {
        if (imDorf) dorf("tornado_" + form);
        else anreise("tornado_" + form, OFFEN, 60);
        starten(Typ.TORNADO, form, -90f);
        // grosse Formen aus groesserem Abstand zeigen
        double f = form.equals("keil") ? 1.8 : form.equals("mehrfach") ? 1.4 : 1.0;
        foto("tornado_" + form + "_0_warnung", true);
        warte(120);
        kamera(80 * f, 8, 110, 24 * f);
        foto("tornado_" + form + "_1_wolke");
        warte(240);
        kamera(70 * f, 6, 115, 22 * f);
        foto("tornado_" + form + "_2_entstehung");
        warte(240);
        kamera(65 * f, 5, 125, 22 * f);
        foto("tornado_" + form + "_3_reif");
        warte(120);
        kamera(42 * f, 4, 155, 18 * f);
        foto("tornado_" + form + "_4_nah");
        warte(100);
        kamera(120 * f, 18, 80, 28 * f);
        foto("tornado_" + form + "_5_weit");
    }

    private static void wasserhose() {
        kueste("wasserhose");
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> {
                ServerWorld w = s.getOverworld();
                ServerPlayerEntity p = spieler(s);
                p.teleport(w, basis.getX() + 0.5, basis.getY() + 2, basis.getZ() + 0.5, yaw(meer), 0f);
                letzterTyp = Typ.TORNADO;
                Katastrophe k = KatastrophenManager.starte(w, Typ.TORNADO, p.getPos().add(meer.getOffsetX() * 40, 0, meer.getOffsetZ() * 40),
                        p, true, "wasserhose");
                if (k instanceof Tornado tor) tor.zielLoeschen();
                if (k != null) letztesZiel = k.getPosition();
                Naturkatastrophen.LOGGER.info("DEMO WASSERHOSE gestartet bei {}", k != null ? k.getPosition() : "nein");
            });
            return t > 2;
        });
        warte(400);
        kamera(60, 4, 100, 22);
        foto("wasserhose_1");
        warte(250);
        kamera(45, 3, 140, 18);
        foto("wasserhose_2_nah");
        warte(200);
        kamera(90, 12, 60, 24);
        foto("wasserhose_3_weit");
    }

    private static void feuerwirbel() {
        anreise("feuerwirbel", b -> b.isIn(BiomeTags.IS_FOREST), 50, 6000, 190);
        starten(Typ.FEUERWIRBEL);
        warte(300);
        kamera(55, 6, 110, 16);
        foto("feuerwirbel_1");
        warte(300);
        kamera(45, 5, 140, 16);
        foto("feuerwirbel_2");
        warte(400);
        kamera(70, 14, 80, 10);
        foto("feuerwirbel_3_brand");
        // dasselbe bei Nacht
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> s.getOverworld().setTimeOfDay(17000));
            return t > 5;
        });
        kamera(55, 6, 120, 16);
        foto("feuerwirbel_4_nacht");
    }

    private static void hurrikan() {
        kueste("hurrikan");
        starten(Typ.HURRIKAN, null, 0f);
        foto("hurrikan_0_warnung", true);
        warte(450);
        standort(3, 0, -5);
        foto("hurrikan_1_aussenband");
        standort(3, 70, 0);
        foto("hurrikan_2_kueste");
        kameraZurBasis(120, 4, 0, 6);
        foto("hurrikan_3_regenband");
        kameraZurBasis(64, 3, 0, 6);
        foto("hurrikan_4_augenwand");
        kameraZurBasis(64, 3, 70, 6);
        foto("hurrikan_5_augenwand_seite");
        kameraZurBasis(6, 3, 0, 14);
        foto("hurrikan_6_im_auge");
    }

    private static void superzelle() {
        anreise("superzelle", OFFEN, 80);
        starten(Typ.SUPERZELLE);
        foto("superzelle_0_warnung", true);
        warte(300);
        standort(3, 0, -12);
        foto("superzelle_1_anzug");
        warte(400);
        standort(3, 0, -22);
        foto("superzelle_2_wolkenbasis");
        warte(300);
        standort(3, 40, -4);
        foto("superzelle_3_regen");
        warte(450);
        standort(25, 0, 8);
        foto("superzelle_4_weit");
        warte(300);
        standort(3, 0, -10);
        foto("superzelle_5_spaet");
    }

    private static void hagelsturm() {
        dorf("hagelsturm");
        starten(Typ.HAGELSTURM);
        warte(420);
        standort(2, 0, 10);
        foto("hagel_1");
        warte(200);
        standort(4, 90, 25);
        foto("hagel_2_boden");
        warte(300);
        standort(2, 180, 0);
        foto("hagel_3");
    }

    private static void schneesturm() {
        anreise("schneesturm", KALT, 60);
        starten(Typ.SCHNEESTURM);
        warte(200);
        standort(2, 0, 0);
        foto("blizzard_1_anfang");
        warte(400);
        standort(2, 60, 5);
        foto("blizzard_2_whiteout");
        warte(500);
        standort(12, 0, 20);
        foto("blizzard_3_verweht");
    }

    private static void sandsturm() {
        anreise("sandsturm", WUESTE, 90);
        starten(Typ.SANDSTURM);
        foto("sandsturm_0_warnung", true);
        warte(60);
        standort(4, 0, -4);
        foto("sandsturm_1_wand");
        warte(110);
        standort(4, 0, -6);
        foto("sandsturm_2_naeher");
        warte(130);
        standort(4, 0, -4);
        foto("sandsturm_3_davor");
        warte(160);
        standort(3, 30, 0);
        foto("sandsturm_4_drin");
        warte(400);
        standort(10, 0, 25);
        foto("sandsturm_5_duenen");
    }

    private static void waldbrand() {
        anreise("waldbrand", b -> b.isIn(BiomeTags.IS_FOREST), 50, 6000, 190);
        starten(Typ.WALDBRAND);
        warte(300);
        kamera(45, 12, 200, 4);
        foto("waldbrand_1");
        warte(500);
        kamera(60, 20, 220, 4);
        foto("waldbrand_2_front");
        warte(600);
        kamera(75, 35, 190, 0);
        foto("waldbrand_3_weit");
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> s.getOverworld().setTimeOfDay(17500));
            return t > 5;
        });
        kamera(60, 18, 160, 4);
        foto("waldbrand_4_nacht");
        warte(900);
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> s.getOverworld().setTimeOfDay(6000));
            return t > 5;
        });
        kamera(30, 14, 200, 0);
        foto("waldbrand_5_asche");
    }

    private static void tsunami() {
        kueste("tsunami");
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    ServerPlayerEntity p = spieler(s);
                    p.teleport(w, basis.getX() + 0.5, basis.getY() + 1, basis.getZ() + 0.5, yaw(meer), 0f);
                    letzterTyp = Typ.TSUNAMI;
                    Katastrophe k = KatastrophenManager.starte(w, Typ.TSUNAMI, p.getPos(), p, true, null);
                    Naturkatastrophen.LOGGER.info("DEMO TSUNAMI gestartet: {}", k != null ? k.getPosition() : "nein");
                    Vec3d seite = new Vec3d(meer.getOffsetZ(), 0, -meer.getOffsetX());
                    Vec3d aufsMeer = new Vec3d(meer.getOffsetX(), 0, meer.getOffsetZ());
                    Vec3d auge = Vec3d.ofCenter(basis).subtract(aufsMeer.multiply(30)).add(seite.multiply(28));
                    int boden = w.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(auge.x), MathHelper.floor(auge.z));
                    auge = new Vec3d(auge.x, freieHoehe(w, BlockPos.ofFloored(auge), Math.max(boden, basis.getY()) + 14), auge.z);
                    Vec3d blick = Vec3d.ofCenter(basis).add(aufsMeer.multiply(35)).add(0, 4, 0);
                    schauen(s, auge, blick);
                });
            }
            return t > 2;
        });
        foto("tsunami_0_warnung", true);
        warte(70);
        foto("tsunami_1_see");
        warte(60);
        foto("tsunami_2");
        warte(50);
        foto("tsunami_3_kueste");
        warte(50);
        foto("tsunami_4_land");
        warte(60);
        foto("tsunami_5");
        warte(500);
        foto("tsunami_6_spaet");
    }

    private static void sturzflut() {
        anreise("sturzflut", b -> b.isIn(BiomeTags.IS_RIVER), 0, 6000, 190);
        starten(Typ.STURZFLUT);
        warte(100);
        kamera(40, 10, 135, 0);
        foto("sturzflut_1_regen");
        warte(350);
        kamera(40, 10, 135, 0);
        foto("sturzflut_2_steigt");
        warte(450);
        kamera(30, 7, 200, 0);
        foto("sturzflut_3_hoch");
        warte(1200);
        kamera(35, 12, 135, 0);
        foto("sturzflut_4_danach");
    }

    private static void erdbeben() {
        dorf("erdbeben");
        starten(Typ.ERDBEBEN);
        foto("erdbeben_0_warnung", true);
        warte(140);
        kamera(26, 12, 200, 0);
        foto("erdbeben_1");
        warte(110);
        foto("erdbeben_2");
        warte(110);
        foto("erdbeben_3");
        warte(150);
        kamera(14, 26, 210, 0);
        foto("erdbeben_4_verwerfung");
        warte(200);
        kamera(35, 14, 120, 0);
        foto("erdbeben_5_dorf");
    }

    private static void erdfall() {
        anreise("erdfall", OFFEN, 40);
        starten(Typ.ERDFALL);
        warte(80);
        kamera(18, 5, 180, 0);
        foto("erdfall_1_risse");
        warte(80);
        foto("erdfall_2_einsturz");
        warte(40);
        foto("erdfall_3");
        warte(200);
        kamera(12, 22, 200, -8);
        foto("erdfall_4_loch");
        kamera(4, 2, 180, -30);
        foto("erdfall_5_tiefe");
    }

    private static void bergsturz() {
        anreise("bergsturz", eines(BERGE), 24, 6000, 300);
        // tiefsten Punkt in der Naehe suchen, damit ein Hang darueber liegt
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> {
                ServerWorld w = s.getOverworld();
                BlockPos best = basis;
                int bestY = Integer.MAX_VALUE;
                for (int dx = -60; dx <= 60; dx += 4) {
                    for (int dz = -60; dz <= 60; dz += 4) {
                        int x = basis.getX() + dx, z = basis.getZ() + dz;
                        if (!Fx.geladen(w, x, z)) continue;
                        int y = Fx.grundY(w, x, z);
                        if (y < bestY) {
                            bestY = y;
                            best = new BlockPos(x, y, z);
                        }
                    }
                }
                basis = best;
            });
            return t > 2;
        });
        starten(Typ.BERGSTURZ);
        kamera(75, 22, 200, -6, 15);
        foto("bergsturz_1_abbruch");
        warte(35);
        kamera(75, 22, 200, -6, 3);
        foto("bergsturz_2");
        warte(35);
        kamera(75, 22, 200, -6, 3);
        foto("bergsturz_3");
        warte(40);
        kamera(75, 22, 200, -6, 3);
        foto("bergsturz_4");
        warte(50);
        foto("bergsturz_4b");
        warte(300);
        kamera(70, 25, 160, -15);
        foto("bergsturz_5_danach");
    }

    private static void vulkan() {
        anreise("vulkan", OFFEN, 60);
        starten(Typ.VULKAN);
        warte(220);
        kamera(140, 25, 180, 20);
        foto("vulkan_1_aufbau");
        warte(280);
        foto("vulkan_2_fertig");
        warte(90);
        kamera(170, 35, 190, 45);
        foto("vulkan_3_ausbruch", true);
        warte(250);
        foto("vulkan_4_aschesaeule");
        warte(300);
        kamera(95, 35, 220, 20);
        foto("vulkan_5_flanke");
        warte(300);
        kamera(80, 30, 140, 10);
        foto("vulkan_6_lava");
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> s.getOverworld().setTimeOfDay(17000));
            return t > 5;
        });
        kamera(150, 30, 200, 30);
        foto("vulkan_7_nacht");
    }

    private static void meteor() {
        anreise("meteor", eines(OFFEN), 60, 12800, 190);
        starten(Typ.METEOR);
        // Kamera seitlich der Flugbahn, damit man Feuerball und Schweif von der Seite sieht
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> {
                ServerWorld w = s.getOverworld();
                Vec3d mitte = ziel();
                Vec3d r = Meteor.richtung(Meteor.VORLAUF);
                Vec3d quer = new Vec3d(-r.z, 0, r.x);
                Vec3d auge = mitte.add(quer.multiply(95));
                BlockPos ap = BlockPos.ofFloored(auge);
                auge = new Vec3d(auge.x, freieHoehe(w, ap, w.getTopY(Heightmap.Type.MOTION_BLOCKING, ap.getX(), ap.getZ()) + 14), auge.z);
                schauen(s, auge, mitte.subtract(r.multiply(55)).add(0, 80, 0));
            });
            return t > 40;
        });
        foto("meteor_0_warnung", true);
        warte(40);
        blickAufZiel(0);
        foto("meteor_1_anflug");
        warte(35);
        blickAufZiel(0);
        foto("meteor_2_naeher");
        warte(25);
        blickAufZiel(0);
        foto("meteor_3_kurz_davor");
        warte(14);
        blickAufZiel(8);
        foto("meteor_4_einschlag");
        warte(25);
        foto("meteor_5_feuerball");
        warte(50);
        blickAufZiel(30);
        foto("meteor_6_pilz");
        warte(150);
        kamera(30, 22, 210, -5);
        foto("meteor_7_krater");
        // Meteoritenschauer bei Nacht
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> {
                KatastrophenManager.stoppeAlle();
                s.getOverworld().setTimeOfDay(18000);
            });
            return t > 5;
        });
        starten(Typ.METEOR, "schauer", 0f);
        warte(30);
        standort(8, 0, Float.NaN);
        foto("meteor_8_schauer");
        warte(45);
        standort(8, 0, Float.NaN);
        foto("meteor_9_schauer");
        warte(60);
        standort(8, 0, Float.NaN);
        foto("meteor_10_schauer");
        warte(200);
        standort(30, 0, 30);
        foto("meteor_11_felder");
    }

    // ------------------------------------------------------------ Version 4

    /** Kamera an der Basis mit festem Blick (yaw: -90 = Osten, 180 = Norden; pitch negativ = nach oben). */
    private static void himmel(double hoehe, float yaw, float pitch) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> spieler(s).teleport(s.getOverworld(), basis.getX() + 0.5,
                    freieHoehe(s.getOverworld(), basis, basis.getY() + hoehe), basis.getZ() + 0.5, yaw, pitch));
            return t > 15;
        });
    }

    private static void zeit(long uhrzeit) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> s.getOverworld().setTimeOfDay(uhrzeit));
            return t > 2;
        });
    }

    private static void riesenmeteor() {
        anreise("riesenmeteor", eines(OFFEN), 70, 6000, 190);
        starten(Typ.RIESENMETEOR);
        foto("riesenmeteor_0_warnung", true);
        warte(100);
        standort(4, 0, Float.NaN);
        foto("riesenmeteor_1_himmel");
        warte(90);
        standort(4, 0, Float.NaN);
        foto("riesenmeteor_2_naeher");
        warte(70);
        standort(4, 0, Float.NaN);
        foto("riesenmeteor_3_kurz_davor");
        warte(45);
        standort(6, 0, -8);
        foto("riesenmeteor_4_einschlag");
        warte(40);
        standort(6, 0, -15);
        foto("riesenmeteor_5_feuerball");
        warte(120);
        standort(10, 0, -20);
        foto("riesenmeteor_6_pilz");
        warte(200);
        kamera(75, 45, 200, -10);
        foto("riesenmeteor_7_krater");
        kamera(5, 70, 90, -40);
        foto("riesenmeteor_8_von_oben");
    }

    private static void sonnenexplosion() {
        anreise("sonnenexplosion", eines(OFFEN), 60, 1800, 190);
        starten(Typ.SONNENEXPLOSION);
        foto("sonne_0_warnung", true);
        warte(180);
        himmel(3, -90f, -30f);
        foto("sonne_1_schwellen");
        warte(330);
        himmel(3, -90f, -30f);
        foto("sonne_2_riesig");
        warte(200);
        himmel(3, -90f, -25f);
        foto("sonne_3_blitz");
        warte(180);
        himmel(3, -60f, 5f);
        foto("sonne_4_hitze");
        warte(250);
        himmel(15, 0f, 15f);
        foto("sonne_5_verbrannt");
        warte(600);
        himmel(3, -90f, -20f);
        foto("sonne_6_tot");
        warte(900);
        himmel(3, -90f, -25f);
        foto("sonne_7_nebel");
        warte(400);
        himmel(3, -90f, -10f);
        foto("sonne_8_danach");
    }

    private static void aliens() {
        anreise("aliens", eines(OFFEN), 60, 7000, 190);
        starten(Typ.ALIENS);
        foto("aliens_0_warnung", true);
        warte(250);
        standort(3, 0, Float.NaN);
        foto("aliens_1_mutterschiff");
        warte(250);
        standort(3, 0, Float.NaN);
        foto("aliens_2_ueber_uns");
        warte(180);
        kamera(90, 12, 30, -60, 30);
        foto("aliens_3_seite");
        warte(110);
        kamera(110, 15, 120, -70, 30);
        foto("aliens_4_todesstrahl");
        warte(100);
        himmel(10, -90f, 15f);
        foto("aliens_5_boden");
        warte(200);
        kamera(100, 20, 200, -50, 30);
        foto("aliens_6_spaet");
    }

    private static void zombies() {
        anreise("zombies", eines(OFFEN), 60, 13000, 190);
        // Koeder: Dorfbewohner oben auf einem Turm - die Zombies muessen hochbauen, graben oder sprengen
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> {
                ServerWorld w = s.getOverworld();
                for (int i = 0; i < 2; i++) {
                    int x = basis.getX() + 10 + i * 6, z = basis.getZ() + 4;
                    int y = Fx.bodenY(w, x, z);
                    for (int h = 0; h < 7; h++) w.setBlockState(new BlockPos(x, y + h, z), net.minecraft.block.Blocks.COBBLESTONE.getDefaultState());
                    net.minecraft.entity.passive.VillagerEntity v = net.minecraft.entity.EntityType.VILLAGER.create(w);
                    if (v != null) {
                        v.refreshPositionAndAngles(x + 0.5, y + 7, z + 0.5, 0, 0);
                        v.setAiDisabled(true);
                        v.setPersistent();
                        w.spawnEntity(v);
                    }
                }
            });
            return t > 2;
        });
        starten(Typ.ZOMBIES);
        foto("zombies_0_warnung", true);
        warte(160);
        himmel(3, -90f, 8f);
        foto("zombies_1_horde");
        warte(250);
        himmel(5, -80f, 10f);
        foto("zombies_2_turm");
        warte(250);
        himmel(14, -60f, 35f);
        foto("zombies_3_von_oben");
        warte(700);
        himmel(3, -90f, -25f);
        foto("zombies_4_hubschrauber");
        warte(120);
        himmel(3, 180f, -15f);
        foto("zombies_5_hubschrauber");
        warte(200);
        himmel(3, 90f, 0f);
        foto("zombies_6_blutmond");
    }

    private static void schwarzesLoch() {
        anreise("schwarzesloch", eines(OFFEN), 60, 6000, 190);
        starten(Typ.SCHWARZES_LOCH);
        foto("schwarzesloch_0_warnung", true);
        warte(250);
        standort(3, 0, Float.NaN);
        foto("schwarzesloch_1_entsteht");
        warte(300);
        kamera(25, 6, 0, 0, 40);
        foto("schwarzesloch_2_nah");
        warte(400);
        kamera(35, 10, 120, 0, 40);
        foto("schwarzesloch_3_sog");
        warte(500);
        kamera(60, 25, 200, 0, 40);
        foto("schwarzesloch_4_weit");
        warte(430);
        kamera(45, 15, 300, 0, 40);
        foto("schwarzesloch_5_kollaps");
        warte(250);
        kamera(40, 30, 60, -5);
        foto("schwarzesloch_6_danach");
    }

    private static void sonnensturm() {
        anreise("sonnensturm", eines(OFFEN), 60, 18000, 190);
        starten(Typ.SONNENSTURM);
        foto("sonnensturm_0_warnung", true);
        warte(200);
        himmel(3, 180f, -25f);
        foto("sonnensturm_1_polarlicht");
        warte(300);
        himmel(3, 150f, -35f);
        foto("sonnensturm_2_polarlicht");
        warte(400);
        himmel(3, -150f, -15f);
        foto("sonnensturm_3_horizont");
    }

    private static void saeureregen() {
        anreise("saeureregen", b -> b.isIn(BiomeTags.IS_FOREST), 50, 6000, 190);
        starten(Typ.SAEUREREGEN);
        foto("saeure_0_warnung", true);
        warte(300);
        himmel(3, -90f, 0f);
        foto("saeure_1_regen");
        warte(500);
        himmel(3, 0f, 10f);
        foto("saeure_2_kahl");
        warte(700);
        himmel(12, 90f, 25f);
        foto("saeure_3_tot");
    }

    private static void eissturm() {
        anreise("eissturm", b -> b.isIn(BiomeTags.IS_FOREST), 50, 6000, 190);
        starten(Typ.EISSTURM);
        foto("eissturm_0_warnung", true);
        warte(300);
        himmel(3, -90f, 5f);
        foto("eissturm_1_regen");
        warte(600);
        himmel(14, 0f, 30f);
        foto("eissturm_2_glatteis");
        warte(700);
        himmel(12, 90f, 20f);
        foto("eissturm_3_eiszapfen");
    }

    private static void heuschrecken() {
        dorf("heuschrecken");
        starten(Typ.HEUSCHRECKEN);
        foto("heuschrecken_0_warnung", true);
        warte(120);
        standort(3, 0, Float.NaN);
        foto("heuschrecken_1_schwarm");
        warte(150);
        standort(3, 0, 0);
        foto("heuschrecken_2_naeher");
        warte(150);
        himmel(3, -90f, 0f);
        foto("heuschrecken_3_drin");
        warte(400);
        himmel(14, 0f, 30f);
        foto("heuschrecken_4_kahl");
    }

    private static void hitzewelle() {
        anreise("hitzewelle", eines(OFFEN), 60, 6000, 190);
        starten(Typ.HITZEWELLE);
        foto("hitze_0_warnung", true);
        warte(400);
        himmel(3, -90f, 0f);
        foto("hitze_1_flimmern");
        warte(600);
        himmel(3, 0f, 0f);
        foto("hitze_2_staubteufel");
        warte(600);
        himmel(3, 90f, 0f);
        foto("hitze_3_staubteufel");
        warte(800);
        himmel(12, 180f, 25f);
        foto("hitze_4_verdorrt");
    }

    private static void spalteneruption() {
        anreise("spalteneruption", eines(OFFEN), 60, 6000, 190);
        starten(Typ.SPALTENERUPTION);
        foto("spalte_0_warnung", true);
        warte(120);
        kamera(40, 12, 30, 0, 30);
        foto("spalte_1_risse");
        warte(250);
        kamera(50, 14, 30, 5, 30);
        foto("spalte_2_offen");
        warte(250);
        kamera(60, 18, 100, 10, 30);
        foto("spalte_3_fontaenen");
        zeit(15000);
        warte(250);
        kamera(60, 18, 200, 10, 30);
        foto("spalte_4_nacht");
        zeit(6000);
        warte(500);
        kamera(50, 30, 300, 0, 30);
        foto("spalte_5_lavafluss");
        warte(600);
        kamera(45, 30, 30, 0, 30);
        foto("spalte_6_erkaltet");
    }

    private static void kugelblitze() {
        anreise("kugelblitze", eines(OFFEN), 60, 14000, 190);
        starten(Typ.KUGELBLITZE);
        foto("kugelblitze_0_warnung", true);
        warte(250);
        himmel(3, -90f, 0f);
        foto("kugelblitze_1");
        warte(200);
        himmel(3, 0f, -5f);
        foto("kugelblitze_2");
        warte(250);
        himmel(3, 90f, -5f);
        foto("kugelblitze_3");
    }

    private static void schwerkraft() {
        anreise("schwerkraft", b -> b.isIn(BiomeTags.IS_FOREST), 50, 6000, 190);
        starten(Typ.SCHWERKRAFT);
        foto("schwerkraft_0_warnung", true);
        warte(300);
        kamera(45, 12, 30, 10, 30);
        foto("schwerkraft_1_schweben");
        warte(280);
        kamera(50, 15, 90, 18, 30);
        foto("schwerkraft_2_hoch");
        warte(200);
        kamera(50, 15, 150, 20, 10);
        foto("schwerkraft_3_kurz_davor");
        warte(60);
        kamera(50, 15, 150, 8, 10);
        foto("schwerkraft_4_absturz");
        warte(200);
        kamera(40, 25, 220, 0);
        foto("schwerkraft_5_danach");
    }

    private static void tornadoAusbruch() {
        anreise("tornadoausbruch", eines(OFFEN), 80, 6000, 190);
        starten(Typ.TORNADO_AUSBRUCH);
        foto("ausbruch_0_warnung", true);
        warte(450);
        standort(4, 0, -6);
        foto("ausbruch_1_erster");
        warte(400);
        standort(25, 0, 2);
        foto("ausbruch_2_mehrere");
        warte(400);
        standort(25, 25, 2);
        foto("ausbruch_3_mehrere");
        warte(400);
        standort(40, -25, 8);
        foto("ausbruch_4_weit");
    }

    private static void derecho() {
        anreise("derecho", b -> b.isIn(BiomeTags.IS_FOREST), 50, 6000, 190);
        starten(Typ.DERECHO);
        foto("derecho_0_warnung", true);
        warte(60);
        standort(5, 0, -6);
        foto("derecho_1_walze");
        warte(110);
        standort(5, 0, -10);
        foto("derecho_2_naeher");
        warte(80);
        standort(5, 0, -12);
        foto("derecho_3_davor");
        warte(120);
        himmel(5, 0f, 0f);
        foto("derecho_4_drin");
        warte(500);
        himmel(16, 90f, 25f);
        foto("derecho_5_umgeknickt");
    }

    /** Nutella, Nutellabrot und die Vorahnung im HUD. */
    private static void nutella() {
        anreise("nutella", eines(OFFEN), 60, 6000, 190);
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> {
                ServerWorld w = s.getOverworld();
                ServerPlayerEntity p = spieler(s);
                p.changeGameMode(GameMode.CREATIVE);
                p.getInventory().setStack(0, new net.minecraft.item.ItemStack(de.naturkatastrophen.registry.ModItems.NUTELLA, 3));
                p.getInventory().setStack(1, new net.minecraft.item.ItemStack(de.naturkatastrophen.registry.ModItems.NUTELLABROT, 5));
                p.getInventory().setStack(2, new net.minecraft.item.ItemStack(net.minecraft.item.Items.BREAD, 8));
                p.getInventory().selectedSlot = 1;
                p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(de.naturkatastrophen.registry.ModEffekte.VORAHNUNG, 20 * 60 * 6));
                w.getGameRules().get(ModRegeln.AKTIV).set(true, s);
                p.teleport(w, basis.getX() + 0.5, basis.getY() + 1, basis.getZ() + 0.5, -90f, 5f);
            });
            return t > 80;
        });
        foto("nutella_1_vorahnung", true);
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> KatastrophenManager.visionZeigen(spieler(s)));
            return t > 30;
        });
        foto("nutella_2_vision", true);
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) s.execute(() -> {
                s.getOverworld().getGameRules().get(ModRegeln.AKTIV).set(false, s);
                spieler(s).changeGameMode(GameMode.SPECTATOR);
            });
            return t > 2;
        });
    }
}
