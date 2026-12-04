package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.TruemmerEntity;
import de.naturkatastrophen.physik.Kraftfeld;
import de.naturkatastrophen.physik.Kraftfelder;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Schwerkraftanomalie: in einem Gebiet kehrt sich die Schwerkraft um. Erdbrocken, Baeume, Tiere und Spieler
 * steigen langsam drehend in die Luft - bis die Schwerkraft schlagartig zurueckkehrt und alles herabkracht.
 */
public class Schwerkraft extends Katastrophe implements Kraftfeld {
    private static final int VORLAUF = 120;
    private static final int ABSTURZ = 900;
    private static final int ENDE = 1150;
    private static final double RADIUS = 28;

    private final Vec3d mitte;
    private int geloest;

    public Schwerkraft(ServerWorld world, BlockPos mitte) {
        super(world);
        this.mitte = Vec3d.ofBottomCenter(mitte);
        wetter(WetterTyp.ANOMALIE, this.mitte.x, this.mitte.z, 90);
        Kraftfelder.hinzufuegen(this);
    }

    @Override
    protected void tickIntern() {
        float s = MathHelper.clamp(alter / 100f, 0, 1) * MathHelper.clamp((ENDE - alter) / 100f, 0, 1);
        if (wetter != null) wetter.setzen(mitte.x, mitte.z, s);
        for (int i = 0; i < 8; i++) {
            double a = random.nextDouble() * Math.PI * 2, d = Math.sqrt(random.nextDouble()) * RADIUS;
            double x = mitte.x + Math.cos(a) * d, z = mitte.z + Math.sin(a) * d;
            int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, MathHelper.floor(x), MathHelper.floor(z));
            Fx.partikelGenau(world, ModPartikel.ANOMALIE, x, y + random.nextDouble() * 3, z, 0, alter < ABSTURZ ? 0.15 : -0.3, 0);
        }
        if (alter % 40 == 0) Fx.ton(world, mitte.x, mitte.y + 5, mitte.z, ModSounds.SCHWARZES_LOCH, 6f, 1.6f);
        if (alter < VORLAUF) return;
        if (alter < ABSTURZ) {
            schweben();
            if (zerstoerungAn() && geloest < 650) loesen();
        } else if (alter == ABSTURZ) {
            Fx.ton(world, mitte.x, mitte.y + 10, mitte.z, ModSounds.DRUCKWELLE, 12f, 1.4f);
            Fx.wackeln(world, mitte, 80, 0.8f, ModNetz.ART_SONSTIGES);
            Box box = new Box(mitte.x - RADIUS - 6, mitte.y - 10, mitte.z - RADIUS - 6, mitte.x + RADIUS + 6, mitte.y + 60, mitte.z + RADIUS + 6);
            for (Entity e : world.getOtherEntities(null, box, e -> !e.isSpectator() && !(e instanceof TruemmerEntity))) {
                e.setVelocity(e.getVelocity().x, -1.4, e.getVelocity().z);
                e.velocityModified = true;
            }
        }
        if (alter >= ENDE) stoppen();
    }

    private void schweben() {
        Box box = new Box(mitte.x - RADIUS, mitte.y - 10, mitte.z - RADIUS, mitte.x + RADIUS, mitte.y + 50, mitte.z + RADIUS);
        for (Entity e : world.getOtherEntities(null, box, e -> !e.isSpectator() && !(e instanceof TruemmerEntity))) {
            if (e instanceof PlayerEntity p && p.getAbilities().flying) continue;
            double dx = e.getX() - mitte.x, dz = e.getZ() - mitte.z;
            if (dx * dx + dz * dz > RADIUS * RADIUS) continue;
            Vec3d v = e.getVelocity();
            double hoch = e.getY() - mitte.y;
            double vy = hoch < 30 ? Math.min(0.28, v.y + 0.11) : v.y * 0.8;
            e.setVelocity(v.x * 0.95 - dz * 0.002, vy, v.z * 0.95 + dx * 0.002);
            e.velocityModified = true;
            e.fallDistance = 0;
        }
    }

    /** Loest Bloecke aus dem Boden, die dann langsam aufsteigen. */
    private void loesen() {
        for (int i = 0; i < 6; i++) {
            BlockPos p = zufallsOberflaeche(mitte, RADIUS - 2);
            if (p == null) continue;
            int tief = random.nextInt(3);
            BlockPos q = p.down(tief);
            BlockState s = world.getBlockState(q);
            if (s.isAir() || !s.getFluidState().isEmpty() || !Fx.zerstoerbar(world, q, s, 5f)) continue;
            world.setBlockState(q, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            TruemmerEntity t = TruemmerEntity.erzeugen(world, Vec3d.ofCenter(q), s, new Vec3d(0, 0.05, 0),
                    random.nextInt(10) == 0 ? 1.6f : 0.95f);
            if (t != null) {
                t.platzChance(0.75f).schaden(1.2f).maxLeben(ENDE - alter + 200);
                geloest++;
            }
        }
    }

    // ------------------------------------------------------------ Kraftfeld

    @Nullable
    @Override
    public Vec3d beschleunigung(Vec3d pos, Vec3d v) {
        double dx = pos.x - mitte.x, dz = pos.z - mitte.z;
        if (dx * dx + dz * dz > (RADIUS + 4) * (RADIUS + 4)) return null;
        if (alter >= ABSTURZ) return new Vec3d(0, -0.12, 0);
        double hoch = pos.y - mitte.y;
        double auftrieb = hoch < 34 ? 0.014 : -0.01;
        return new Vec3d(-dz * 0.0008 - v.x * 0.03, auftrieb - v.y * 0.04, dx * 0.0008 - v.z * 0.03);
    }

    @Override
    public boolean schwerelos(Vec3d pos) {
        return alter < ABSTURZ;
    }

    @Override
    public double daempfung() {
        return 0.99;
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
        return Typ.SCHWERKRAFT;
    }

    @Override
    public Vec3d getPosition() {
        return mitte;
    }
}
