package de.naturkatastrophen.client.wetter;

import com.mojang.blaze3d.systems.RenderSystem;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.wetter.WetterTyp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.ParticlesMode;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;

/**
 * Client-Seite des eigenen Wetters: empfaengt die Wetterzellen, berechnet daraus an der Kamera Himmelsfarbe,
 * Dunkelheit, Nebel, Wind und Niederschlag und erzeugt Wetterleuchten, Donner, Wind- und Regengeraeusche,
 * herumwirbelndes Laub und Spritzer. Die Mixins fragen die Werte hier ab.
 */
public final class WetterClient {
    public static final class Zelle {
        public int id;
        public WetterTyp typ;
        public double x, z, zielX, zielZ;
        public float radius, staerke, zielStaerke, windX, windZ, extra;
        boolean gesehen;
    }

    private record Daten(int id, int typ, double x, double z, float radius, float staerke, float wx, float wz, float extra) {}

    private static final Map<Integer, Zelle> ZELLEN = new HashMap<>();

    // geglaettete Werte an der Kamera
    private static float himmel;          // wie stark das eigene Wetter den Himmel bestimmt (0..1)
    private static float dunkel;
    private static float nebel;
    private static float wolkenAus;
    private static float nebelEnde = 200;
    private static float niederschlag;
    private static int niederschlagArt;
    private static float windX, windZ;
    private static final float[] himmelFarbe = {0.5f, 0.6f, 0.8f};
    private static final float[] nebelFarbe = {0.7f, 0.75f, 0.8f};
    private static final float[] deckFarbe = {0.3f, 0.3f, 0.33f};
    private static final Map<SoundEvent, Float> LAUTSTAERKE = new HashMap<>();
    private static final Map<SoundEvent, WetterSound> SOUNDS = new HashMap<>();
    private static final List<int[]> DONNER = new ArrayList<>();
    private static int zeit;

    private WetterClient() {}

    // ------------------------------------------------------------ Netzwerk

    public static void empfangen(MinecraftClient client, PacketByteBuf buf) {
        int n = buf.readVarInt();
        List<Daten> liste = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            liste.add(new Daten(buf.readVarInt(), buf.readByte(), buf.readDouble(), buf.readDouble(), buf.readFloat(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));
        }
        client.execute(() -> {
            for (Zelle z : ZELLEN.values()) z.gesehen = false;
            for (Daten d : liste) {
                Zelle z = ZELLEN.get(d.id());
                if (z == null) {
                    z = new Zelle();
                    z.id = d.id();
                    z.x = d.x();
                    z.z = d.z();
                    ZELLEN.put(d.id(), z);
                }
                z.typ = WetterTyp.von(d.typ());
                z.zielX = d.x();
                z.zielZ = d.z();
                z.radius = d.radius();
                z.zielStaerke = d.staerke();
                z.windX = d.wx();
                z.windZ = d.wz();
                z.extra = d.extra();
                z.gesehen = true;
            }
        });
    }

    public static Collection<Zelle> zellen() {
        return ZELLEN.values();
    }

    // ------------------------------------------------------------ Einfluss

    /** Einfluss einer Zelle an einer Stelle (0..1); im Auge des Hurrikans ist es ruhig. */
    public static float einfluss(Zelle z, double px, double pz) {
        double dx = px - z.x, dz = pz - z.z;
        double d = Math.sqrt(dx * dx + dz * dz);
        double rand = Math.max(1, z.radius * 0.3);
        float f = (float) MathHelper.clamp((z.radius - d) / rand, 0, 1) * z.staerke;
        if (z.typ == WetterTyp.HURRIKAN && z.extra > 0) {
            float ruhe = (float) MathHelper.clamp((d - z.extra * 0.5) / (z.extra * 0.6), 0, 1);
            f *= ruhe;
        }
        return f;
    }

    /** Wind einer Zelle an einer Stelle (Hurrikan: Drehung um das Zentrum). */
    private static Vec3d windVon(Zelle z, double px, double pz, float f) {
        if (z.typ == WetterTyp.HURRIKAN) {
            double dx = px - z.x, dz = pz - z.z;
            double r = Math.max(1, Math.sqrt(dx * dx + dz * dz));
            double v = 0.6 * f;
            return new Vec3d((dz / r * 0.85 - dx / r * 0.3) * v, 0, (-dx / r * 0.85 - dz / r * 0.3) * v);
        }
        return new Vec3d(z.windX * f, 0, z.windZ * f);
    }

    // ------------------------------------------------------------ Tick

