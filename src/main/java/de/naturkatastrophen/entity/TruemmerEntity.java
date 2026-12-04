package de.naturkatastrophen.entity;

import de.naturkatastrophen.ModRegeln;
import de.naturkatastrophen.physik.Kraftfelder;
import de.naturkatastrophen.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Ein fliegendes Truemmerteil (Block, Ast, Felsbrocken) mit echter Physik: Schwerkraft, Luftwiderstand und
 * die Kraftfelder der Katastrophen (Wirbel, Sog, Auftrieb). Prallt es auf, zerbricht es oder bleibt liegen;
 * Wesen, die es trifft, werden verletzt und weggestossen.
 */
public class TruemmerEntity extends Entity {
    private static final TrackedData<BlockState> BLOCK =
            DataTracker.registerData(TruemmerEntity.class, TrackedDataHandlerRegistry.BLOCK_STATE);
    private static final TrackedData<Float> GROESSE =
            DataTracker.registerData(TruemmerEntity.class, TrackedDataHandlerRegistry.FLOAT);

    /** Hoechstzahl gleichzeitig fliegender Teile (Leistung). */
    public static final int MAXIMUM = 450;
    private static final List<TruemmerEntity> ALLE = new ArrayList<>();

    private int leben;
    private int maxLeben = 900;
    private float platzChance = 0.35f;
    private float schaden = 1f;
    private boolean huepfen;
    private int ruhig;
    private int trefferPause;

    public TruemmerEntity(EntityType<? extends TruemmerEntity> type, World world) {
        super(type, world);
    }

    /** Erzeugt ein Truemmerteil (oder null, wenn schon zu viele fliegen). */
    @Nullable
    public static TruemmerEntity erzeugen(ServerWorld world, Vec3d pos, BlockState block, Vec3d v, float groesse) {
        ALLE.removeIf(Entity::isRemoved);
        if (ALLE.size() >= MAXIMUM) return null;
        TruemmerEntity t = ModEntities.TRUEMMER.create(world);
        if (t == null) return null;
        t.setBlock(block);
        t.setGroesse(groesse);
        t.setPosition(pos);
        t.setVelocity(v);
        world.spawnEntity(t);
        ALLE.add(t);
        return t;
    }

    public static int anzahl() {
        ALLE.removeIf(Entity::isRemoved);
        return ALLE.size();
    }

    public TruemmerEntity platzChance(float p) {
        this.platzChance = p;
        return this;
    }

    public TruemmerEntity schaden(float s) {
        this.schaden = s;
        return this;
    }

    /** Felsbrocken: springt am Boden weiter statt zu zerbrechen. */
    public TruemmerEntity huepfend() {
        this.huepfen = true;
        return this;
    }

    public TruemmerEntity maxLeben(int t) {
        this.maxLeben = t;
        return this;
    }

    public void setBlock(BlockState s) {
        this.dataTracker.set(BLOCK, s);
    }

    public BlockState getBlock() {
        return this.dataTracker.get(BLOCK);
    }

    public void setGroesse(float g) {
        this.dataTracker.set(GROESSE, g);
        calculateDimensions();
    }

    public float getGroesse() {
        return this.dataTracker.get(GROESSE);
    }

    @Override
    public EntityDimensions getDimensions(EntityPose pose) {
        return super.getDimensions(pose).scaled(Math.max(0.3f, getGroesse() * 0.85f));
    }

    @Override
    public void onTrackedDataSet(TrackedData<?> data) {
        super.onTrackedDataSet(data);
        if (GROESSE.equals(data)) calculateDimensions();
    }

    @Override
    protected void initDataTracker() {
        this.dataTracker.startTracking(BLOCK, Blocks.STONE.getDefaultState());
        this.dataTracker.startTracking(GROESSE, 1f);
    }

