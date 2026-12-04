package de.naturkatastrophen.entity;

import de.naturkatastrophen.ModRegeln;
import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import java.util.List;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.FlyingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Kleine fliegende Untertasse: kreist um Spieler, feuert Laser, entfuehrt Tiere mit dem Traktorstrahl.
 * Kann abgeschossen werden (Pfeile, Schwert, Dreizack) und stuerzt dann brennend ab.
 */
public class UfoEntity extends FlyingEntity {
    private static final TrackedData<Boolean> TRAKTOR = DataTracker.registerData(UfoEntity.class, TrackedDataHandlerRegistry.BOOLEAN);

    private double winkel;
    private int schussPause = 40;
    @Nullable private AnimalEntity opfer;
    private int traktorZeit;
    private boolean abziehen;

    public UfoEntity(EntityType<? extends UfoEntity> type, World world) {
        super(type, world);
        this.setNoGravity(true);
        this.experiencePoints = 20;
        this.winkel = random.nextDouble() * Math.PI * 2;
    }

    public static DefaultAttributeContainer.Builder erstelleAttribute() {
        return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 40)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 96).add(EntityAttributes.GENERIC_ARMOR, 6);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(TRAKTOR, false);
    }

    public boolean traktorAn() {
        return dataTracker.get(TRAKTOR);
    }

    /** Am Ende der Invasion: steil nach oben davonfliegen. */
    public void abziehen() {
        abziehen = true;
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        ServerWorld world = (ServerWorld) getWorld();
        if (abziehen) {
            setVelocity(getVelocity().multiply(0.9).add(0, 0.15, 0));
            dataTracker.set(TRAKTOR, false);
            if (getY() > world.getTopY() + 20 || age > 20 * 60 * 10) discard();
            return;
        }
        PlayerEntity ziel = world.getClosestPlayer(getX(), getY(), getZ(), 110, p -> !p.isSpectator() && !((PlayerEntity) p).isCreative());
        boolean echt = ziel != null;
        if (ziel == null) ziel = world.getClosestPlayer(getX(), getY(), getZ(), 110, p -> true);

        // Entfuehrung: ueber einem Tier schweben und es hochziehen
        if (opfer != null && (!opfer.isAlive() || opfer.squaredDistanceTo(this) > 40 * 40)) opfer = null;
        if (opfer == null && random.nextInt(260) == 0) {
            List<AnimalEntity> tiere = world.getEntitiesByClass(AnimalEntity.class, getBoundingBox().expand(40, 40, 40), t -> true);
            if (!tiere.isEmpty()) {
                opfer = tiere.get(random.nextInt(tiere.size()));
                traktorZeit = 0;
            }
        }
        Vec3d soll;
        if (opfer != null) {
            soll = new Vec3d(opfer.getX(), opfer.getY() + 14, opfer.getZ());
            if (squaredDistanceTo(soll) < 9) {
                dataTracker.set(TRAKTOR, true);
                traktorZeit++;
                opfer.setVelocity(opfer.getVelocity().multiply(0.5).add((getX() - opfer.getX()) * 0.04, 0.16, (getZ() - opfer.getZ()) * 0.04));
                opfer.velocityModified = true;
                opfer.fallDistance = 0;
                world.spawnParticles(ModPartikel.STRAHL, opfer.getX(), opfer.getY() + 1, opfer.getZ(), 3, 0.6, 1.5, 0.6, 0.02);
                if (opfer.getY() > getY() - 2.5 || traktorZeit > 200) {
                    world.spawnParticles(ModPartikel.STRAHL, opfer.getX(), opfer.getY(), opfer.getZ(), 30, 0.5, 0.5, 0.5, 0.2);
                    opfer.discard();
                    opfer = null;
                    dataTracker.set(TRAKTOR, false);
                }
            }
        } else {
            dataTracker.set(TRAKTOR, false);
            if (ziel != null) {
                winkel += 0.025;
                double r = 20 + 6 * Math.sin(age * 0.01);
                soll = new Vec3d(ziel.getX() + Math.cos(winkel) * r, ziel.getY() + 13 + 4 * Math.sin(age * 0.03), ziel.getZ() + Math.sin(winkel) * r);
                if (echt && --schussPause <= 0 && canSee(ziel)) {
                    schussPause = 25 + random.nextInt(30);
                    Vec3d von = getPos().add(0, -0.4, 0);
                    Vec3d auf = ziel.getEyePos().add(ziel.getVelocity().multiply(6)).add(random.nextGaussian() * 0.8, 0, random.nextGaussian() * 0.8);
                    LaserEntity.schiessen(world, this, von, auf, 2.2f, 6f);
                    world.playSound(null, getX(), getY(), getZ(), ModSounds.LASER, SoundCategory.HOSTILE, 2.5f, 1.2f + random.nextFloat() * 0.3f);
                }
            } else {
                soll = getPos().add(Math.cos(winkel) * 5, 0, Math.sin(winkel) * 5);
                winkel += 0.03;
            }
        }
        Vec3d d = soll.subtract(getPos());
        double l = d.length();
        Vec3d wunsch = l < 0.01 ? Vec3d.ZERO : d.multiply(Math.min(0.9, l * 0.08) / l);
        setVelocity(getVelocity().multiply(0.85).add(wunsch.multiply(0.15)));
        if (age % 50 == 0) world.playSound(null, getX(), getY(), getZ(), ModSounds.UFO, SoundCategory.HOSTILE, 2f, 0.9f + random.nextFloat() * 0.2f);
    }

    @Override
    public void onDeath(DamageSource quelle) {
        super.onDeath(quelle);
        World w = getWorld();
        if (w instanceof ServerWorld sw) {
            boolean zerstoerung = sw.getGameRules().getBoolean(ModRegeln.ZERSTOERUNG);
            sw.createExplosion(this, getX(), getY(), getZ(), 3f, zerstoerung, zerstoerung ? World.ExplosionSourceType.MOB : World.ExplosionSourceType.NONE);
            sw.spawnParticles(ModPartikel.FEUERBALL, getX(), getY(), getZ(), 12, 1, 1, 1, 0.1);
            for (int i = 0; i < 6; i++) {
                TruemmerEntity t = TruemmerEntity.erzeugen(sw, getPos(), ModBloecke.ALIENLEGIERUNG.getDefaultState(),
                        new Vec3d(random.nextGaussian() * 0.4, 0.4 + random.nextDouble() * 0.4, random.nextGaussian() * 0.4), 0.6f);
                if (t != null) t.platzChance(zerstoerung ? 0.8f : 0f);
            }
        }
    }

    @Override
    public boolean isFireImmune() {
        return true;
    }

    @Override
    public boolean cannotDespawn() {
        return true;
    }

    @Override
    public boolean canImmediatelyDespawn(double distance) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return net.minecraft.sound.SoundEvents.BLOCK_ANVIL_LAND;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.DRUCKWELLE;
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 320 * 320;
    }

    public float drehung(float tickDelta) {
        return (age + tickDelta) * 0.12f;
    }
}
