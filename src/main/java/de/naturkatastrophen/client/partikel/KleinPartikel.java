package de.naturkatastrophen.client.partikel;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DefaultParticleType;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/** Kleine Teilchen mit Schwerkraft: Glut, Gischt, Ascheflocken, Truemmer, Laub, Eis, Spritzer, Flammen. */
public class KleinPartikel extends SpriteBillboardParticle {
    public enum Art { GLUT, GISCHT, FLOCKE, TRUEMMER, BLATT, EIS, SPRITZER, FLAMME, HEUSCHRECKE, LAVATROPFEN, FUNKE, STRAHL, ANOMALIE }

    private final Art art;
    private final float groesse;
    private final float phase;
    private final float drehung;

    protected KleinPartikel(ClientWorld world, double x, double y, double z, double vx, double vy, double vz,
                            SpriteProvider sprites, Art art) {
        super(world, x, y, z);
        this.art = art;
        this.velocityX = vx;
        this.velocityY = vy;
        this.velocityZ = vz;
        this.setSprite(sprites);
        this.collidesWithWorld = true;
        this.phase = random.nextFloat() * 6.28f;
        this.drehung = (random.nextFloat() - 0.5f) * 0.4f;
        this.angle = this.prevAngle = random.nextFloat() * 6.28f;
        switch (art) {
            case GLUT -> {
                groesse = 0.08f + random.nextFloat() * 0.16f;
                maxAge = 30 + random.nextInt(35);
                gravityStrength = 0.9f;
                velocityMultiplier = 0.985f;
                setColor(1f, 0.95f, 0.6f);
            }
            case GISCHT -> {
                groesse = 0.35f + random.nextFloat() * 0.6f;
                maxAge = 18 + random.nextInt(14);
                gravityStrength = 0.9f;
                velocityMultiplier = 0.97f;
                setColor(0.9f, 0.95f, 1f);
                alpha = 0.9f;
            }
            case FLOCKE -> {
                groesse = 0.05f + random.nextFloat() * 0.05f;
                maxAge = 180 + random.nextInt(80);
                gravityStrength = 0.06f;
                velocityMultiplier = 0.98f;
                float g = 0.2f + random.nextFloat() * 0.12f;
                setColor(g, g * 0.97f, g * 0.95f);
            }
            case BLATT -> {
                groesse = 0.1f + random.nextFloat() * 0.08f;
                maxAge = 100 + random.nextInt(80);
                gravityStrength = 0.1f;
                velocityMultiplier = 0.97f;
                float g = 0.75f + random.nextFloat() * 0.25f;
                setColor(0.45f * g, 0.68f * g, 0.25f * g);
            }
            case EIS -> {
                groesse = 0.06f + random.nextFloat() * 0.08f;
                maxAge = 10 + random.nextInt(10);
                gravityStrength = 1.0f;
                velocityMultiplier = 0.96f;
                setColor(0.9f, 0.96f, 1f);
            }
            case SPRITZER -> {
                groesse = 0.12f + random.nextFloat() * 0.12f;
                maxAge = 5 + random.nextInt(5);
                gravityStrength = 1.0f;
                velocityMultiplier = 0.95f;
                setColor(0.82f, 0.88f, 1f);
                alpha = 0.7f;
            }
            case FLAMME -> {
                groesse = 0.7f + random.nextFloat() * 1.2f;
                maxAge = 12 + random.nextInt(14);
                gravityStrength = -0.25f;
                velocityMultiplier = 0.92f;
                collidesWithWorld = false;
                setColor(1f, 0.9f, 0.5f);
            }
            case HEUSCHRECKE -> {
                groesse = 0.07f + random.nextFloat() * 0.05f;
                maxAge = 60 + random.nextInt(60);
                gravityStrength = 0f;
                velocityMultiplier = 0.9f;
                collidesWithWorld = false;
                float g = 0.7f + random.nextFloat() * 0.3f;
                setColor(0.42f * g, 0.36f * g, 0.18f * g);
            }
            case LAVATROPFEN -> {
                groesse = 0.18f + random.nextFloat() * 0.3f;
                maxAge = 40 + random.nextInt(30);
                gravityStrength = 1.0f;
                velocityMultiplier = 0.99f;
                setColor(1f, 0.6f, 0.15f);
            }
            case FUNKE -> {
                groesse = 0.05f + random.nextFloat() * 0.07f;
                maxAge = 6 + random.nextInt(10);
                gravityStrength = 0.2f;
                velocityMultiplier = 0.9f;
                setColor(0.75f, 0.9f, 1f);
            }
            case STRAHL -> {
                groesse = 0.1f + random.nextFloat() * 0.15f;
                maxAge = 20 + random.nextInt(20);
                gravityStrength = -0.05f;
                velocityMultiplier = 0.95f;
                collidesWithWorld = false;
                setColor(0.45f, 1f, 0.55f);
            }
            case ANOMALIE -> {
                groesse = 0.1f + random.nextFloat() * 0.2f;
                maxAge = 40 + random.nextInt(40);
                gravityStrength = 0f;
                velocityMultiplier = 0.97f;
                collidesWithWorld = false;
                setColor(0.75f, 0.45f, 1f);
            }
            default -> {
                groesse = 0.1f + random.nextFloat() * 0.18f;
                maxAge = 50 + random.nextInt(30);
                gravityStrength = 0.8f;
                velocityMultiplier = 0.98f;
                float g = 0.18f + random.nextFloat() * 0.12f;
                setColor(g * 1.2f, g, g * 0.8f);
            }
        }
        this.scale = groesse;
    }

