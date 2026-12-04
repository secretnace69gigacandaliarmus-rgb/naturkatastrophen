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
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;

/**
 * Automatische Vorfuehrung fuer GitHub (nur mit -Dnaturkatastrophen.demo=...):
 * fliegt zu passenden Orten, loest die Katastrophen aus und macht Screenshots.
 */
public final class Demo {
    private interface Schritt {
        /** @return true, wenn der Schritt fertig ist */
        boolean tick(MinecraftClient client, MinecraftServer server, int t);
    }

    private static final List<Schritt> SCHRITTE = new ArrayList<>();
    private static int index;
    private static int schrittZeit;
    private static int warten;

    // gemeinsamer Zustand zwischen den Schritten
    private static BlockPos basis = BlockPos.ORIGIN;
    private static Vec3d ziel = Vec3d.ZERO;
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

    private static void klarerTag(MinecraftServer server) {
        ServerWorld w = server.getOverworld();
        w.setTimeOfDay(6000);
        w.setWeather(24000, 0, false, false);
    }

    /** Fliegt hoch ueber den Ort, damit die Chunks geladen werden. */
    private static void anreise(int dx, int dz) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    KatastrophenManager.stoppeAlle();
                    klarerTag(s);
                    ServerWorld w = s.getOverworld();
                    BlockPos spawn = w.getSpawnPos();
                    basis = new BlockPos(spawn.getX() + dx, 0, spawn.getZ() + dz);
                    spieler(s).teleport(w, basis.getX() + 0.5, 180, basis.getZ() + 0.5, -90f, 60f);
                });
            }
            return t > 400;
        });
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    int y = w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, basis.getX(), basis.getZ());
                    basis = new BlockPos(basis.getX(), y, basis.getZ());
                });
            }
            return t > 2;
        });
    }

    /** Stellt die Kamera auf, Blick nach Osten, und startet die Katastrophe. */
    private static void starten(Typ typ) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    ServerWorld w = s.getOverworld();
                    ServerPlayerEntity p = spieler(s);
                    p.teleport(w, basis.getX() + 0.5, basis.getY() + 2, basis.getZ() + 0.5, -90f, 0f);
                    Katastrophe k = KatastrophenManager.starte(w, typ, p.getPos(), p, true);
                    ziel = k != null ? k.getPosition() : Vec3d.ofCenter(basis);
                    Naturkatastrophen.LOGGER.info("DEMO {} gestartet bei {}", typ, ziel);
                });
            }
            return t > 2;
        });
    }

    private static void kamera(double dx, double dy, double dz, double zielDx, double zielDy, double zielDz) {
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    Vec3d auge = new Vec3d(basis.getX() + dx, basis.getY() + dy, basis.getZ() + dz);
                    Vec3d blick = new Vec3d(basis.getX() + zielDx, basis.getY() + zielDy, basis.getZ() + zielDz);
                    schauen(s, auge, blick);
                });
            }
            return t > 2;
        });
    }

    private static void schauen(MinecraftServer s, Vec3d auge, Vec3d blick) {
        Vec3d d = blick.subtract(auge);
        float yaw = (float) (Math.toDegrees(Math.atan2(-d.x, d.z)));
        float pitch = (float) (-Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
        spieler(s).teleport(s.getOverworld(), auge.x, auge.y, auge.z, yaw, pitch);
    }

    private static void foto(String name, int nachTicks) {
        SCHRITTE.add((c, s, t) -> {
            if (t < nachTicks) return false;
            ScreenshotRecorder.saveScreenshot(c.runDirectory, name + ".png", c.getFramebuffer(), text -> {});
            Naturkatastrophen.LOGGER.info("DEMO Screenshot {}", name);
            return true;
        });
    }

    // ------------------------------------------------------------ Szenarien

    private static void tornado() {
        anreise(500, 0);
        starten(Typ.TORNADO);
        // seitlich, etwas erhoeht; Tornado startet 45 Bloecke oestlich und zieht nach Westen
        kamera(25, 10, 65, 30, 18, 0);
        foto("tornado_1_entstehung", 120);
        foto("tornado_2", 200);
        foto("tornado_3_reif", 200);
        kamera(-10, 4, 20, 25, 14, 0);
        foto("tornado_4_nah", 150);
        foto("tornado_5", 150);
    }

    private static void vulkan() {
        anreise(-500, 300);
        starten(Typ.VULKAN);
        // Vulkan entsteht 75 Bloecke oestlich
        kamera(-45, 22, 0, 75, 25, 0);
        foto("vulkan_1_aufbau", 160);
        foto("vulkan_2_fertig", 260);
        foto("vulkan_3_ausbruch", 150);
        foto("vulkan_4_ausbruch", 200);
        kamera(-60, 45, -60, 75, 50, 0);
        foto("vulkan_5_aschesaeule", 300);
        kamera(35, 30, -45, 75, 15, 0);
        foto("vulkan_6_flanke", 300);
        foto("vulkan_7_spaet", 400);
    }

    private static void erdbeben() {
        anreise(500, 400);
        starten(Typ.ERDBEBEN);
        kamera(-22, 14, -14, 0, 0, 0);
        foto("erdbeben_1", 120);
        foto("erdbeben_2", 160);
        foto("erdbeben_3", 120);
        foto("erdbeben_4", 150);
        kamera(-8, 22, 6, 0, 0, 0);
        foto("erdbeben_5_verwerfung", 200);
    }

    private static void tsunami() {
        // Kueste suchen: Land, das in einer Richtung an den Ozean grenzt
        SCHRITTE.add((c, s, t) -> {
            if (t == 0) {
                s.execute(() -> {
                    KatastrophenManager.stoppeAlle();
                    klarerTag(s);
                    ServerWorld w = s.getOverworld();
                    BlockPos spawn = w.getSpawnPos();
                    BlockPos gefunden = null;
                    suche:
                    for (int r = 200; r <= 3000; r += 100) {
                        for (int i = 0; i < 24; i++) {
                            double a = i / 24.0 * Math.PI * 2;
                            BlockPos p = spawn.add((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)).withY(64);
                            if (w.getBiome(p).isIn(BiomeTags.IS_OCEAN) || w.getBiome(p).isIn(BiomeTags.IS_RIVER)) continue;
                            for (Direction d : Direction.Type.HORIZONTAL) {
                                if (w.getBiome(p.offset(d, 40)).isIn(BiomeTags.IS_OCEAN)
                                        && w.getBiome(p.offset(d, 80)).isIn(BiomeTags.IS_OCEAN)) {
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
                    spieler(s).teleport(w, basis.getX() + 0.5, 180, basis.getZ() + 0.5, 0f, 60f);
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
                    // Kamera: landeinwaerts, erhoeht, Blick aufs Meer
                    Vec3d auge = Vec3d.ofCenter(basis).add(-meer.getOffsetX() * 25 + meer.getOffsetZ() * 30, 14,
                            -meer.getOffsetZ() * 25 - meer.getOffsetX() * 30);
                    Vec3d blick = Vec3d.ofCenter(basis).add(meer.getOffsetX() * 40, 2, meer.getOffsetZ() * 40);
                    schauen(s, auge, blick);
                });
            }
            return t > 2;
        });
        foto("tsunami_1_see", 90);
        foto("tsunami_2", 60);
        foto("tsunami_3", 50);
        foto("tsunami_4_kueste", 50);
        foto("tsunami_5_land", 50);
        foto("tsunami_6", 60);
    }
}
