package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.LavabombeEntity;
import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.util.Fx;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.jetbrains.annotations.Nullable;

/**
 * Tornado mit Wirbelphysik (Rankine-Wirbel): Wind dreht um den Kern, saugt am Boden nach innen,
 * hebt im Trichter an und schleudert oben hinaus. Bringt ein Gewitter mit, reisst Truemmer mit
 * und hinterlaesst eine Schneise.
 */
public class Tornado extends Katastrophe {
    private static final double EINFLUSS = 26.0;
    private static final int MAX_TRUEMMER = 14;

    private double x, y, z;
    private double richtung;
    @Nullable private final UUID ziel;
    private final int dauer;
    @Nullable private TornadoEntity entity;
    private final List<FallingBlockEntity> truemmer = new ArrayList<>();

    public Tornado(ServerWorld world, Vec3d start, double startRichtung, @Nullable UUID ziel) {
        super(world);
        this.x = start.x;
        this.z = start.z;
        this.y = Fx.bodenY(world, MathHelper.floor(x), MathHelper.floor(z));
        this.richtung = startRichtung;
        this.ziel = ziel;
        this.dauer = 1300 + random.nextInt(700); // gut 1 bis 1,5 Minuten

        this.entity = ModEntities.TORNADO.create(world);
        if (entity != null) {
            entity.setPosition(x, y, z);
            world.spawnEntity(entity);
        }
        // Tornados kommen mit Unwetter: Regen (Blitze erzeugt der Tornado selbst)
        if (!world.isRaining()) {
            world.setWeather(0, dauer + 1200, true, false);
        }
    }

    @Override
    protected void tickIntern() {
        if (alter > dauer || entity == null || entity.isRemoved()) {
            stoppen();
            return;
        }
        bewegen();
        if (istBeendet()) return;

        float s = staerke();
        entity.setPosition(x, y, z);
        entity.setStaerke(s);
        entity.lebenszeichen();

        wind(s);
        if (zerstoerungAn() && s > 0.35f) zerstoeren(s);
        truemmer.removeIf(Entity::isRemoved);

        if (alter % 2 == 0) Fx.wackeln(world, new Vec3d(x, y, z), 45, 0.32f * s, ModNetz.ART_SONSTIGES);
        if (random.nextInt(200) == 0) blitz();
    }

    /** Entstehung (Trichter senkt sich), Reifephase, Aufloesung (wird zum duennen Seil). */
    private float staerke() {
        float entstehen = MathHelper.clamp(alter / 220f, 0f, 1f);
        float aufloesen = MathHelper.clamp((dauer - alter) / 260f, 0f, 1f);
        float s = Math.min(entstehen * entstehen * (3 - 2 * entstehen), aufloesen);
        return MathHelper.clamp(s * (0.92f + 0.08f * (float) Math.sin(alter * 0.05)), 0f, 1f);
    }

    private void bewegen() {
        richtung += random.nextGaussian() * 0.025;
        // In der ersten Haelfte zieht er grob Richtung Spieler, danach geradeaus weiter
        if (ziel != null && alter < dauer / 2) {
            ServerPlayerEntity spieler = world.getServer().getPlayerManager().getPlayer(ziel);
            if (spieler != null && spieler.getWorld() == world) {
                double dx = spieler.getX() - x, dz = spieler.getZ() - z;
                if (dx * dx + dz * dz > 20 * 20) {
                    double wunsch = Math.atan2(dz, dx);
                    double diff = Math.atan2(Math.sin(wunsch - richtung), Math.cos(wunsch - richtung));
                    richtung += diff * 0.015;
                }
            }
        }
        double tempo = 0.16;
        double nx = x + Math.cos(richtung) * tempo;
        double nz = z + Math.sin(richtung) * tempo;
        int bx = MathHelper.floor(nx), bz = MathHelper.floor(nz);
        if (!Fx.geladen(world, bx, bz)) {
            stoppen();
            return;
        }
        x = nx;
        z = nz;
        y += (Fx.bodenY(world, bx, bz) - y) * 0.15;
    }

