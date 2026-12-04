package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.SchwarzesLochEntity;
import de.naturkatastrophen.entity.TruemmerEntity;
import de.naturkatastrophen.physik.Kraftfeld;
import de.naturkatastrophen.physik.Kraftfelder;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Ein Schwarzes Loch oeffnet sich ueber dem Boden: es saugt Bloecke, Tiere und Spieler an, die Truemmer kreisen
 * in einer gluehenden Scheibe und verschwinden im Ereignishorizont. Am Ende kollabiert es in einem Lichtblitz.
 */
public class SchwarzesLoch extends Katastrophe implements Kraftfeld {
    private static final int WACHSEN = 300;
    private static final int KOLLAPS = 2100;
    private static final int ENDE = 2220;
    private static final float MAX_RADIUS = 3.2f;

    private final Vec3d mitte;
    @Nullable private SchwarzesLochEntity entity;
    private float radius = 0.2f;

    public SchwarzesLoch(ServerWorld world, Vec3d mitte) {
        super(world);
        this.mitte = mitte;
        entity = ModEntities.SCHWARZES_LOCH.create(world);
        if (entity != null) {
            entity.setPosition(mitte);
            world.spawnEntity(entity);
        }
        wetter(WetterTyp.ANOMALIE, mitte.x, mitte.z, 140);
        Kraftfelder.hinzufuegen(this);
        voegelFliehen(mitte, 4);
    }

    /** Wie weit es Bloecke aus dem Boden reisst. */
    private float reissRadius() {
        if (alter < WACHSEN) return 2 + 4 * alter / (float) WACHSEN;
        return Math.min(17, 6 + (alter - WACHSEN) * 0.008f);
    }

    @Override
    protected void tickIntern() {
        if (alter < WACHSEN) radius = 0.2f + (MAX_RADIUS - 0.2f) * alter / (float) WACHSEN;
        else if (alter > KOLLAPS) radius = Math.max(0.05f, MAX_RADIUS * (1 - (alter - KOLLAPS) / (float) (ENDE - KOLLAPS)));
        else radius = MAX_RADIUS * (1 + 0.05f * MathHelper.sin(alter * 0.1f));
        if (entity != null) {
            entity.lebenszeichen();
            entity.setRadius(radius);
        }
        if (wetter != null) wetter.setzen(mitte.x, mitte.z, MathHelper.clamp(alter / 200f, 0, 1) * (alter > KOLLAPS ? 0.5f : 1f));
        if (alter % 60 == 0) Fx.ton(world, mitte.x, mitte.y, mitte.z, ModSounds.SCHWARZES_LOCH, 14f, 0.7f + radius * 0.05f);
        if (alter % 3 == 0) Fx.wackeln(world, mitte, 90, 0.15f + radius * 0.08f, ModNetz.ART_SONSTIGES);

        if (alter >= ENDE) {
            kollabieren();
            stoppen();
            return;
        }
        sog();
        if (zerstoerungAn() && alter < KOLLAPS) reissen();
    }

    private void sog() {
        double weite = 64;
        Box box = new Box(mitte.x - weite, mitte.y - weite, mitte.z - weite, mitte.x + weite, mitte.y + weite, mitte.z + weite);
        for (Entity e : world.getOtherEntities(entity, box, e -> !e.isSpectator() && !(e instanceof TruemmerEntity))) {
            if (e instanceof PlayerEntity p && p.getAbilities().flying) continue;
            Vec3d zu = mitte.subtract(e.getPos().add(0, e.getHeight() / 2, 0));
            double d = zu.length();
            if (d > weite) continue;
            if (d < radius * 1.3) {
                if (e instanceof LivingEntity) e.damage(world.getDamageSources().outOfWorld(), 8f);
                else e.discard();
                continue;
            }
            double kraft = Math.min(0.16, 9.0 * radius / (d * d));
            Vec3d dir = zu.multiply(1 / d);
            // leicht drehend, wie in einen Strudel
            Vec3d dreh = new Vec3d(-dir.z, 0, dir.x).multiply(kraft * 0.5);
            e.setVelocity(e.getVelocity().add(dir.multiply(kraft)).add(dreh));
            e.velocityModified = true;
            e.fallDistance = 0;
        }
    }