    @Override
    public void tick() {
        super.tick();
        World w = getWorld();
        if (w.isClient) return;
        ServerWorld world = (ServerWorld) w;
        leben++;
        if (trefferPause > 0) trefferPause--;

        Vec3d v = getVelocity();
        Kraftfelder.Wirkung f = Kraftfelder.an(world, getPos(), v);
        if (f.verschluckt()) {
            world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, getBlock()), getX(), getY(), getZ(),
                    6, 0.2, 0.2, 0.2, 0.05);
            discard();
            return;
        }
        v = v.add(f.beschleunigung());
        if (!f.schwerelos()) v = v.add(0, -0.05, 0);
        v = v.multiply(f.imFeld() ? f.daempfung() : 0.985);
        double tempo = v.length();
        if (tempo > 3.5) v = v.multiply(3.5 / tempo);
        setVelocity(v);
        move(MovementType.SELF, getVelocity());

        // Wesen treffen
        if (tempo > 0.35 && trefferPause == 0) {
            for (Entity e : world.getOtherEntities(this, getBoundingBox().expand(0.35),
                    e -> e instanceof LivingEntity && !e.isSpectator())) {
                float dmg = (float) (schaden * Math.min(14, tempo * 6 * Math.max(0.6, getGroesse())));
                e.damage(world.getDamageSources().fallingBlock(this), dmg);
                e.addVelocity(v.x * 0.5, 0.25 + Math.max(0, v.y) * 0.3, v.z * 0.5);
                e.velocityModified = true;
                trefferPause = 10;
            }
        }

        boolean aufprall = horizontalCollision || (verticalCollision && v.y < 0);
        if (aufprall) {
            if (huepfen && tempo > 0.25) {
                // Felsbrocken springt weiter: abprallen mit Energieverlust
                Vec3d neu = getVelocity();
                double vy = verticalCollision ? Math.abs(v.y) * 0.42 : neu.y;
                double vx = horizontalCollision ? -v.x * 0.35 : v.x * 0.88;
                double vz = horizontalCollision ? -v.z * 0.35 : v.z * 0.88;
                setVelocity(vx, vy, vz);
                staubwolke(world, 4);
                if (tempo > 0.6) world.playSound(null, getBlockPos(), getBlock().getSoundGroup().getBreakSound(),
                        SoundCategory.BLOCKS, 2f, 0.6f);
            } else if (f.imFeld() && f.beschleunigung().y > 0.02 && leben < maxLeben) {
                // im Wirbel: schrammt ueber den Boden und wird wieder hochgerissen
                setVelocity(getVelocity().add(0, 0.25, 0));
            } else {
                landen(world, tempo);
                return;
            }
        }
        if (isOnGround() && tempo < 0.08) {
            if (++ruhig > 20) {
                landen(world, 0);
                return;
            }
        } else {
            ruhig = 0;
        }
        if (leben > maxLeben || getY() < world.getBottomY()) landen(world, tempo);
    }

    private void staubwolke(ServerWorld world, int n) {
        world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, getBlock()), getX(), getY(), getZ(),
                n * (int) Math.max(1, getGroesse() * 2), 0.3 * getGroesse(), 0.2, 0.3 * getGroesse(), 0.1);
    }

    /** Liegen bleiben (als Block) oder zerschellen. */
    private void landen(ServerWorld world, double tempo) {
        boolean zerstoerung = world.getGameRules().getBoolean(ModRegeln.ZERSTOERUNG);
        BlockState s = getBlock();
        if (zerstoerung && tempo < 1.1 && random.nextFloat() < platzChance) {
            int r = getGroesse() > 1.6f ? 1 : 0;
            BlockPos mitte = getBlockPos();
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = 0; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (r > 0 && dx * dx + dy * dy + dz * dz > 2) continue;
                        BlockPos p = mitte.add(dx, dy, dz);
                        if (world.getBlockState(p).isReplaceable() && world.getBlockEntity(p) == null) {
                            world.setBlockState(p, s);
                        }
                    }
                }
            }
        }
        staubwolke(world, 6);
        world.playSound(null, getBlockPos(), s.getSoundGroup().getBreakSound(), SoundCategory.BLOCKS,
                1.2f + getGroesse(), 0.8f);
        discard();
    }

    @Override
    public boolean shouldRender(double distance) {
        return distance < 256 * 256;
    }

    @Override
    public boolean shouldSave() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {}

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {}

    @Override
    public Packet<ClientPlayPacketListener> createSpawnPacket() {
        return new EntitySpawnS2CPacket(this);
    }
}