    private void wind(float s) {
        double vMax = 0.55 * s;            // groesste Windgeschwindigkeit (Bloecke pro Tick)
        double kern = 1.5 + 2.5 * s;       // Radius des Wirbelkerns
        double hoehe = TornadoEntity.HOEHE;
        Box box = new Box(x - EINFLUSS, y - 6, z - EINFLUSS, x + EINFLUSS, y + hoehe, z + EINFLUSS);

        for (Entity e : world.getOtherEntities(entity, box,
                e -> !e.isSpectator() && !(e instanceof TornadoEntity) && !(e instanceof LavabombeEntity))) {
            double rel = e.getY() - y;
            float t = (float) MathHelper.clamp(rel / hoehe, 0, 1);
            double cx = x + TornadoEntity.versatzX(t, alter);
            double cz = z + TornadoEntity.versatzZ(t, alter);
            double dx = e.getX() - cx, dz = e.getZ() - cz;
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > EINFLUSS) continue;

            double ux = r > 0.01 ? dx / r : 0, uz = r > 0.01 ? dz / r : 0;  // nach aussen
            double tx = -uz, tz = ux;                                        // Drehrichtung
            double vt = vMax * (r < kern ? r / kern : kern / r);
            double vr = rel < 12 ? -0.35 * vt : 0.0;                         // am Boden nach innen
            if (rel > hoehe - 14) vr = 0.3 * vMax;                           // oben nach aussen

            double k = (e instanceof ItemEntity || e instanceof FallingBlockEntity) ? 0.3
                    : e instanceof PlayerEntity ? 0.12 : 0.16;
            Vec3d v = e.getVelocity();
            double nvx = v.x + (tx * vt + ux * vr - v.x) * k;
            double nvz = v.z + (tz * vt + uz * vr - v.z) * k;
            double nvy = v.y;

            double trichter = TornadoEntity.trichterRadius(t, s) * 1.1 + 1.0;
            // Bloecke fliegen nicht bis in die Wolke, sondern werden in niedriger Hoehe herausgeschleudert
            double maxHub = e instanceof FallingBlockEntity ? 14 : hoehe - 14;
            if (r < trichter && rel < maxHub) {
                nvy = Math.min(0.85, nvy + 0.04 + (0.06 + 0.12 * s) * (1 - r / trichter));
                e.fallDistance = 0;
            }
            e.setVelocity(nvx, nvy, nvz);
            e.velocityModified = true;

            if (r < kern && alter % 15 == 0 && e instanceof LivingEntity) {
                e.damage(world.getDamageSources().generic(), 1.5f);
            }
        }
    }

    private void zerstoeren(float s) {
        double kern = 1.5 + 2.5 * s;

        // Kern: Bloecke werden herausgerissen und fliegen als Truemmer mit
        for (int i = 0; i < 3; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(random.nextDouble()) * (kern + 3);
            int bx = MathHelper.floor(x + Math.cos(a) * r), bz = MathHelper.floor(z + Math.sin(a) * r);
            if (!Fx.geladen(world, bx, bz)) continue;
            BlockPos oben = new BlockPos(bx, world.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1, bz);
            BlockState st = world.getBlockState(oben);
            if (st.isAir() || !st.getFluidState().isEmpty()) continue;
            if (st.isReplaceable() || st.isIn(BlockTags.LEAVES)) {
                world.breakBlock(oben, false); // zerfetzt: nur Bruchstuecke
                continue;
            }
            float maxHaerte = r < kern ? 2.6f : 0.7f;
            if (!Fx.zerstoerbar(world, oben, st, maxHaerte)) continue;
            if (truemmer.size() >= MAX_TRUEMMER || random.nextInt(3) > 0) {
                world.breakBlock(oben, false); // meist zerbricht der Block nur
                continue;
            }
            FallingBlockEntity block = FallingBlockEntity.spawnFromBlock(world, oben, st);
            block.setVelocity(-Math.sin(a) * 0.4, 0.35 + random.nextDouble() * 0.25, Math.cos(a) * 0.4);
            block.velocityModified = true;
            block.setHurtEntities(2.0f, 10);
            truemmer.add(block);
        }

        // Schleifspur: Gras wird im Kern abgeschaelt
        double a = random.nextDouble() * Math.PI * 2;
        double r = random.nextDouble() * kern;
        int bx = MathHelper.floor(x + Math.cos(a) * r), bz = MathHelper.floor(z + Math.sin(a) * r);
        if (Fx.geladen(world, bx, bz)) {
            BlockPos boden = new BlockPos(bx, Fx.bodenY(world, bx, bz) - 1, bz);
            BlockState st = world.getBlockState(boden);
            if (st.isOf(Blocks.GRASS_BLOCK) || st.isOf(Blocks.PODZOL) || st.isOf(Blocks.FARMLAND)) {
                world.setBlockState(boden, (random.nextBoolean() ? Blocks.COARSE_DIRT : Blocks.DIRT).getDefaultState());
            }
        }

        // Weiter aussen: Laub wird von den Baeumen gerissen
        for (int i = 0; i < 2; i++) {
            double la = random.nextDouble() * Math.PI * 2;
            double lr = random.nextDouble() * 11;
            int lx = MathHelper.floor(x + Math.cos(la) * lr), lz = MathHelper.floor(z + Math.sin(la) * lr);
            if (!Fx.geladen(world, lx, lz)) continue;
            BlockPos p = new BlockPos(lx, world.getTopY(Heightmap.Type.WORLD_SURFACE, lx, lz) - 1, lz);
            if (world.getBlockState(p).isIn(BlockTags.LEAVES)) world.breakBlock(p, false);
        }
    }

    private void blitz() {
        LightningEntity blitz = EntityType.LIGHTNING_BOLT.create(world);
        if (blitz == null) return;
        double a = random.nextDouble() * Math.PI * 2;
        double d = 15 + random.nextDouble() * 35;
        int bx = MathHelper.floor(x + Math.cos(a) * d), bz = MathHelper.floor(z + Math.sin(a) * d);
        if (!Fx.geladen(world, bx, bz)) return;
        blitz.refreshPositionAfterTeleport(bx + 0.5, Fx.bodenY(world, bx, bz), bz + 0.5);
        blitz.setCosmetic(true);
        world.spawnEntity(blitz);
    }

    @Override
    public void stoppen() {
        if (entity != null) entity.discard();
        super.stoppen();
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
