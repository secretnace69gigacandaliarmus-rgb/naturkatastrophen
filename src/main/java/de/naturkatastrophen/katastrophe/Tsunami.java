package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.util.Fx;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Tsunami: eine Wasserwand aus echten Wasserbloecken rollt vom Meer aufs Land.
 * Das Wasser wird hinter der Welle wieder entfernt, damit die Welt nicht dauerhaft ueberflutet wird.
 */
public class Tsunami extends Katastrophe {
    /** Setzen ohne Nachbar-Updates, damit das Wellenwasser nicht unkontrolliert fliesst. */
    private static final int FLAGS_SETZEN = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.MOVED;
    /** Entfernen mit Updates, damit Restwasser von selbst abfliesst. */
    private static final int FLAGS_ENTFERNEN = Block.NOTIFY_ALL;

    private static final int START = -56;      // Start 56 Bloecke Richtung Meer
    private static final int ENDE = 34;        // laeuft 34 Bloecke ins Land
    private static final int DICKE = 5;        // Wellendicke in Bloecken
    private static final int HALBE_BREITE = 28;
    private static final double TEMPO = 0.4;   // Bloecke pro Tick

    private final BlockPos zentrum;
    private final int dirX, dirZ, querX, querZ;
    private final int pegel;
    private final int maxHoehe;
    private final boolean zerstoeren;

    private double front = START;
    private int letzterSchritt = START - 1;
    private final ArrayDeque<List<BlockPos>> scheiben = new ArrayDeque<>();

    public Tsunami(ServerWorld world, BlockPos zentrum, Direction laufrichtung, int pegel) {
        super(world);
        this.zentrum = zentrum;
        this.dirX = laufrichtung.getOffsetX();
        this.dirZ = laufrichtung.getOffsetZ();
        this.querX = -dirZ;
        this.querZ = dirX;
        this.pegel = pegel;
        this.maxHoehe = 9 + random.nextInt(5);
        this.zerstoeren = zerstoerungAn();
    }

    @Override
    protected void tickIntern() {
        if (letzterSchritt < ENDE) {
            front += TEMPO;
            int schritt = MathHelper.floor(front);
            while (letzterSchritt < schritt && letzterSchritt < ENDE) {
                letzterSchritt++;
                scheibeSetzen(letzterSchritt);
                while (scheiben.size() > DICKE) scheibeEntfernen(scheiben.pollFirst());
            }
            gischt();
            mitreissen();
        } else {
            // Welle laeuft aus
            if (scheiben.isEmpty()) {
                super.stoppen();
                return;
            }
            if (alter % 3 == 0) scheibeEntfernen(scheiben.pollFirst());
        }
    }

    private int hoeheBei(int schritt, int quer) {
        double h = schritt <= 0 ? maxHoehe : maxHoehe - (maxHoehe - 2) * (schritt / (double) ENDE);
        double rand = Math.abs(quer) / (double) HALBE_BREITE;
        h *= 1.0 - 0.6 * rand * rand * rand; // an den Seiten flacher
        return Math.max(1, (int) Math.round(h));
    }

    private void scheibeSetzen(int schritt) {
        List<BlockPos> gesetzt = new ArrayList<>();
        BlockState wasser = Blocks.WATER.getDefaultState();
        for (int q = -HALBE_BREITE; q <= HALBE_BREITE; q++) {
            int x = zentrum.getX() + dirX * schritt + querX * q;
            int z = zentrum.getZ() + dirZ * schritt + querZ * q;
            if (!Fx.geladen(world, x, z)) continue;

            int oben = pegel + hoeheBei(schritt, q);
            for (int y = pegel - 4; y < oben; y++) {
                BlockPos p = new BlockPos(x, y, z);
                BlockState s = world.getBlockState(p);
                if (!s.isAir()) {
                    if (zerstoeren && wegspuelbar(p, s)) {
                        world.breakBlock(p, false);
                    } else {
                        continue;
                    }
                }
                world.setBlockState(p, wasser, FLAGS_SETZEN);
                gesetzt.add(p);
            }
        }
        scheiben.addLast(gesetzt);
    }

