package de.naturkatastrophen.client.partikel;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DefaultParticleType;

/** Ein fliehender Vogel mit Fluegelschlag (zwei Bilder im Wechsel). */
public class VogelPartikel extends SpriteBillboardParticle {
    private final SpriteProvider sprites;
    private final float phase;
    private final int takt;

    protected VogelPartikel(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, SpriteProvider sprites) {
        super(world, x, y, z);
        this.sprites = sprites;
        this.velocityX = vx;
        this.velocityY = vy;
        this.velocityZ = vz;
        this.maxAge = 180 + random.nextInt(80);
        this.gravityStrength = 0f;
        this.velocityMultiplier = 1f;
        this.collidesWithWorld = false;
        this.scale = 0.28f + random.nextFloat() * 0.12f;
        this.phase = random.nextFloat() * 6.28f;
        this.takt = 3 + random.nextInt(2);
        this.setSprite(sprites.getSprite(0, 1));
        float g = 0.85f + random.nextFloat() * 0.15f;
        setColor(g, g, g);
    }

    @Override
    public void tick() {
        super.tick();
        setSprite(sprites.getSprite((age / takt) % 2, 1));
        velocityY = 0.03 * Math.sin(age * 0.15 + phase) + 0.01;
        float p = age / (float) maxAge;
        alpha = p > 0.85f ? (1 - p) / 0.15f : Math.min(1f, age / 10f);
    }

    @Override
    public ParticleTextureSheet getType() {
        return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Fabrik(SpriteProvider sprites) implements ParticleFactory<DefaultParticleType> {
        @Override
        public Particle createParticle(DefaultParticleType typ, ClientWorld world, double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new VogelPartikel(world, x, y, z, vx, vy, vz, sprites);
        }
    }
}