    public static void tick(MinecraftClient client) {
        ClientWorld world = client.world;
        if (world == null || client.player == null) {
            ZELLEN.clear();
            himmel = dunkel = nebel = niederschlag = wolkenAus = 0;
            for (WetterSound s : SOUNDS.values()) s.beenden();
            SOUNDS.clear();
            return;
        }
        if (client.isPaused()) return;
        zeit++;
        Iterator<Zelle> it = ZELLEN.values().iterator();
        while (it.hasNext()) {
            Zelle z = it.next();
            if (!z.gesehen) z.zielStaerke = 0;
            z.x += (z.zielX - z.x) * 0.25;
            z.z += (z.zielZ - z.z) * 0.25;
            z.staerke += (z.zielStaerke - z.staerke) * 0.04f;
            if (!z.gesehen && z.staerke < 0.005f) it.remove();
        }

        Vec3d kamera = client.gameRenderer.getCamera().getPos();
        float max = 0, dunkelZiel = 0, nebelZiel = 0, regenZiel = 0, wolkenZiel = 0;
        double wx = 0, wz = 0;
        WetterOptik herrschend = null;
        Zelle herrschendeZelle = null;
        LAUTSTAERKE.clear();
        for (Zelle z : ZELLEN.values()) {
            // Vanilla-Wolken schon ausblenden, wenn sich eine Zelle naehert (sonst haengen Kloetzchenwolken vor der Front)
            double ndx = kamera.x - z.x, ndz = kamera.z - z.z;
            wolkenZiel = Math.max(wolkenZiel, (float) MathHelper.clamp((z.radius + 260 - Math.sqrt(ndx * ndx + ndz * ndz)) / 200, 0, 1) * z.staerke);
            float f = einfluss(z, kamera.x, kamera.z);
            if (f <= 0.001f) continue;
            WetterOptik o = WetterOptik.fuer(z.typ, z.extra);
            if (o.niederschlag() != WetterOptik.KEIN) regenZiel = Math.max(regenZiel, f * regenFaktor(z, kamera.x, kamera.z));
            Vec3d w = windVon(z, kamera.x, kamera.z, f);
            wx += w.x;
            wz += w.z;
            dunkelZiel = Math.max(dunkelZiel, f * o.dunkel());
            if (o.nebelEnde() < 400) nebelZiel = Math.max(nebelZiel, f);
            for (int i = 0; i < o.sounds().length; i++) {
                LAUTSTAERKE.merge(o.sounds()[i], f * o.lautstaerken()[i], Math::max);
            }
            if (f > max) {
                max = f;
                herrschend = o;
                herrschendeZelle = z;
            }
        }

        himmel += (max - himmel) * 0.03f;
        dunkel += (dunkelZiel - dunkel) * 0.03f;
        nebel += (nebelZiel - nebel) * 0.03f;
        windX += ((float) wx - windX) * 0.05f;
        windZ += ((float) wz - windZ) * 0.05f;
        if (herrschend != null) {
            // beim Betreten einer Zelle (noch kaum Einfluss) die Farben sofort uebernehmen, sonst Grauschleier
            float tempo = himmel < 0.04f && nebel < 0.04f ? 1f : 0.03f;
            mischen(himmelFarbe, herrschend.himmelR(), herrschend.himmelG(), herrschend.himmelB(), tempo);
            mischen(nebelFarbe, herrschend.nebelR(), herrschend.nebelG(), herrschend.nebelB(), tempo);
            mischen(deckFarbe, herrschend.deckR(), herrschend.deckG(), herrschend.deckB(), tempo);
            // Superzelle: im trockenen Aufwindbereich weite Sicht, im Niederschlagskern kaum
            float sicht = herrschendeZelle != null && herrschendeZelle.typ == WetterTyp.SUPERZELLE
                    ? 2.1f - 1.3f * regenFaktor(herrschendeZelle, kamera.x, kamera.z) : 1f;
            nebelEnde += (herrschend.nebelEnde() * sicht - nebelEnde) * 0.03f;
            niederschlagArt = herrschend.niederschlag();
        }
        niederschlag += ((herrschend != null && herrschend.niederschlag() != WetterOptik.KEIN ? regenZiel : 0) - niederschlag) * 0.04f;
        wolkenAus += (wolkenZiel - wolkenAus) * 0.05f;

        sounds(client);
        if (herrschend != null) effekte(client, world, kamera, herrschend, max);
        donnerAbspielen(client, world, kamera);
    }

    private static void mischen(float[] f, float r, float g, float b, float k) {
        f[0] += (r - f[0]) * k;
        f[1] += (g - f[1]) * k;
        f[2] += (b - f[2]) * k;
    }

    private static void sounds(MinecraftClient client) {
        for (Map.Entry<SoundEvent, Float> e : LAUTSTAERKE.entrySet()) {
            if (e.getValue() < 0.03f) continue;
            WetterSound s = SOUNDS.get(e.getKey());
            if (s == null || s.isDone()) {
                s = new WetterSound(e.getKey());
                SOUNDS.put(e.getKey(), s);
                client.getSoundManager().play(s);
            }
        }
        SOUNDS.values().removeIf(WetterSound::isDone);
    }