    /** Pflanzen, Laub, Fackeln, Glas usw. werden weggespuelt, feste Bloecke nicht. */
    private boolean wegspuelbar(BlockPos p, BlockState s) {
        if (!s.getFluidState().isEmpty() || world.getBlockEntity(p) != null) return false;
        if (s.isReplaceable() || s.isIn(BlockTags.LEAVES) || s.isIn(BlockTags.FLOWERS)
                || s.isIn(BlockTags.CROPS) || s.isIn(BlockTags.SAPLINGS)) {
            return true;
        }
        float h = s.getHardness(world, p);
        return h >= 0 && h <= 0.35f;
    }

    private void scheibeEntfernen(List<BlockPos> scheibe) {
        if (scheibe == null) return;
        for (BlockPos p : scheibe) {
            BlockState s = world.getBlockState(p);
            if (s.isOf(Blocks.WATER) && s.getFluidState().isStill()) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), FLAGS_ENTFERNEN);
            }
        }
    }

    private void gischt() {
        double fx = zentrum.getX() + 0.5 + dirX * front;
        double fz = zentrum.getZ() + 0.5 + dirZ * front;
        for (int i = 0; i < 8; i++) {
            int q = random.nextInt(HALBE_BREITE * 2 + 1) - HALBE_BREITE;
            double px = fx + querX * q, pz = fz + querZ * q;
            double py = pegel + hoeheBei(MathHelper.floor(front), q) + 0.2;
            Fx.partikel(world, ParticleTypes.SPLASH, px, py, pz, 12, 0.8, 0.3, 0.8, 0.3);
            Fx.partikel(world, ParticleTypes.CLOUD, px + dirX, py - 0.5, pz + dirZ, 2, 0.6, 0.4, 0.6, 0.02);
            Fx.partikel(world, ParticleTypes.FALLING_WATER, px + dirX * 1.2, py - 1, pz + dirZ * 1.2,
                    6, 0.6, 1.5, 0.6, 0.0);
        }
        if (alter % 8 == 0) Fx.ton(world, fx, pegel + 4, fz, SoundEvents.ENTITY_GENERIC_SPLASH, 5f, 0.5f);
        if (alter % 12 == 0) Fx.ton(world, fx, pegel + 4, fz, SoundEvents.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 4f, 0.5f);
        if (alter % 30 == 0) Fx.ton(world, fx, pegel + 4, fz, SoundEvents.WEATHER_RAIN_ABOVE, 6f, 0.5f);
    }

    private void mitreissen() {
        double weite = Math.abs(START) + HALBE_BREITE + 10;
        double cx = zentrum.getX() + 0.5, cz = zentrum.getZ() + 0.5;
        Box box = new Box(cx - weite, pegel - 10, cz - weite, cx + weite, pegel + maxHoehe + 6, cz + weite);
        for (Entity e : world.getOtherEntities(null, box, e -> !e.isSpectator())) {
            double rx = e.getX() - cx, rz = e.getZ() - cz;
            double laengs = rx * dirX + rz * dirZ;
            double quer = rx * querX + rz * querZ;
            if (Math.abs(quer) > HALBE_BREITE + 1) continue;
            if (laengs < front - DICKE - 1 || laengs > front + 1.5) continue;

            schubsen(e, dirX * 0.22, 0.03, dirZ * 0.22);
            Vec3d v = e.getVelocity();
            double horizontal = Math.sqrt(v.x * v.x + v.z * v.z);
            if (horizontal > 1.1) e.setVelocity(v.x * 1.1 / horizontal, v.y, v.z * 1.1 / horizontal);

            if (e instanceof LivingEntity && alter % 20 == 0) {
                e.damage(world.getDamageSources().drown(), 1.5f);
            }
        }
    }

    @Override
    public void stoppen() {
        while (!scheiben.isEmpty()) scheibeEntfernen(scheiben.pollFirst());
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return Typ.TSUNAMI;
    }

    @Override
    public Vec3d getPosition() {
        return new Vec3d(zentrum.getX() + dirX * front, pegel, zentrum.getZ() + dirZ * front);
    }
}
