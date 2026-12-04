package de.naturkatastrophen.client;

import de.naturkatastrophen.client.partikel.WirbelPartikel;
import de.naturkatastrophen.entity.TornadoEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.random.Random;

/** Erzeugt auf dem Client die kreisenden Staub-, Wolken- und Truemmerpartikel und den Tornado-Sound. */
public final class TornadoEffekte {
    public static SpriteProvider wolkenSprites;
    public static SpriteProvider truemmerSprites;
    private static final Map<Integer, TornadoSound> SOUNDS = new HashMap<>();

    private TornadoEffekte() {}

    public static void tick(MinecraftClient client) {
        ClientWorld world = client.world;
        if (world == null) {
            SOUNDS.clear();
            return;
        }
        if (client.isPaused()) return;
        for (Entity e : world.getEntities()) {
            if (e instanceof TornadoEntity tornado) {
                partikel(client.particleManager, world, tornado);
                TornadoSound sound = SOUNDS.get(tornado.getId());
                if (sound == null || sound.isDone()) {
                    sound = new TornadoSound(tornado);
                    SOUNDS.put(tornado.getId(), sound);
                    client.getSoundManager().play(sound);
                }
            }
        }
        SOUNDS.values().removeIf(TornadoSound::isDone);
    }

    private static void partikel(ParticleManager pm, ClientWorld world, TornadoEntity t) {
        float s = t.getStaerke(1f);
        if (s < 0.03f || wolkenSprites == null) return;
        Random r = world.getRandom();

        // Truemmer- und Staubwolke am Boden
        int staub = Math.round(7 * s);
        for (int i = 0; i < staub; i++) {
            double radius = 1.5 + r.nextDouble() * 10 * s;
            pm.addParticle(new WirbelPartikel(world, t, wolkenSprites, radius, r.nextDouble() * 4 * s,
                    0.02f + r.nextFloat() * 0.05f, 50 + r.nextInt(40), 1.8f, 5.5f,
                    0.47f, 0.42f, 0.36f, 0.7f, false));
        }
        // Wolkenfetzen am Trichter
        for (int i = 0; i < 3; i++) {
            double hoehe = r.nextDouble() * TornadoEntity.HOEHE * 0.9;
            float tn = (float) (hoehe / TornadoEntity.HOEHE);
            double radius = TornadoEntity.trichterRadius(tn, s) * (1.0 + r.nextDouble() * 0.5);
            pm.addParticle(new WirbelPartikel(world, t, wolkenSprites, radius, hoehe, 0.06f, 30 + r.nextInt(20),
                    1.5f, 3.5f, 0.5f, 0.5f, 0.53f, 0.45f, true));
        }
        // kleine Truemmerteile
        if (truemmerSprites != null) {
            int teile = Math.round(6 * s);
            for (int i = 0; i < teile; i++) {
                pm.addParticle(new WirbelPartikel(world, t, truemmerSprites, 0.8 + r.nextDouble() * 6,
                        r.nextDouble() * 3, 0.1f + r.nextFloat() * 0.15f, 60 + r.nextInt(40), 0.12f, 0.25f,
                        0.28f, 0.23f, 0.18f, 1f, false));
            }
        }
    }
}
