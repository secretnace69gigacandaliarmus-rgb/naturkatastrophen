package de.naturkatastrophen.client.partikel;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DefaultParticleType;
import net.minecraft.util.math.MathHelper;

/**
 * Weiche, wachsende Wolke (Staub, Asche, Dampf, Gischtnebel, Rauch).
 * Die Geschwindigkeit wird exakt uebernommen, ohne Zufallsrauschen von Minecraft.
 */
public class WolkenPartikel extends SpriteBillboardParticle {
    private final float groesseStart;
    private final float groesseEnde;
    private final float alphaStart;
    private final float drehung;
    private final float wind;
    private final int glutDauer;
    private final float zielR, zielG, zielB;

    protected WolkenPartikel(ClientWorld world, double x, double y, double z, double vx, double vy, double vz,
                             SpriteProvider sprites, float r, float g, float b, float alpha,
                             float groesseStart, float groesseEnde, int leben, float reibung, float auftrieb,
                             float wind, int glutDauer) {
        super(world, x, y, z);
        this.velocityX = vx;
        this.velocityY = vy;
        this.velocityZ = vz;
        this.setSprite(sprites);
        float hell = 0.88f + random.nextFloat() * 0.24f;
        this.zielR = Math.min(1f, r * hell);
        this.zielG = Math.min(1f, g * hell);
        this.zielB = Math.min(1f, b * hell);
        this.setColor(zielR, zielG, zielB);
        this.alphaStart = alpha;
        this.alpha = 0f;
        float streu = 0.75f + random.nextFloat() * 0.5f;
        this.groesseStart = groesseStart * streu;
        this.groesseEnde = groesseEnde * streu;
        this.scale = this.groesseStart;
        this.maxAge = (int) (leben * (0.75f + random.nextFloat() * 0.5f));
        this.velocityMultiplier = reibung;
        this.gravityStrength = -auftrieb;
        this.collidesWithWorld = true;
        this.angle = this.prevAngle = random.nextFloat() * 6.2832f;
        this.drehung = (random.nextFloat() - 0.5f) * 0.03f;
        this.wind = wind;
        this.glutDauer = glutDauer;
    }

    @Override
    public void tick() {
        super.tick();
        prevAngle = angle;
        angle += drehung;
        velocityX += wind;
        if (glutDauer > 0 && velocityY < 0.12) {
            // Aschesaeule: oben angekommen breitet sie sich schirmfoermig aus
            if (Math.abs(velocityX) < 0.3) velocityX *= 1.015;
            if (Math.abs(velocityZ) < 0.3) velocityZ *= 1.015;
        }
        float p = age / (float) maxAge;
        float einblenden = Math.min(1f, age / 6f);
        float ausblenden = p > 0.55f ? (1 - p) / 0.45f : 1f;
        alpha = alphaStart * einblenden * ausblenden;
        if (glutDauer > 0) {
            // Unten in der Aschesaeule glueht die Wolke orange
            float f = MathHelper.clamp(1 - age / (float) glutDauer, 0f, 1f);
            setColor(MathHelper.lerp(f, zielR, 1.0f), MathHelper.lerp(f, zielG, 0.5f), MathHelper.lerp(f, zielB, 0.2f));
        }
    }

    @Override
    public float getSize(float tickDelta) {
        float p = MathHelper.clamp((age + tickDelta) / maxAge, 0f, 1f);
        float wachsen = 1 - (1 - p) * (1 - p);
        return groesseStart + (groesseEnde - groesseStart) * wachsen;
    }

    @Override
    protected int getBrightness(float tint) {
        int welt = super.getBrightness(tint);
        if (glutDauer <= 0 || age >= glutDauer) return welt;
        float f = 1 - age / (float) glutDauer;
        int block = Math.max(LightmapTextureManager.getBlockLightCoordinates(welt), (int) (15 * f));
        return LightmapTextureManager.pack(block, LightmapTextureManager.getSkyLightCoordinates(welt));
    }

    @Override
    public ParticleTextureSheet getType() {
        return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
    }

    // ------------------------------------------------------------ Fabriken

    public record Fabrik(SpriteProvider sprites, float r, float g, float b, float alpha, float groesseStart,
                         float groesseEnde, int leben, float reibung, float auftrieb, float wind, int glutDauer)
            implements ParticleFactory<DefaultParticleType> {
        @Override
        public Particle createParticle(DefaultParticleType typ, ClientWorld world, double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new WolkenPartikel(world, x, y, z, vx, vy, vz, sprites, r, g, b, alpha,
                    groesseStart, groesseEnde, leben, reibung, auftrieb, wind, glutDauer);
        }
    }

    public static Fabrik staub(SpriteProvider s) {
        return new Fabrik(s, 0.56f, 0.50f, 0.42f, 0.75f, 1.2f, 4.5f, 90, 0.94f, 0.01f, 0f, 0);
    }

    public static Fabrik aschewolke(SpriteProvider s) {
        return new Fabrik(s, 0.30f, 0.29f, 0.29f, 0.95f, 4.0f, 17.0f, 440, 0.993f, 0.0f, 0.0025f, 30);
    }

    public static Fabrik dampf(SpriteProvider s) {
        return new Fabrik(s, 0.88f, 0.88f, 0.90f, 0.5f, 0.8f, 3.5f, 80, 0.96f, 0.02f, 0.001f, 0);
    }

    public static Fabrik wassernebel(SpriteProvider s) {
        return new Fabrik(s, 0.93f, 0.96f, 1.0f, 0.42f, 1.2f, 3.8f, 45, 0.95f, 0.005f, 0f, 0);
    }

    public static Fabrik rauch(SpriteProvider s) {
        return new Fabrik(s, 0.22f, 0.21f, 0.21f, 0.8f, 0.5f, 2.2f, 50, 0.95f, 0.01f, 0.001f, 0);
    }

    public static Fabrik schneestaub(SpriteProvider s) {
        return new Fabrik(s, 0.95f, 0.97f, 1.0f, 0.7f, 1.5f, 6.0f, 70, 0.95f, 0.003f, 0f, 0);
    }

    public static Fabrik rauchsaeule(SpriteProvider s) {
        return new Fabrik(s, 0.33f, 0.30f, 0.28f, 0.9f, 3.0f, 14.0f, 360, 0.985f, 0.004f, 0.002f, 0);
    }

    public static Fabrik feuerball(SpriteProvider s) {
        return new Fabrik(s, 0.24f, 0.21f, 0.19f, 0.95f, 2.5f, 11.0f, 140, 0.93f, 0.012f, 0f, 45);
    }

    public static Fabrik tornadowolke(SpriteProvider s) {
        return new Fabrik(s, 0.50f, 0.50f, 0.53f, 0.8f, 2.0f, 4.0f, 40, 0.95f, 0.02f, 0f, 0);
    }
}