    private void reissen() {
        float r = reissRadius();
        int n = 10 + (int) (r * 1.6f);
        for (int i = 0; i < n; i++) {
            double ux = random.nextGaussian(), uy = random.nextGaussian(), uz = random.nextGaussian();
            double l = Math.sqrt(ux * ux + uy * uy + uz * uz);
            double d = r * Math.cbrt(random.nextDouble());
            BlockPos p = BlockPos.ofFloored(mitte.x + ux / l * d, mitte.y + uy / l * d, mitte.z + uz / l * d);
            if (!Fx.geladen(world, p.getX(), p.getZ())) continue;
            BlockState s = world.getBlockState(p);
            if (s.isAir() || !Fx.zerstoerbar(world, p, s, 60f)) continue;
            world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            if (random.nextInt(3) == 0) {
                Vec3d zu = mitte.subtract(Vec3d.ofCenter(p)).normalize();
                TruemmerEntity t = TruemmerEntity.erzeugen(world, Vec3d.ofCenter(p), s,
                        zu.multiply(0.15).add(new Vec3d(-zu.z, 0.05, zu.x).multiply(0.2)), 0.8f);
                if (t != null) t.platzChance(0f).maxLeben(500);
            } else {
                Fx.partikel(world, ModPartikel.FUNKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.1);
            }
        }
    }

    private void kollabieren() {
        Fx.blendung(world, mitte, 250, 0.9f, 0xD9C2FF);
        Fx.ton(world, mitte.x, mitte.y, mitte.z, ModSounds.DRUCKWELLE, 30f, 1.2f);
        Fx.wackeln(world, mitte, 200, 1f, ModNetz.ART_SONSTIGES);
        boolean z = zerstoerungAn();
        world.createExplosion(null, mitte.x, mitte.y, mitte.z, 6f, z, z ? World.ExplosionSourceType.TNT : World.ExplosionSourceType.NONE);
        Fx.partikel(world, ModPartikel.FUNKE, mitte.x, mitte.y, mitte.z, 300, 1, 1, 1, 1.5);
        Fx.partikel(world, ModPartikel.ANOMALIE, mitte.x, mitte.y, mitte.z, 120, 2, 2, 2, 0.8);
        Box box = new Box(mitte.x - 60, mitte.y - 60, mitte.z - 60, mitte.x + 60, mitte.y + 60, mitte.z + 60);
        for (Entity e : world.getOtherEntities(entity, box, e -> !e.isSpectator())) {
            Vec3d weg = e.getPos().subtract(mitte);
            double d = Math.max(1, weg.length());
            if (d > 60) continue;
            Vec3d st = weg.multiply(1 / d).multiply(3 * (1 - d / 60));
            e.setVelocity(e.getVelocity().add(st.x, st.y + 0.5 * (1 - d / 60), st.z));
            e.velocityModified = true;
        }
    }

    // ------------------------------------------------------------ Kraftfeld fuer die Truemmer

    @Nullable
    @Override
    public Vec3d beschleunigung(Vec3d pos, Vec3d v) {
        Vec3d zu = mitte.subtract(pos);
        double d = zu.length();
        if (d > 70 || d < 0.01) return null;
        double kraft = Math.min(0.35, 22.0 * radius / (d * d + 2));
        Vec3d dir = zu.multiply(1 / d);
        // Bahndrehimpuls: die Truemmer bilden eine flache, kreisende Scheibe
        Vec3d dreh = new Vec3d(-dir.z, 0, dir.x).multiply(kraft * 0.9);
        Vec3d scheibe = new Vec3d(0, (mitte.y - pos.y) * 0.01, 0);
        return dir.multiply(kraft).add(dreh).add(scheibe);
    }

    @Override
    public boolean schwerelos(Vec3d pos) {
        return pos.squaredDistanceTo(mitte) < 40 * 40;
    }

    @Override
    public boolean verschluckt(Vec3d pos) {
        return pos.squaredDistanceTo(mitte) < radius * radius * 1.6;
    }

    @Override
    public double daempfung() {
        return 0.97;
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
        if (entity != null) entity.discard();
        Kraftfelder.entfernen(this);
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return Typ.SCHWARZES_LOCH;
    }

    @Override
    public Vec3d getPosition() {
        return mitte;
    }
}
