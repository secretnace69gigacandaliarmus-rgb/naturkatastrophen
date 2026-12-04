package de.naturkatastrophen.entity;

import de.naturkatastrophen.ModRegeln;
import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModSounds;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Ein Invasions-Zombie, der dich ausspielt: er baut sich Saeulen und Bruecken zu dir hoch (Baumeister),
 * graebt sich durch Waende und Boeden (Graeber), sprengt sich mit TNT durch (Sprengmeister) oder springt dich
 * aus mehreren Metern Entfernung an (Springer). Alle klettern uebereinander, wenn du hoeher stehst, brennen
 * nicht in der Sonne und spueren dich auf grosse Entfernung.
 */
public class InvasionsZombieEntity extends ZombieEntity {
    public static final int GRAEBER = 0, BAUMEISTER = 1, SPRENGMEISTER = 2, SPRINGER = 3;
    private static final TrackedData<Integer> ART = DataTracker.registerData(InvasionsZombieEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> ZUENDER = DataTracker.registerData(InvasionsZombieEntity.class, TrackedDataHandlerRegistry.INTEGER);

    private Vec3d letztePos = Vec3d.ZERO;
    private int fest;
    private int sprungPause;
    private int baupause;
    private BlockPos grabPos;
    private float grabFortschritt;
    private boolean zerfallen;

    public InvasionsZombieEntity(EntityType<? extends InvasionsZombieEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 8;
    }

    public static DefaultAttributeContainer.Builder erstelleAttribute() {
        return ZombieEntity.createZombieAttributes().add(EntityAttributes.GENERIC_FOLLOW_RANGE, 80)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.27).add(EntityAttributes.GENERIC_MAX_HEALTH, 24)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 4);
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        dataTracker.startTracking(ART, GRAEBER);
        dataTracker.startTracking(ZUENDER, -1);
    }

    public int getArt() {
        return dataTracker.get(ART);
    }

    public int getZuender() {
        return dataTracker.get(ZUENDER);
    }

    /** Setzt die Rolle und die passende Ausruestung. */
    public void ausruesten(int art) {
        dataTracker.set(ART, art);
        switch (art) {
            case GRAEBER -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_PICKAXE));
            case BAUMEISTER -> equipStack(EquipmentSlot.MAINHAND, new ItemStack(ModBloecke.FAULGEROELL));
            case SPRENGMEISTER -> {
                equipStack(EquipmentSlot.HEAD, new ItemStack(Items.TNT));
                equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.FLINT_AND_STEEL));
            }
            default -> {
                var speed = getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
                if (speed != null) speed.setBaseValue(0.34);
            }
        }
        for (EquipmentSlot s : EquipmentSlot.values()) setEquipmentDropChance(s, 0f);
    }

    @Override
    protected boolean burnsInDaylight() {
        return false;
    }

    @Override
    public boolean cannotDespawn() {
        return true;
    }

    @Override
    public boolean canImmediatelyDespawn(double distance) {
        return false;
    }

    /** Am Ende der Invasion zerfallen die Zombies zu Staub. */
    public void zerfallen() {
        zerfallen = true;
    }

    private boolean zerstoerung() {
        return getWorld().getGameRules().getBoolean(ModRegeln.ZERSTOERUNG);
    }

    @Override
    protected void mobTick() {
        super.mobTick();
        ServerWorld world = (ServerWorld) getWorld();
        if (zerfallen) {
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 6, 0.3, 0.6, 0.3, 0.02);
            if (random.nextInt(10) == 0) discard();
            return;
        }
        if (sprungPause > 0) sprungPause--;
        if (baupause > 0) baupause--;

        LivingEntity ziel = getTarget();
        if (ziel == null || !ziel.isAlive()) {
            PlayerEntity p = world.getClosestPlayer(getX(), getY(), getZ(), 80,
                    e -> e instanceof PlayerEntity pl && !pl.isSpectator() && !pl.isCreative());
            if (p != null) setTarget(p);
            ziel = p;
        }
        if (ziel == null) return;
        if (getNavigation().isIdle() || age % 20 == 0) getNavigation().startMovingTo(ziel, 1.1);

        double dx = ziel.getX() - getX(), dz = ziel.getZ() - getZ();
        double dh = Math.sqrt(dx * dx + dz * dz);
        double dy = ziel.getY() - getY();
        Direction richtung = Direction.getFacing(dx, 0, dz);

        if (age % 20 == 0) {
            fest = getPos().distanceTo(letztePos) < 0.7 && dh > 1.6 ? fest + 20 : 0;
            letztePos = getPos();
        }

        // Zuender laeuft: blinken, zischen, dann Explosion
        int zuender = getZuender();
        if (zuender >= 0) {
            getNavigation().stop();
            if (zuender % 10 == 0) world.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_TNT_PRIMED, SoundCategory.HOSTILE, 1.5f, 1f);
            if (zuender == 0) {
                boolean z = zerstoerung();
                world.createExplosion(this, getX(), getY() + 0.5, getZ(), 3.2f, false,
                        z ? World.ExplosionSourceType.MOB : World.ExplosionSourceType.NONE);
                discard();
                return;
            }
            dataTracker.set(ZUENDER, zuender - 1);
            return;
        }

        int art = getArt();
        // Springer: werfen sich aus mehreren Metern auf dich
        if (art == SPRINGER && isOnGround() && sprungPause == 0 && dh > 2.5 && dh < 9 && Math.abs(dy) < 4 && canSee(ziel)) {
            double f = Math.min(1.25, dh / 6.5);
            setVelocity(dx / dh * f * 0.9, 0.5 + Math.max(0, dy) * 0.08, dz / dh * f * 0.9);
            velocityModified = true;
            sprungPause = 45 + random.nextInt(30);
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_ZOMBIE_AMBIENT, SoundCategory.HOSTILE, 1.5f, 0.7f);
        }
        if (art == SPRINGER && !isOnGround() && squaredDistanceTo(ziel) < 2.5 && sprungPause > 30) {
            tryAttack(ziel);
            ziel.addVelocity(dx / Math.max(0.1, dh) * 0.6, 0.25, dz / Math.max(0.1, dh) * 0.6);
            ziel.velocityModified = true;
        }

        // Zombiepyramide: wer an einem anderen Zombie haengt und das Ziel hoeher ist, klettert auf ihn drauf
        if (dy > 1.2 && horizontalCollision) {
            var nachbarn = world.getEntitiesByClass(ZombieEntity.class, getBoundingBox().expand(0.9, 0.5, 0.9), z -> z != this);
            if (!nachbarn.isEmpty()) {
                setVelocity(getVelocity().x + dx / Math.max(0.1, dh) * 0.08, 0.48, getVelocity().z + dz / Math.max(0.1, dh) * 0.08);
                velocityModified = true;
            }
        }

        boolean darf = zerstoerung();
        // Baumeister: Saeule hoch, Bruecke ueber Abgruende
        if (art == BAUMEISTER && darf && baupause == 0) {
            if (dy > 2.2 && dh < 5 && isOnGround()) {
                jumpTo();
                baupause = 9;
            } else if (dy > 2.2 && dh < 5 && getVelocity().y < 0.1 && !isOnGround()) {
                BlockPos unter = getBlockPos();
                if (world.getBlockState(unter).isAir() && world.getBlockState(unter.down()).isAir() == false) {
                    setzeBlock(world, unter);
                    setPosition(getX(), unter.getY() + 1.02, getZ());
                    baupause = 8;
                }
            } else if (dh > 2 && isOnGround() && dy > -3) {
                BlockPos vorne = getBlockPos().offset(richtung).down();
                if (world.getBlockState(vorne).isAir() && world.getBlockState(vorne.down()).isAir()) {
                    setzeBlock(world, vorne);
                    baupause = 6;
                }
            }
        }

        // Graeber (und alle anderen, wenn sie feststecken): durch Bloecke graben
        boolean graben = art == GRAEBER ? (fest >= 20 || horizontalCollision || dy < -2.5) : fest >= 60;
        if (graben && darf && art != SPRENGMEISTER) {
            BlockPos ziel2;
            if (dy < -2.5 && dh < 3) ziel2 = getBlockPos().down();
            else if (dy > 1.5 && dh < 2.5) ziel2 = getBlockPos().up(2);
            else {
                BlockPos fuss = getBlockPos().offset(richtung);
                ziel2 = !world.getBlockState(fuss.up()).isAir() ? fuss.up() : fuss;
            }
            graben(world, ziel2, art == GRAEBER ? 1f : 0.45f);
        } else if (grabPos != null) {
            world.setBlockBreakingInfo(getId(), grabPos, -1);
            grabPos = null;
            grabFortschritt = 0;
        }

        // Sprengmeister: steckt er fest oder ist nah dran, zuendet er seine Ladung
        if (art == SPRENGMEISTER && (fest >= 40 || (dh < 3 && Math.abs(dy) < 3) || (horizontalCollision && fest >= 20))) {
            dataTracker.set(ZUENDER, 40);
            world.playSound(null, getX(), getY(), getZ(), SoundEvents.ENTITY_CREEPER_PRIMED, SoundCategory.HOSTILE, 1.5f, 0.6f);
        }
    }

    private void jumpTo() {
        setVelocity(getVelocity().x * 0.2, 0.42, getVelocity().z * 0.2);
        velocityModified = true;
    }

    private void setzeBlock(ServerWorld world, BlockPos p) {
        if (world.getBlockEntity(p) != null || !world.getBlockState(p).isReplaceable()) return;
        BlockState s = ModBloecke.FAULGEROELL.getDefaultState();
        world.setBlockState(p, s);
        world.playSound(null, p, s.getSoundGroup().getPlaceSound(), SoundCategory.HOSTILE, 1f, 0.8f);
        swingHand(net.minecraft.util.Hand.MAIN_HAND);
    }

    private void graben(ServerWorld world, BlockPos p, float tempo) {
        BlockState s = world.getBlockState(p);
        float haerte = s.getHardness(world, p);
        if (s.isAir() || haerte < 0 || haerte > 20 || world.getBlockEntity(p) != null || !s.getFluidState().isEmpty()) {
            if (grabPos != null) world.setBlockBreakingInfo(getId(), grabPos, -1);
            grabPos = null;
            return;
        }
        if (!p.equals(grabPos)) {
            if (grabPos != null) world.setBlockBreakingInfo(getId(), grabPos, -1);
            grabPos = p;
            grabFortschritt = 0;
        }
        grabFortschritt += tempo / (haerte * 14f + 6f);
        if (age % 4 == 0) {
            swingHand(net.minecraft.util.Hand.MAIN_HAND);
            world.playSound(null, p, s.getSoundGroup().getHitSound(), SoundCategory.HOSTILE, 0.8f, 0.8f);
        }
        world.setBlockBreakingInfo(getId(), p, MathHelper.clamp((int) (grabFortschritt * 10), 0, 9));
        if (grabFortschritt >= 1) {
            world.setBlockBreakingInfo(getId(), p, -1);
            world.breakBlock(p, false, this);
            grabPos = null;
            grabFortschritt = 0;
            fest = 0;
        }
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt) {
        super.writeCustomDataToNbt(nbt);
        nbt.putInt("Art", getArt());
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        dataTracker.set(ART, nbt.getInt("Art"));
    }

    @Override
    public void playAmbientSound() {
        super.playAmbientSound();
        if (random.nextInt(8) == 0) getWorld().playSound(null, getX(), getY(), getZ(), ModSounds.HORDE, SoundCategory.HOSTILE, 0.8f, 1f);
    }
}
