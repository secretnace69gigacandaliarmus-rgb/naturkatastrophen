package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.TruemmerEntity;
import de.naturkatastrophen.physik.Kraftfeld;
import de.naturkatastrophen.physik.Kraftfelder;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Derecho: eine hunderte Kilometer lange Gewitterlinie mit einer gigantischen Boeenwalze (Shelf Cloud) an der
 * Front. Dahinter Orkan aus einer Richtung: Waelder werden flachgelegt (die Baeume fallen alle in Windrichtung),
 * Daecher fliegen davon, Starkregen und Blitze.
 */
public class Derecho extends Katastrophe implements Kraftfeld {
    private static final float RADIUS = 260f;
    private static final double TEMPO = 0.55;
    private double x, z;
    private final double dirX, dirZ;
    private final int dauer;

    public Derecho(ServerWorld world, Vec3d ziel, double winkel) {
        super(world);
        this.dirX = Math.cos(winkel);
        this.dirZ = Math.sin(winkel);
        // die Boeenwalze (Vorderkante der Zelle) beginnt 140 Bloecke vor dem Spieler
        this.x = ziel.x - dirX * (RADIUS + 140);
        this.z = ziel.z - dirZ * (RADIUS + 140);
        this.dauer = (int) ((RADIUS * 2 + 300) / TEMPO);
        wetter(WetterTyp.BOEENWALZE, x, z, RADIUS).extra = 1f;
        Kraftfelder.hinzufuegen(this);
        voegelFliehen(ziel, 4);
    }

    @Override
    protected void tickIntern() {
        x += dirX * TEMPO;
        z += dirZ * TEMPO;
        float s = MathHelper.clamp(alter / 120f, 0, 1) * MathHelper.clamp((dauer - alter) / 200f, 0, 1);
        if (wetter != null) {
            wetter.setzen(x, z, s);
            wetter.wind(dirX * 0.75, dirZ * 0.75);
        }
        if (alter >= dauer) {
            stoppen();
            return;
        }
        for (ServerPlayerEntity sp : world.getPlayers(p -> !p.isSpectator())) {
            float f = wetter != null ? wetter.einfluss(sp.getX(), sp.getZ()) : 0;
            double vorne = frontAbstand(sp.getPos());
            if (vorne > -60 && vorne < 40 && alter % 3 == 0) Fx.wackeln(world, sp.getPos(), 5, 0.25f, ModNetz.ART_SONSTIGES);
            if (vorne > 0 && vorne < 25 && alter % 80 == 0) Fx.ton(world, sp.getX(), sp.getY() + 10, sp.getZ(), ModSounds.HURRIKAN, 6f, 0.8f);
            if (f < 0.2f) continue;
            if (!(sp.getAbilities().flying)) Fx.windSchieben(sp, dirX * 0.7 * f, dirZ * 0.7 * f, 0.12);
            if (random.nextInt(90) == 0) blitz(sp);
            if (zerstoerungAn()) {
                for (int i = 0; i < (int) (14 * f); i++) {
                    BlockPos p = zufallsOberflaeche(sp.getPos(), 55);
                    if (p != null && wetter != null && wetter.einfluss(p.getX(), p.getZ()) > 0.3f) sturm(p);
                }
            }
        }
        if (alter % 5 == 0) {
            for (Entity e : world.getOtherEntities(null, new net.minecraft.util.math.Box(x - RADIUS, world.getBottomY(), z - RADIUS,
                    x + RADIUS, world.getTopY(), z + RADIUS), e -> !(e instanceof ServerPlayerEntity) && !(e instanceof TruemmerEntity))) {
                if (wetter != null && wetter.einfluss(e.getX(), e.getZ()) > 0.3f) Fx.windSchieben(e, dirX * 0.6, dirZ * 0.6, 0.3);
            }
        }
    }

    /** Wie weit die Stelle schon hinter der Front liegt (positiv = im Sturm). */
    private double frontAbstand(Vec3d p) {
        double rx = p.x - x, rz = p.z - z;
        return RADIUS - (rx * dirX + rz * dirZ);
    }

    private void sturm(BlockPos p) {
        BlockState s = world.getBlockState(p);
        if (s.isIn(BlockTags.LEAVES)) {
            BlockPos stamm = stammSuchen(p);
            if (stamm != null && random.nextInt(3) == 0) baumFaellen(stamm);
            else if (random.nextInt(3) == 0) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
        } else if (s.isIn(BlockTags.WOODEN_SLABS) || s.isIn(BlockTags.WOODEN_STAIRS) || s.isIn(BlockTags.PLANKS)
                || s.isIn(BlockTags.WOOL) || s.isOf(Blocks.GLASS) || s.isIn(BlockTags.WOODEN_FENCES)) {
            if (random.nextInt(4) == 0 && world.getBlockEntity(p) == null) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                TruemmerEntity t = TruemmerEntity.erzeugen(world, Vec3d.ofCenter(p), s, new Vec3d(dirX * 0.6, 0.35, dirZ * 0.6), 0.9f);
                if (t != null) t.platzChance(0.4f);
            }
        } else if (s.isReplaceable() || s.isIn(BlockTags.FLOWERS) || s.isIn(BlockTags.CROPS)) {
            if (!s.isAir() && s.getFluidState().isEmpty() && random.nextInt(3) == 0) {
                world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
        }
    }

