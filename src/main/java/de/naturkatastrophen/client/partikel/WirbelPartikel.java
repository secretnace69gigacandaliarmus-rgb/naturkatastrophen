package de.naturkatastrophen.client.partikel;

import de.naturkatastrophen.entity.TornadoEntity;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;

/**
 * Partikel, das um einen Tornado kreist und ihm folgt. Die Drehgeschwindigkeit folgt einem
 * Rankine-Wirbel: innen schnell, aussen langsamer.
 */
public class WirbelPartikel extends SpriteBillboardParticle {
    private final TornadoEntity tornado;
    private final boolean folgtTrichter;
    private final float radiusFaktor;
    private final float steig;
    private final float groesseStart, groesseEnde, alphaStart;
    private double winkel;
    private double radius;
    private double hoehe;

    public WirbelPartikel(ClientWorld world, TornadoEntity tornado, SpriteProvider sprites, double radius,
                          double hoehe, float steig, int leben, float groesseStart, float groesseEnde,
                          float r, float g, float b, float alpha, boolean folgtTrichter) {
        super(world, tornado.getX(), tornado.getY() + hoehe, tornado.getZ());
        this.tornado = tornado;
        this.setSprite(sprites);
        this.radius = radius;
        this.hoehe = hoehe;
        this.steig = steig;
        this.maxAge = leben;
        this.groesseStart = groesseStart;
        this.groesseEnde = groesseEnde;
        this.alphaStart = alpha;
        this.alpha = 0;
        this.folgtTrichter = folgtTrichter;
        float s = tornado.getStaerke(1f);
        float t = (float) (hoehe / TornadoEntity.hoehe(tornado.getForm()));
        this.radiusFaktor = (float) (radius / Math.max(0.5, tornado.radius(t)));
        float hell = 0.9f + random.nextFloat() * 0.2f;
        setColor(Math.min(1, r * hell), Math.min(1, g * hell), Math.min(1, b * hell));
        this.collidesWithWorld = false;
        this.winkel = random.nextDouble() * Math.PI * 2;
        this.angle = this.prevAngle = random.nextFloat() * 6.28f;
        position();
        this.prevPosX = this.x;
        this.prevPosY = this.y;
        this.prevPosZ = this.z;
    }

    private void position() {
        float zeit = tornado.age;
        int form = tornado.getForm();
        float t = (float) MathHelper.clamp(hoehe / TornadoEntity.hoehe(form), 0, 1);
        double cx = tornado.getX() + TornadoEntity.versatzX(t, zeit, form);
        double cz = tornado.getZ() + TornadoEntity.versatzZ(t, zeit, form);
        this.x = cx + Math.cos(winkel) * radius;
        this.y = tornado.getY() + hoehe;
        this.z = cz + Math.sin(winkel) * radius;
    }

    @Override
    public void tick() {
        prevPosX = x;
        prevPosY = y;
        prevPosZ = z;
        prevAngle = angle;
        if (age++ >= maxAge || tornado.isRemoved()) {
            markDead();
            return;
        }
        float s = tornado.getStaerke(1f);
        float t = (float) MathHelper.clamp(hoehe / TornadoEntity.hoehe(tornado.getForm()), 0, 1);
        double kern = tornado.radius(t);
        if (folgtTrichter) {
            radius += (kern * radiusFaktor - radius) * 0.2;
        } else if (hoehe < 6) {
            radius = Math.max(0.6, radius * 0.995); // am Boden nach innen gesaugt
        }
        double vMax = 0.25 + 0.75 * s;
        double vt = vMax * (radius < kern ? radius / kern : kern / radius);
        winkel += vt / Math.max(0.6, radius);
        hoehe += steig;
        angle += 0.05f;
        position();

        float p = age / (float) maxAge;
        alpha = alphaStart * Math.min(1f, age / 8f) * (p > 0.6f ? (1 - p) / 0.4f : 1f) * MathHelper.clamp(s * 2, 0, 1);
    }

    @Override
    public float getSize(float tickDelta) {
        float p = MathHelper.clamp((age + tickDelta) / maxAge, 0, 1);
        return groesseStart + (groesseEnde - groesseStart) * p;
    }

    @Override
    public ParticleTextureSheet getType() {
        return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
    }
}