    @Override
    public void tick() {
        super.tick();
        if (dead) return;
        float p = age / (float) maxAge;
        switch (art) {
            case GLUT -> {
                if (p < 0.3f) setColor(1f, MathHelper.lerp(p / 0.3f, 0.95f, 0.55f), MathHelper.lerp(p / 0.3f, 0.6f, 0.12f));
                else setColor(MathHelper.lerp((p - 0.3f) / 0.7f, 1f, 0.55f), MathHelper.lerp((p - 0.3f) / 0.7f, 0.55f, 0.08f), 0.06f);
                alpha = p > 0.7f ? (1 - p) / 0.3f : 1f;
                if (onGround) age += 3;
                if (world.getFluidState(BlockPos.ofFloored(x, y, z)).isIn(FluidTags.WATER)) markDead();
            }
            case FLAMME -> {
                if (p < 0.35f) setColor(1f, MathHelper.lerp(p / 0.35f, 0.9f, 0.55f), MathHelper.lerp(p / 0.35f, 0.5f, 0.12f));
                else setColor(MathHelper.lerp((p - 0.35f) / 0.65f, 1f, 0.6f), MathHelper.lerp((p - 0.35f) / 0.65f, 0.55f, 0.15f), 0.08f);
                alpha = (p < 0.15f ? p / 0.15f : 1f) * (p > 0.6f ? (1 - p) / 0.4f : 1f) * 0.9f;
                prevAngle = angle;
                angle += drehung * 0.3f;
            }
            case HEUSCHRECKE -> {
                // Zickzackflug wie ein Insekt
                if (random.nextInt(6) == 0) {
                    velocityX += (random.nextFloat() - 0.5f) * 0.25f;
                    velocityY += (random.nextFloat() - 0.5f) * 0.12f;
                    velocityZ += (random.nextFloat() - 0.5f) * 0.25f;
                }
                alpha = Math.min(1f, age / 5f) * (p > 0.85f ? (1 - p) / 0.15f : 1f);
            }
            case LAVATROPFEN -> {
                setColor(1f, MathHelper.lerp(p, 0.65f, 0.25f), MathHelper.lerp(p, 0.2f, 0.05f));
                if (onGround) {
                    age += 2;
                    alpha = Math.max(0, 1 - p);
                }
                if (random.nextInt(8) == 0) world.addParticle(net.minecraft.particle.ParticleTypes.SMOKE, x, y, z, 0, 0.02, 0);
            }
            case FUNKE -> {
                setColor(MathHelper.lerp(p, 0.85f, 0.4f), MathHelper.lerp(p, 0.95f, 0.6f), 1f);
                alpha = 1 - p * p;
            }
            case STRAHL, ANOMALIE -> {
                alpha = Math.min(1f, age / 4f) * (1 - p);
                if (art == Art.ANOMALIE) {
                    velocityX += Math.sin(age * 0.2 + phase) * 0.004;
                    velocityZ += Math.cos(age * 0.2 + phase) * 0.004;
                }
            }
            case GISCHT, SPRITZER, EIS -> alpha = (art == Art.SPRITZER ? 0.7f : 0.9f) * (1 - p * p);
            case FLOCKE -> {
                velocityX += Math.sin(age * 0.09 + phase) * 0.0025;
                velocityZ += Math.cos(age * 0.07 + phase) * 0.0025;
                alpha = onGround ? Math.max(0, alpha - 0.05f) : Math.min(1f, age / 10f);
            }
            case BLATT -> {
                velocityX += Math.sin(age * 0.2 + phase) * 0.006;
                velocityZ += Math.cos(age * 0.17 + phase) * 0.006;
                prevAngle = angle;
                angle += onGround ? 0 : drehung;
                alpha = p > 0.8f ? (1 - p) / 0.2f : 1f;
            }
            default -> {
                prevAngle = angle;
                angle += 0.2f;
            }
        }
    }

    @Override
    public float getSize(float tickDelta) {
        float p = (age + tickDelta) / maxAge;
        if (art == Art.GLUT) return groesse * (1 - 0.5f * p);
        if (art == Art.FLAMME) return groesse * (0.6f + 0.6f * p);
        return groesse;
    }

    @Override
    protected int getBrightness(float tint) {
        if (art == Art.GLUT || art == Art.FLAMME || art == Art.LAVATROPFEN || art == Art.FUNKE || art == Art.STRAHL
                || art == Art.ANOMALIE) return LightmapTextureManager.MAX_LIGHT_COORDINATE;
        return super.getBrightness(tint);
    }

    @Override
    public ParticleTextureSheet getType() {
        return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
    }

    public record Fabrik(SpriteProvider sprites, Art art) implements ParticleFactory<DefaultParticleType> {
        @Override
        public Particle createParticle(DefaultParticleType typ, ClientWorld world, double x, double y, double z,
                                       double vx, double vy, double vz) {
            return new KleinPartikel(world, x, y, z, vx, vy, vz, sprites, art);
        }
    }
}
