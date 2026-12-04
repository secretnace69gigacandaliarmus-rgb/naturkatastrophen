package de.naturkatastrophen.client;

import de.naturkatastrophen.KatastrophenManager;
import de.naturkatastrophen.ModRegeln;
import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.katastrophe.Katastrophe;
import de.naturkatastrophen.katastrophe.Typ;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.BiomeTags;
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

    private static final List<RegistryKey<Biome>> OFFEN = List.of(BiomeKeys.PLAINS, BiomeKeys.SUNFLOWER_PLAINS,
            BiomeKeys.SAVANNA, BiomeKeys.MEADOW, BiomeKeys.DESERT, BiomeKeys.SNOWY_PLAINS);

    private static final List<Schritt> SCHRITTE = new ArrayList<>();
    private static int index;
    private static int schrittZeit;
    private static int warten;

    private static BlockPos basis = BlockPos.ORIGIN;
    private static Vec3d letztesZiel = Vec3d.ZERO;
    private static Direction meer = Direction.EAST;

    private Demo() {}

    public static void init() {
        String wunsch = System.getProperty("naturkatastrophen.demo");
        if (wunsch == null) return;
        Naturkatastrophen.LOGGER.info("DEMO aktiviert: {}", wunsch);
        for (String s : wunsch.split(",")) {
            switch (s.trim()) {
                case "tornado" -> tornado();
                case "vulkan" -> vulkan();
                case "erdbeben" -> erdbeben();
                case "tsunami" -> tsunami();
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
        client.options.hudHidden = true;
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

    private static boolean offen(ServerWorld w, BlockPos p) {
        for (RegistryKey<Biome> key : OFFEN) {
            if (w.getBiome(p).matchesKey(key)) return true;
        }
        return false;
    }

    /** Sucht offenes Gelaende (Ebene, Savanne, Wueste ...) und fliegt hoch darueber, damit es laedt. */
    private static void anreise(int dx, int dz) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    KatastrophenManager.stoppeAlle();
                    ServerWorld w = s.getOverworld();
                    w.setTimeOfDay(6000);
                    w.setWeather(24000, 0, false, false);
                    BlockPos start = w.getSpawnPos().add(dx, 0, dz).withY(70);
                    BlockPos gefunden = start;
                    suche:
                    for (int r = 0; r <= 1500; r += 48) {
                        int schritte = Math.max(1, r / 24);
                        for (int i = 0; i < schritte; i++) {
                            double a = i / (double) schritte * Math.PI * 2;
                            BlockPos p = start.add((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r));
                            if (offen(w, p) && offen(w, p.add(60, 0, 0)) && offen(w, p.add(110, 0, 0))
                                    && offen(w, p.add(0, 0, 50)) && offen(w, p.add(-40, 0, 0))) {
                                gefunden = p;
                                break suche;
                            }
                        }
                    }
                    basis = gefunden;
                    Naturkatastrophen.LOGGER.info("DEMO Gelaende bei {} ({})", basis,
                            w.getBiome(basis).getKey().map(k -> k.getValue().toString()).orElse("?"));
                    spieler(s).teleport(w, basis.getX() + 0.5, 190, basis.getZ() + 0.5, -90f, 70f);
                });
            }
            return t > 450;
        });
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, basis.getX(), basis.getZ());
                    basis = basis.withY(y);
                });
            }
            return t > 2;
        });
    }

    /** Spieler schaut nach Osten und startet die Katastrophe (sie erscheint vor ihm). */
    private static void starten(Typ typ) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    ServerPlayerEntity p = spieler(s);
                    p.teleport(w, basis.getX() + 0.5, basis.getY() + 2, basis.getZ() + 0.5, -90f, 0f);
                    Katastrophe k = KatastrophenManager.starte(w, typ, p.getPos(), p, true);
                    if (k != null) letztesZiel = k.getPosition();
                    Naturkatastrophen.LOGGER.info("DEMO {} gestartet bei {}", typ, k != null ? k.getPosition() : "nein");
                });
            }
            return t > 2;
        });
    }

    /**
     * Kamera auf die aktive Katastrophe richten: aus Richtung winkel (Grad, 0 = Osten, 90 = Sueden),
     * im Abstand abstand, hoehe ueber dem Gelaende, Blick auf zielHoehe ueber der Katastrophe.
     */
    private static void kamera(double abstand, double hoehe, double winkel, double zielHoehe) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    List<Katastrophe> aktiv = KatastrophenManager.liste();
                    if (!aktiv.isEmpty()) letztesZiel = aktiv.get(0).getPosition();
                    Vec3d ziel = letztesZiel;
                    double a = Math.toRadians(winkel);
                    double ax = ziel.x + Math.cos(a) * abstand, az = ziel.z + Math.sin(a) * abstand;
                    int boden = w.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(ax), MathHelper.floor(az));
                    Vec3d auge = new Vec3d(ax, Math.max(boden, ziel.y) + hoehe, az);
                    schauen(s, auge, ziel.add(0, zielHoehe, 0));
                });
            }
            return t > 100; // Chunks am neuen Kamerastandort fertig zeichnen lassen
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
        SCHRITTE.add((c, s, t) -> {
            if (t < 6) return false; // ein paar Frames nach dem Kamerawechsel
            ScreenshotRecorder.saveScreenshot(c.runDirectory, name + ".png", c.getFramebuffer(), text -> {});
            Naturkatastrophen.LOGGER.info("DEMO Screenshot {}", name);
            return true;
        });
    }

    // ------------------------------------------------------------ Szenarien

    private static void tornado() {
        anreise(600, 0);
        starten(Typ.TORNADO);
        warte(110);
        kamera(60, 6, 100, 16);
        foto("tornado_1_entstehung");
        warte(150);
        kamera(55, 6, 110, 18);
        foto("tornado_2");
        warte(180);
        kamera(50, 5, 120, 18);
        foto("tornado_3_reif");
        warte(120);
        kamera(28, 4, 150, 14);
        foto("tornado_4_nah");
        warte(120);
        kamera(80, 14, 80, 20);
        foto("tornado_5_weit");
    }

    private static void vulkan() {
        anreise(-600, 400);
        starten(Typ.VULKAN);
        warte(220);
        kamera(120, 25, 180, 20);
        foto("vulkan_1_aufbau");
        warte(280);
        foto("vulkan_2_fertig");
        warte(90);
        kamera(150, 35, 190, 45);
        foto("vulkan_3_ausbruch");
        warte(250);
        foto("vulkan_4_aschesaeule");
        warte(300);
        kamera(85, 35, 220, 20);
        foto("vulkan_5_flanke");
        warte(300);
        kamera(70, 30, 140, 10);
        foto("vulkan_6_lava");
        warte(650);
        kamera(95, 45, 200, 5);
        foto("vulkan_7_danach");
    }

    private static void erdbeben() {
        anreise(500, 500);
        starten(Typ.ERDBEBEN);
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
        kamera(30, 8, 120, 0);
        foto("erdbeben_5_seite");
    }

    private static void tsunami() {
        // Kueste suchen: Land, das in einer Richtung an den Ozean grenzt
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    KatastrophenManager.stoppeAlle();
                    ServerWorld w = s.getOverworld();
                    w.setTimeOfDay(6000);
                    w.setWeather(24000, 0, false, false);
                    BlockPos spawn = w.getSpawnPos();
                    BlockPos gefunden = null;
                    suche:
                    for (int r = 200; r <= 3000; r += 100) {
                        for (int i = 0; i < 24; i++) {
                            double a = i / 24.0 * Math.PI * 2;
                            BlockPos p = spawn.add((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)).withY(64);
                            if (w.getBiome(p).isIn(BiomeTags.IS_OCEAN) || w.getBiome(p).isIn(BiomeTags.IS_RIVER)) continue;
                            for (Direction d : Direction.Type.HORIZONTAL) {
                                if (w.getBiome(p.offset(d, 30)).isIn(BiomeTags.IS_OCEAN)
                                        && w.getBiome(p.offset(d, 80)).isIn(BiomeTags.IS_OCEAN)
                                        && !w.getBiome(p.offset(d.getOpposite(), 40)).isIn(BiomeTags.IS_OCEAN)) {
                                    gefunden = p;
                                    meer = d;
                                    break suche;
                                }
                            }
                        }
                    }
                    if (gefunden == null) gefunden = spawn.add(800, 0, 0);
                    basis = gefunden;
                    Naturkatastrophen.LOGGER.info("DEMO Kueste bei {} Meer {}", basis, meer);
                    spieler(s).teleport(w, basis.getX() + 0.5, 190, basis.getZ() + 0.5, 0f, 70f);
                });
            }
            return t > 450;
        });
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, basis.getX(), basis.getZ());
                    basis = basis.withY(Math.max(y, w.getSeaLevel()));
                    ServerPlayerEntity p = spieler(s);
                    p.teleport(w, basis.getX() + 0.5, basis.getY() + 1, basis.getZ() + 0.5, 0f, 0f);
                    Katastrophe k = KatastrophenManager.starte(w, Typ.TSUNAMI, p.getPos(), p, true);
                    Naturkatastrophen.LOGGER.info("DEMO TSUNAMI gestartet: {}", k != null ? k.getPosition() : "nein");
                    // Kamera: landeinwaerts und seitlich, ueber den Baeumen, Blick aufs Meer
                    Vec3d seite = new Vec3d(meer.getOffsetZ(), 0, -meer.getOffsetX());
                    Vec3d aufsMeer = new Vec3d(meer.getOffsetX(), 0, meer.getOffsetZ());
                    Vec3d auge = Vec3d.ofCenter(basis).subtract(aufsMeer.multiply(30)).add(seite.multiply(28));
                    int boden = w.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(auge.x), MathHelper.floor(auge.z));
                    auge = new Vec3d(auge.x, Math.max(boden, basis.getY()) + 9, auge.z);
                    Vec3d blick = Vec3d.ofCenter(basis).add(aufsMeer.multiply(35)).add(0, 4, 0);
                    schauen(s, auge, blick);
                });
            }
            return t > 2;
        });
        warte(80);
        foto("tsunami_1_see");
        warte(60);
        foto("tsunami_2");
        warte(50);
        foto("tsunami_3");
        warte(50);
        foto("tsunami_4_kueste");
        warte(50);
        foto("tsunami_5_land");
        warte(60);
        foto("tsunami_6");
        warte(500);
        foto("tsunami_7_spaet");
    }
}