    @Nullable
    private BlockPos stammSuchen(BlockPos laub) {
        for (int i = 0; i < 10; i++) {
            BlockPos q = laub.add(random.nextInt(5) - 2, -random.nextInt(6), random.nextInt(5) - 2);
            if (world.getBlockState(q).isIn(BlockTags.LOGS)) {
                while (world.getBlockState(q.down()).isIn(BlockTags.LOGS)) q = q.down();
                return q;
            }
        }
        return null;
    }

    /** Der Baum knickt um und liegt danach in Windrichtung am Boden. */
    private void baumFaellen(BlockPos fuss) {
        Set<BlockPos> baum = new HashSet<>();
        ArrayDeque<BlockPos> offen = new ArrayDeque<>();
        offen.add(fuss);
        List<BlockState> staemme = new ArrayList<>();
        while (!offen.isEmpty() && baum.size() < 160) {
            BlockPos p = offen.poll();
            if (!baum.add(p)) continue;
            for (Direction d : Direction.values()) {
                BlockPos n = p.offset(d);
                if (baum.contains(n) || Math.abs(n.getX() - fuss.getX()) > 6 || Math.abs(n.getZ() - fuss.getZ()) > 6) continue;
                BlockState st = world.getBlockState(n);
                if (st.isIn(BlockTags.LOGS) || st.isIn(BlockTags.LEAVES)) offen.add(n);
            }
        }
        int hoehe = 0;
        BlockState stammArt = null;
        for (BlockPos p : baum) {
            BlockState st = world.getBlockState(p);
            if (st.isIn(BlockTags.LOGS) && p.getX() == fuss.getX() && p.getZ() == fuss.getZ()) {
                hoehe = Math.max(hoehe, p.getY() - fuss.getY() + 1);
                stammArt = st;
            }
            world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            if (st.isIn(BlockTags.LEAVES) && random.nextInt(12) == 0) {
                TruemmerEntity t = TruemmerEntity.erzeugen(world, Vec3d.ofCenter(p), st, new Vec3d(dirX * 0.7, 0.2, dirZ * 0.7), 0.8f);
                if (t != null) t.platzChance(0.05f).schaden(0.3f);
            }
        }
        if (stammArt == null) return;
        // umgestuerzter Stamm liegend in Windrichtung
        Direction.Axis achse = Math.abs(dirX) > Math.abs(dirZ) ? Direction.Axis.X : Direction.Axis.Z;
        int sx = achse == Direction.Axis.X ? (int) Math.signum(dirX) : 0;
        int sz = achse == Direction.Axis.Z ? (int) Math.signum(dirZ) : 0;
        BlockState liegend = stammArt.contains(PillarBlock.AXIS) ? stammArt.with(PillarBlock.AXIS, achse) : stammArt;
        for (int i = 1; i <= hoehe; i++) {
            int bx = fuss.getX() + sx * i, bz = fuss.getZ() + sz * i;
            if (!Fx.geladen(world, bx, bz)) break;
            BlockPos p = new BlockPos(bx, Fx.grundY(world, bx, bz), bz);
            if (world.getBlockState(p).isReplaceable()) world.setBlockState(p, liegend, Block.NOTIFY_LISTENERS);
        }
        world.playSound(null, fuss, net.minecraft.sound.SoundEvents.BLOCK_WOOD_BREAK, net.minecraft.sound.SoundCategory.BLOCKS, 3f, 0.5f);
    }

    private void blitz(ServerPlayerEntity sp) {
        LightningEntity b = EntityType.LIGHTNING_BOLT.create(world);
        if (b == null) return;
        double a = random.nextDouble() * Math.PI * 2, d = 25 + random.nextDouble() * 60;
        int bx = MathHelper.floor(sp.getX() + Math.cos(a) * d), bz = MathHelper.floor(sp.getZ() + Math.sin(a) * d);
        if (!Fx.geladen(world, bx, bz)) return;
        b.refreshPositionAfterTeleport(bx + 0.5, Fx.bodenY(world, bx, bz), bz + 0.5);
        b.setCosmetic(!zerstoerungAn() || random.nextInt(3) > 0);
        world.spawnEntity(b);
    }

    // ------------------------------------------------------------ Kraftfeld: Truemmer fliegen mit dem Wind

    @Nullable
    @Override
    public Vec3d beschleunigung(Vec3d pos, Vec3d v) {
        if (wetter == null) return null;
        float f = wetter.einfluss(pos.x, pos.z);
        if (f < 0.1f) return null;
        return new Vec3d((dirX * 0.9 * f - v.x) * 0.06, 0.012 * f, (dirZ * 0.9 * f - v.z) * 0.06);
    }

    @Override
    public World welt() {
        return world;
    }

    @Override
    public boolean aktiv() {
        return !istBeendet();
    }

    @Override
    public void stoppen() {
        Kraftfelder.entfernen(this);
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return Typ.DERECHO;
    }

    @Override
    public Vec3d getPosition() {
        // Mitte der Boeenwalze
        return new Vec3d(x + dirX * RADIUS, world.getSeaLevel() + 10, z + dirZ * RADIUS);
    }
}
