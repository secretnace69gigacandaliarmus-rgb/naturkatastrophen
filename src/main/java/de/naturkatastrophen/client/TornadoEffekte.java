package de.naturkatastrophen.client;

import de.naturkatastrophen.client.partikel.WirbelPartikel;
import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.registry.ModPartikel;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.ParticlesMode;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.random.Random;

/** Erzeugt auf dem Client die kreisenden Staub-, Wolken-, Gischt-, Flammen- und Truemmerpartikel und den Sound. */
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
        ParticlesMode modus = client.options.getParticles().getValue();
        float menge = modus == ParticlesMode.ALL ? 1f : modus == ParticlesMode.DECREASED ? 0.5f : 0.2f;
        for (Entity e : world.getEntities()) {
            if (e instanceof TornadoEntity tornado) {
                partikel(client.particleManager, world, tornado, menge);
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

    private static void partikel(ParticleManager pm, ClientWorld world, TornadoEntity t, float menge) {
        float s = t.getStaerke(1f);
        if (s < 0.03f || wolkenSprites == null) return;
        Random r = world.getRandom();
        int form = t.getForm();
        float g = t.getGroesse();
        float hoehe = TornadoEntity.hoehe(form);
        float breite = TornadoEntity.trichterRadius(0f, s, form, g);

        // Truemmer-, Staub- oder Gischtwolke am Boden
        float br, bg, bb;
        if (form == TornadoEntity.WASSERHOSE) { br = 0.9f; bg = 0.93f; bb = 0.97f; }
        else if (form == TornadoEntity.FEUER) { br = 0.25f; bg = 0.22f; bb = 0.2f; }
        else if (form == TornadoEntity.STAUBTEUFEL) { br = 0.76f; bg = 0.63f; bb = 0.45f; }
        else { br = 0.47f; bg = 0.42f; bb = 0.36f; }
        int staub = Math.round((form == TornadoEntity.KEIL ? 14 : 7) * s * menge);
        for (int i = 0; i < staub; i++) {
            double radius = breite * 0.8 + r.nextDouble() * (6 + breite) * s;
            pm.addParticle(new WirbelPartikel(world, t, wolkenSprites, radius, r.nextDouble() * (4 + breite * 0.4) * s,
                    0.02f + r.nextFloat() * 0.05f, 50 + r.nextInt(40), 1.8f * Math.max(1, g), 5.5f * Math.max(1, g),
                    br, bg, bb, 0.7f, false));
        }
        // Wolkenfetzen am Trichter
        int fetzen = Math.round(3 * menge + 0.5f);
        for (int i = 0; i < fetzen; i++) {
            double h = r.nextDouble() * hoehe * 0.9;
            double radius = t.radius((float) (h / hoehe)) * (1.0 + r.nextDouble() * 0.5);
            float c = form == TornadoEntity.WASSERHOSE ? 0.8f : form == TornadoEntity.FEUER ? 0.2f : 0.5f;
            if (form == TornadoEntity.STAUBTEUFEL) pm.addParticle(new WirbelPartikel(world, t, wolkenSprites, radius, h, 0.06f,
                    30 + r.nextInt(20), 1.2f, 3f, 0.78f, 0.65f, 0.47f, 0.4f, true));
            else pm.addParticle(new WirbelPartikel(world, t, wolkenSprites, radius, h, 0.06f, 30 + r.nextInt(20),
                    1.5f, 3.5f, c, c, c * 1.05f, 0.45f, true));
        }
        // kleine Truemmerteile
        if (truemmerSprites != null && form != TornadoEntity.WASSERHOSE) {
            int teile = Math.round((form == TornadoEntity.KEIL ? 12 : 6) * s * menge);
            for (int i = 0; i < teile; i++) {
                pm.addParticle(new WirbelPartikel(world, t, truemmerSprites, 0.8 + r.nextDouble() * (breite + 5),
                        r.nextDouble() * 3, 0.1f + r.nextFloat() * 0.15f, 60 + r.nextInt(40), 0.12f, 0.25f,
                        0.28f, 0.23f, 0.18f, 1f, false));
            }
        }
        // Feuerwirbel: Flammen, Glut und Rauch
        if (form == TornadoEntity.FEUER) {
            for (int i = 0; i < Math.round(8 * menge); i++) {
                double h = r.nextDouble() * hoehe * 0.8;
                float tt = (float) (h / hoehe);
                double w = r.nextDouble() * Math.PI * 2;
                double rad = t.radius(tt) * (0.6 + r.nextDouble() * 0.5);
                double x = t.getX() + TornadoEntity.versatzX(tt, t.age, form) + Math.cos(w) * rad;
                double z = t.getZ() + TornadoEntity.versatzZ(tt, t.age, form) + Math.sin(w) * rad;
                world.addParticle(ModPartikel.FLAMME, true, x, t.getY() + h, z, -Math.sin(w) * 0.3, 0.15, Math.cos(w) * 0.3);
                if (i % 2 == 0) world.addParticle(ModPartikel.GLUT, true, x, t.getY() + h, z,
                        r.nextGaussian() * 0.2, 0.3 + r.nextDouble() * 0.3, r.nextGaussian() * 0.2);
            }
            world.addParticle(ModPartikel.RAUCHSAEULE, true, t.getX(), t.getY() + hoehe, t.getZ(),
                    r.nextGaussian() * 0.05, 0.2, r.nextGaussian() * 0.05);
        }
        // Wasserhose: Gischtring auf dem Wasser
        if (form == TornadoEntity.WASSERHOSE) {
            for (int i = 0; i < Math.round(5 * menge); i++) {
                double w = r.nextDouble() * Math.PI * 2, rad = 2 + r.nextDouble() * 5;
                world.addParticle(ModPartikel.GISCHT, true, t.getX() + Math.cos(w) * rad, t.getY() + 0.3, t.getZ() + Math.sin(w) * rad,
                        -Math.sin(w) * 0.4, 0.25 + r.nextDouble() * 0.2, Math.cos(w) * 0.4);
            }
        }
    }
}