    public static float lautstaerke(SoundEvent e) {
        return LAUTSTAERKE.getOrDefault(e, 0f);
    }

    private static int menge(MinecraftClient client, int n) {
        ParticlesMode m = client.options.getParticles().getValue();
        return m == ParticlesMode.ALL ? n : m == ParticlesMode.DECREASED ? n / 2 : n / 5;
    }

    private static void effekte(MinecraftClient client, ClientWorld world, Vec3d k, WetterOptik o, float f) {
        Random r = world.getRandom();
        // Wetterleuchten und Donner
        if (o.blitze() > 0 && r.nextFloat() < o.blitze() * f) {
            world.setLightningTicksLeft(2);
            DONNER.add(new int[]{zeit + 8 + r.nextInt(45), (int) (f * 100)});
        }
        double windStaerke = Math.sqrt(windX * windX + windZ * windZ);
        // Laub wirbelt durch die Luft
        if (windStaerke > 0.12) {
            for (int i = 0; i < menge(client, 8); i++) {
                BlockPos p = BlockPos.ofFloored(k.x + r.nextGaussian() * 14, k.y + r.nextGaussian() * 6, k.z + r.nextGaussian() * 14);
                BlockState s = world.getBlockState(p);
                if (s.isIn(BlockTags.LEAVES) && world.isAir(p.down())) {
                    world.addParticle(ModPartikel.BLATT, p.getX() + r.nextDouble(), p.getY() - 0.1, p.getZ() + r.nextDouble(),
                            windX * 1.6 + r.nextGaussian() * 0.05, 0.02, windZ * 1.6 + r.nextGaussian() * 0.05);
                }
            }
        }
        // Spritzer und Eissplitter am Boden
        int art = niederschlagArt;
        if ((art == WetterOptik.REGEN || art == WetterOptik.HAGEL || art == WetterOptik.SAEURE) && niederschlag > 0.1f) {
            for (int i = 0; i < menge(client, (int) (14 * niederschlag)); i++) {
                int x = MathHelper.floor(k.x + r.nextGaussian() * 9), z = MathHelper.floor(k.z + r.nextGaussian() * 9);
                int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
                if (Math.abs(y - k.y) > 14) continue;
                world.addParticle(art == WetterOptik.HAGEL ? ModPartikel.EISSPLITTER : ModPartikel.SPRITZER,
                        x + r.nextDouble(), y + 0.05, z + r.nextDouble(), r.nextGaussian() * 0.04, 0.12 + r.nextDouble() * 0.1,
                        r.nextGaussian() * 0.04);
            }
        }
        // Sandsturm: Staubschwaden am Boden
        if (art == WetterOptik.SAND && niederschlag > 0.2f) {
            for (int i = 0; i < menge(client, 3); i++) {
                double x = k.x - windX * 30 + r.nextGaussian() * 12, z = k.z - windZ * 30 + r.nextGaussian() * 12;
                int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(x), MathHelper.floor(z));
                world.addParticle(ModPartikel.STAUB, true, x, y + r.nextDouble() * 3, z, windX * 2.2, 0.01, windZ * 2.2);
            }
        }
        if (art == WetterOptik.SCHNEE && niederschlag > 0.2f) {
            for (int i = 0; i < menge(client, 2); i++) {
                double x = k.x - windX * 25 + r.nextGaussian() * 10, z = k.z - windZ * 25 + r.nextGaussian() * 10;
                int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(x), MathHelper.floor(z));
                world.addParticle(ModPartikel.SCHNEESTAUB, true, x, y + r.nextDouble() * 2, z, windX * 2.5, 0.01, windZ * 2.5);
            }
        }
    }

    private static void donnerAbspielen(MinecraftClient client, ClientWorld world, Vec3d k) {
        Iterator<int[]> it = DONNER.iterator();
        while (it.hasNext()) {
            int[] d = it.next();
            if (d[0] > zeit) continue;
            it.remove();
            Random r = world.getRandom();
            double a = r.nextDouble() * Math.PI * 2;
            world.playSound(k.x + Math.cos(a) * 30, k.y + 20, k.z + Math.sin(a) * 30, ModSounds.DONNER, SoundCategory.WEATHER,
                    2.0f + d[1] / 40f, 0.8f + r.nextFloat() * 0.3f, false);
        }
    }

    // ------------------------------------------------------------ fuer Mixins und Renderer

    private static float helligkeit(double r, double g, double b) {
        return (float) MathHelper.clamp((0.3 * r + 0.59 * g + 0.11 * b) / 0.62, 0.05, 1.2);
    }

    public static Vec3d himmelFarbe(Vec3d v) {
        if (himmel < 0.003f) return v;
        float h = helligkeit(v.x, v.y, v.z);
        float k = himmel * 0.92f;
        return new Vec3d(MathHelper.lerp(k, v.x, himmelFarbe[0] * h), MathHelper.lerp(k, v.y, himmelFarbe[1] * h),
                MathHelper.lerp(k, v.z, himmelFarbe[2] * h));
    }

    public static Vec3d wolkenFarbe(Vec3d v) {
        if (himmel < 0.003f) return v;
        float h = helligkeit(v.x, v.y, v.z);
        float k = himmel * 0.85f;
        return new Vec3d(MathHelper.lerp(k, v.x, deckFarbe[0] * h * 1.4), MathHelper.lerp(k, v.y, deckFarbe[1] * h * 1.4),
                MathHelper.lerp(k, v.z, deckFarbe[2] * h * 1.4));
    }

    public static float himmelHelligkeit(float b) {
        return b * (1f - dunkel * 0.6f);
    }

    /** Neue Nebelfarbe oder null, wenn kein eigenes Wetter wirkt. */
    public static float[] nebelFarbe(float r, float g, float b) {
        if (himmel < 0.003f) return null;
        float h = helligkeit(r, g, b);
        float k = Math.max(himmel * 0.85f, Math.min(1f, nebel * 1.6f) * 0.97f);
        return new float[]{MathHelper.lerp(k, r, nebelFarbe[0] * h), MathHelper.lerp(k, g, nebelFarbe[1] * h),
                MathHelper.lerp(k, b, nebelFarbe[2] * h)};
    }

    /** Verdichtet den Nebel (Whiteout, Sandsturm, Hurrikan). */
    public static void nebelAnwenden(boolean himmelNebel) {
        if (nebel < 0.01f) return;
        float ende = RenderSystem.getShaderFogEnd();
        float start = RenderSystem.getShaderFogStart();
        float ziel = Math.min(ende, nebelEnde);
        float neuEnde = MathHelper.lerp(nebel, ende, ziel);
        float neuStart = himmelNebel ? MathHelper.lerp(nebel, start, 0) : MathHelper.lerp(nebel, start, neuEnde * 0.05f);
        RenderSystem.setShaderFogStart(neuStart);
        RenderSystem.setShaderFogEnd(neuEnde);
    }

    public static float himmelStaerke() {
        return himmel;
    }

    public static float nebelStaerke() {
        return nebel;
    }

    /**
     * Superzelle: kraeftiger Niederschlag vor allem in der Vorderflanke, unter der rotierenden
     * Wolkenbasis und auf der Rueckseite ist es fast trocken - dort sieht man den Tornado.
     */
    private static float regenFaktor(Zelle z, double px, double pz) {
        if (z.typ == WetterTyp.HURRIKAN) return 1.6f;
        if (z.typ == WetterTyp.STARKREGEN) return 1.3f;
        if (z.typ != WetterTyp.SUPERZELLE) return 1f;
        double dx = px - z.x, dz = pz - z.z;
        double d = Math.sqrt(dx * dx + dz * dz);
        double wl = Math.sqrt(z.windX * z.windX + z.windZ * z.windZ);
        // Vorderflanke: links vor der Zugbahn (wie bei echten Superzellen)
        float vorne = wl < 1e-4 || d < 1e-3 ? 0.5f : (float) ((dx * z.windZ - dz * z.windX) / (d * wl) * 0.5 + 0.5);
        float kern = (float) MathHelper.clamp((d - z.radius * 0.18) / (z.radius * 0.25), 0, 1);
        return 0.12f + 0.88f * glatt(0.35f, 0.85f, vorne) * kern;
    }

    private static float glatt(float a, float b, float x) {
        float t = MathHelper.clamp((x - a) / (b - a), 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    /** true, wenn eigenes Wetter den Nebel bestimmt. */
    public static boolean nebelAktiv() {
        return nebel > 0.05f;
    }

    /** true, wenn die Vanilla-Wolken unter einer Sturmfront ausgeblendet werden sollen. */
    public static boolean vanillaWolkenAus() {
        return wolkenAus > 0.3f;
    }

    /**
     * Minecraft faerbt das Himmelslicht blau, wenn der Himmel dunkel wird (Mondlicht). Bei Unwettern soll das Licht
     * grau bleiben: der Blauanteil wird an Rot/Gruen angeglichen.
     */
    public static float lichtBlau(float rg, float b) {
        return MathHelper.lerp(MathHelper.clamp(dunkel * 2.2f, 0f, 1f), b, Math.min(1f, rg * 1.05f));
    }

    public static float niederschlag() {
        return niederschlag;
    }

    public static int niederschlagArt() {
        return niederschlagArt;
    }

    public static float windX() {
        return windX;
    }

    public static float windZ() {
        return windZ;
    }

    public static float[] deckFarbe() {
        return deckFarbe;
    }
}
