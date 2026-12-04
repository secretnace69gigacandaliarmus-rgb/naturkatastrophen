package de.naturkatastrophen.entity;

import de.naturkatastrophen.ModRegeln;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.FlyingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Zombie-Hubschrauber: ein verrosteter Helikopter mit Zombie am Steuer. Kreist ueber dir, wirft Zombies und
 * TNT ab. Abgeschossen (Pfeile!) stuerzt er trudelnd ab und explodiert.
 */
public class HubschrauberEntity extends FlyingEntity {
    private double winkel;
    private int abwurf = 120;
    private int bombe = 80;
    private boolean abziehen;

    public HubschrauberEntity(EntityType<? extends HubschrauberEntity> type, World world) {
        super(type, world);
        this.setNoGravity(true);
        this.experiencePoints = 40;
        this.winkel = random.nextDouble() * Math.PI * 2;
    }

    public static DefaultAttributeContainer.Builder erstelleAttribute() {
        return MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MAX_HEALTH, 70)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 128).add(EntityAttributes.GENERIC_ARMOR, 8);
    }

    public void abziehen() {
        abziehen = true;
    }

    /** Drehwinkel des Hauptrotors. */
    public float rotor(float tickDelta) {
        return (age + tickDelta) * 1.4f;
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        ServerWorld world = (ServerWorld) getWorld();
        if (age % 30 == 0) world.playSound(null, getX(), getY(), getZ(), ModSounds.HUBSCHRAUBER, SoundCategory.HOSTILE, 6f, 1f);
        if (abziehen) {
            setVelocity(getVelocity().multiply(0.9).add(0.05, 0.08, 0.05));
            if (getY() > world.getTopY() || age > 20 * 60 * 8) discard();
            return;
        }
        PlayerEntity ziel = world.getClosestPlayer(getX(), getY(), getZ(), 128,
                e -> e instanceof PlayerEntity p && !p.isSpectator() && !p.isCreative());
        boolean echt = ziel != null;
        if (ziel == null) ziel = world.getClosestPlayer(getX(), getY(), getZ(), 128, e -> true);
        Vec3d soll;
        if (ziel != null) {
            winkel += 0.012;
            soll = new Vec3d(ziel.getX() + Math.cos(winkel) * 14, ziel.getY() + 20, ziel.getZ() + Math.sin(winkel) * 14);
            double dh = Math.sqrt(Math.pow(ziel.getX() - getX(), 2) + Math.pow(ziel.getZ() - getZ(), 2));
            if (dh < 30) {
                if (--abwurf <= 0) {
                    abwurf = 140 + random.nextInt(60);
                    zombiesAbwerfen(world);
                }
                if (--bombe <= 0) {
                    bombe = 70 + random.nextInt(50);
                    if (echt && world.getGameRules().getBoolean(ModRegeln.ZERSTOERUNG)) {
                        TntEntity tnt = new TntEntity(world, getX(), getY() - 2, getZ(), this);
                        tnt.setFuse(45);
                        tnt.setVelocity(getVelocity().multiply(0.5).add(0, -0.2, 0));
                        world.spawnEntity(tnt);
                        world.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_TNT_PRIMED, SoundCategory.HOSTILE, 2f, 1f);
                    }
                }
            }
            // Blick zum Ziel
            setYaw((float) Math.toDegrees(Math.atan2(-(ziel.getX() - getX()), ziel.getZ() - getZ())));
            bodyYaw = getYaw();
        } else {
            winkel += 0.01;
            soll = getPos().add(Math.cos(winkel) * 4, 0, Math.sin(winkel) * 4);
        }
        Vec3d d = soll.subtract(getPos());
        double l = d.length();
        Vec3d wunsch = l < 0.01 ? Vec3d.ZERO : d.multiply(Math.min(0.55, l * 0.05) / l);
        setVelocity(getVelocity().multiply(0.88).add(wunsch.multiply(0.12)));
        // Abwind wirbelt Staub auf
        if (age % 4 == 0) {
            world.spawnParticles(ModPartikel.STAUB, getX(), getY() - 18, getZ(), 2, 4, 0.5, 4, 0.05);
        }
    }

    private void zombiesAbwerfen(ServerWorld world) {
        int n = 2 + random.nextInt(2);
        for (int i = 0; i < n; i++) {
            InvasionsZombieEntity z = ModEntities.INVASIONS_ZOMBIE.create(world);
            if (z == null) continue;
            z.refreshPositionAndAngles(getX() + random.nextGaussian(), getY() - 2.5, getZ() + random.nextGaussian(), random.nextFloat() * 360, 0);
            z.initialize(world, world.getLocalDifficulty(z.getBlockPos()), SpawnReason.EVENT, null, null);
            z.ausruesten(random.nextInt(4));
            z.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 200, 0));
            world.spawnEntity(z);
        }
        world.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_ZOMBIE_AMBIENT, SoundCategory.HOSTILE, 3f, 0.6f);
    }

    @Override
    public void onDeath(DamageSource quelle) {
        super.onDeath(quelle);
        if (getWorld() instanceof ServerWorld sw) {
            boolean z = sw.getGameRules().getBoolean(ModRegeln.ZERSTOERUNG);
            sw.createExplosion(this, getX(), getY(), getZ(), 4f, z, z ? World.ExplosionSourceType.MOB : World.ExplosionSourceType.NONE);
            sw.spawnParticles(ModPartikel.FEUERBALL, getX(), getY(), getZ(), 16, 1.5, 1, 1.5, 0.1);
            for (int i = 0; i < 8; i++) {
                TruemmerEntity t = TruemmerEntity.erzeugen(sw, getPos(), i < 3 ? Blocks.IRON_BLOCK.getDefaultState()
                        : Blocks.BLACKSTONE.getDefaultState(), new Vec3d(random.nextGaussian() * 0.5, 0.3 + random.nextDouble() * 0.4,
                        random.nextGaussian() * 0.5), 0.6f);
                if (t != null) t.platzChance(0f).schaden(1.5f);
            }
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient && getHealth() < getMaxHealth() * 0.4f && age % 2 == 0) {
            getWorld().addParticle(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 0, 0.1, 0);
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
        return SoundEvents.BLOCK_ANVIL_LAND;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.DRUCKWELLE;
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 320 * 320;
    }
}
