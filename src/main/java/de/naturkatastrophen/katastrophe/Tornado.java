package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.util.Fx;
import java.util.UUID;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.jetbrains.annotations.Nullable;

/**
 * Ein wandernder Wirbelsturm: Trichter aus Wolken, saugt Wesen und Gegenstaende an,
 * wirbelt sie hoch und reisst lockere Bloecke aus dem Boden.
 */
public class Tornado extends Katastrophe {
    private static final double RADIUS = 14.0;
    private static final int HOEHE = 36;
    private static final int MAX_BLOECKE = 350;

    private double x, y, z;
    private double richtung;
    @Nullable private final UUID ziel;
    private final int dauer;
    private int gerisseneBloecke;

    public Tornado(ServerWorld world, Vec3d start, @Nullable UUID ziel) {
        super(world);
        this.x = start.x;
        this.z = start.z;
        this.y = Fx.bodenY(world, MathHelper.floor(x), MathHelper.floor(z));
        this.richtung = random.nextDouble() * Math.PI * 2;
        this.ziel = ziel;
        this.dauer = 900 + random.nextInt(600); // 45 bis 75 Sekunden
    }

    @Override
    protected void tickIntern() {
        if (alter > dauer) {
            stoppen();
            return;
        }
        bewegen();
        if (istBeendet()) return;

        // Langsam stark werden und am Ende abflauen
        float staerke = Math.min(1f, Math.min(alter / 80f, (dauer - alter) / 80f));

        zeichnen(staerke);
        ansaugen(staerke);
        if (zerstoerungAn() && staerke > 0.6f) bloeckeReissen();

        if (alter % 15 == 0) Fx.ton(world, x, y + 4, z, SoundEvents.ITEM_ELYTRA_FLYING, 3f + 4f * staerke, 0.5f);
        if (alter % 40 == 0) Fx.ton(world, x, y, z, SoundEvents.WEATHER_RAIN_ABOVE, 4f, 0.6f);
    }

    private void bewegen() {
        richtung += random.nextGaussian() * 0.07;

        // Tornado zieht grob in Richtung des Spielers, wenn er zu weit weg ist
        if (ziel != null) {
            ServerPlayerEntity spieler = world.getServer().getPlayerManager().getPlayer(ziel);
            if (spieler != null && spieler.getWorld() == world) {
                double dx = spieler.getX() - x, dz = spieler.getZ() - z;
                if (dx * dx + dz * dz > 25 * 25) {
                    double wunsch = Math.atan2(dz, dx);
                    double diff = Math.atan2(Math.sin(wunsch - richtung), Math.cos(wunsch - richtung));
                    richtung += diff * 0.04;
                }
            }
        }

        double nx = x + Math.cos(richtung) * 0.13;
        double nz = z + Math.sin(richtung) * 0.13;
        int bx = MathHelper.floor(nx), bz = MathHelper.floor(nz);
        if (!Fx.geladen(world, bx, bz)) {
            stoppen();
            return;
        }
        x = nx;
        z = nz;
        y += (Fx.bodenY(world, bx, bz) - y) * 0.2;
    }

    private void zeichnen(float staerke) {
        for (int h = 0; h < HOEHE; h += 2) {
            double r = 0.6 + h * 0.3 * staerke;
            double winkel = alter * 0.5 + h * 0.4;
            for (int k = 0; k < 3; k++) {
                double a = winkel + k * (Math.PI * 2 / 3);
                Fx.partikel(world, k == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CLOUD,
                        x + Math.cos(a) * r, y + h, z + Math.sin(a) * r, 1, 0.2, 0.3, 0.2, 0.0);
            }
        }
        if (alter % 4 == 0) {
            Fx.partikel(world, ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y + HOEHE, z, 3, 6.0, 1.0, 6.0, 0.01);
        }

        // Aufgewirbelter Staub am Boden
        BlockState boden = world.getBlockState(BlockPos.ofFloored(x, y - 1, z));
        if (!boden.isAir() && boden.getFluidState().isEmpty()) {
            Fx.partikel(world, new BlockStateParticleEffect(ParticleTypes.BLOCK, boden),
                    x, y + 0.5, z, 15, 3.0, 0.5, 3.0, 0.15);
        }
        Fx.partikel(world, ParticleTypes.POOF, x, y + 1, z, 6, 2.5, 0.5, 2.5, 0.05);
    }

    private void ansaugen(float staerke) {
        Box box = new Box(x - RADIUS, y - 4, z - RADIUS, x + RADIUS, y + HOEHE + 8, z + RADIUS);
        for (Entity e : world.getOtherEntities(null, box, e -> !e.isSpectator())) {
            double dx = x - e.getX(), dz = z - e.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > RADIUS) continue;

            double f = (1.0 - dist / RADIUS) * staerke;
            double nx = dist > 0.01 ? dx / dist : 0;
            double nz = dist > 0.01 ? dz / dist : 0;
            double tx = -nz, tz = nx; // Drehrichtung

            boolean oben = e.getY() - y > HOEHE - 10;
            double rein = oben ? -0.2 : 0.06;          // oben wird man rausgeschleudert
            double hoch = (!oben && f > 0.15) ? 0.05 + 0.13 * f : 0.0;

            schubsen(e, nx * rein * f + tx * 0.16 * f, hoch, nz * rein * f + tz * 0.16 * f);

            Vec3d v = e.getVelocity();
            if (v.y > 0.8) e.setVelocity(v.x, 0.8, v.z);
            if (hoch > 0) e.fallDistance = 0;

            if (dist < 4 && alter % 20 == 0 && e instanceof LivingEntity) {
                e.damage(world.getDamageSources().generic(), 1.0f);
            }
        }
    }

    private void bloeckeReissen() {
        for (int i = 0; i < 4 && gerisseneBloecke < MAX_BLOECKE; i++) {
            int bx = MathHelper.floor(x + (random.nextDouble() * 2 - 1) * 6);
            int bz = MathHelper.floor(z + (random.nextDouble() * 2 - 1) * 6);
            if (!Fx.geladen(world, bx, bz)) continue;

            BlockPos pos = new BlockPos(bx, world.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1, bz);
            BlockState state = world.getBlockState(pos);

            // Gras, Blumen usw. einfach wegfegen
            if (state.isReplaceable() && !state.isAir() && state.getFluidState().isEmpty()) {
                world.breakBlock(pos, false);
                continue;
            }
            if (!Fx.zerstoerbar(world, pos, state, 2.5f)) continue;

            FallingBlockEntity block = FallingBlockEntity.spawnFromBlock(world, pos, state);
            double a = random.nextDouble() * Math.PI * 2;
            block.setVelocity(Math.cos(a) * 0.3, 0.7 + random.nextDouble() * 0.5, Math.sin(a) * 0.3);
            block.velocityModified = true;
            block.setHurtEntities(2.0f, 10);
            gerisseneBloecke++;
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.TORNADO;
    }

    @Override
    public Vec3d getPosition() {
        return new Vec3d(x, y, z);
    }
}
