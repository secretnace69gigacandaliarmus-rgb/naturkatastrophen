package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.HagelkornEntity;
import de.naturkatastrophen.entity.LavabombeEntity;
import de.naturkatastrophen.entity.MeteorEntity;
import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.block.AbstractFireBlock;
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
 * Tornado in sechs Formen (Seil, Kegel, Keil, Mehrfachwirbel, Wasserhose, Feuerwirbel).
 * Erst zieht die Superzelle auf und der Himmel wird dunkel, dann senkt sich der Trichter herab.
 * Wind nach dem Rankine-Wirbelmodell, Truemmer, Schneise, Blitze.
 */
public class Tornado extends Katastrophe {
    private static final int VORLAUF = 160;

    private final int form;
    private final float groesse;
    private double x, y, z;
    private double richtung;
    @Nullable private UUID ziel;
    private final int dauer;
    @Nullable private TornadoEntity entity;
    private final List<FallingBlockEntity> truemmer = new ArrayList<>();
    private final int maxTruemmer;
    private float wasserhoseSchwaechung = 1f;

    public Tornado(ServerWorld world, Vec3d start, double startRichtung, @Nullable UUID ziel, int form, float groesse) {
        super(world);
        this.form = form;
        this.groesse = groesse;
        this.x = start.x;
        this.z = start.z;
        this.y = Fx.bodenY(world, MathHelper.floor(x), MathHelper.floor(z));
        this.richtung = startRichtung;
        this.ziel = ziel;
        int basis = switch (form) {
            case TornadoEntity.SEIL -> 1000;
            case TornadoEntity.KEIL -> 1700;
            case TornadoEntity.MEHRFACH -> 1500;
            case TornadoEntity.WASSERHOSE -> 1000;
            case TornadoEntity.FEUER -> 900;
            default -> 1300;
        };
        this.dauer = VORLAUF + basis + random.nextInt(600);
        this.maxTruemmer = form == TornadoEntity.KEIL ? 40 : 20;

        this.entity = ModEntities.TORNADO.create(world);
        if (entity != null) {
            entity.setPosition(x, y, z);
            entity.setForm(form);
            entity.setGroesse(groesse);
            world.spawnEntity(entity);
        }
        WetterTyp wt = form == TornadoEntity.FEUER ? WetterTyp.RAUCH
                : form == TornadoEntity.WASSERHOSE ? WetterTyp.GEWITTER : WetterTyp.SUPERZELLE;
        wetter(wt, x, z, form == TornadoEntity.FEUER ? 110 : 190);
        if (form != TornadoEntity.FEUER && !world.isRaining()) world.setWeather(0, dauer + 1200, true, true);
        voegelFliehen(new Vec3d(x, y, z), 4);
    }

    public int getForm() {
        return form;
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
        if (wetter != null) {
            float himmel = MathHelper.clamp(alter / 200f, 0f, 1f) * MathHelper.clamp((dauer - alter) / 200f, 0f, 1f);
            wetter.setzen(x, z, himmel);
            wetter.wind(Math.cos(richtung) * 0.2, Math.sin(richtung) * 0.2);
        }
        if (alter % 100 == 0) tiereFliehen(new Vec3d(x, y, z), 60);
        if (s <= 0.01f) return;

        wind(s);
        if (zerstoerungAn() && s > 0.3f) zerstoeren(s);
        if (form == TornadoEntity.FEUER) feuerLegen(s);
        truemmer.removeIf(Entity::isRemoved);

        if (alter % 2 == 0) Fx.wackeln(world, new Vec3d(x, y, z), 60, 0.45f * s * groesse, ModNetz.ART_SONSTIGES);
        if (form != TornadoEntity.FEUER && random.nextInt(140) == 0) blitz();
    }

    /** Vorlauf (Superzelle zieht auf), Trichter senkt sich, Reifephase, Aufloesung. */
    private float staerke() {
        float entstehen = MathHelper.clamp((alter - VORLAUF) / 240f, 0f, 1f);
        float aufloesen = MathHelper.clamp((dauer - alter) / 260f, 0f, 1f);
        float s = Math.min(entstehen * entstehen * (3 - 2 * entstehen), aufloesen) * wasserhoseSchwaechung;
        return MathHelper.clamp(s * (0.9f + 0.1f * (float) Math.sin(alter * 0.05)), 0f, 1f);
    }

    private void bewegen() {
        richtung += random.nextGaussian() * 0.02;
        if (ziel != null && alter < dauer / 2) {
            ServerPlayerEntity spieler = world.getServer().getPlayerManager().getPlayer(ziel);
            if (spieler != null && spieler.getWorld() == world) {
                double dx = spieler.getX() - x, dz = spieler.getZ() - z;
                if (dx * dx + dz * dz > 18 * 18) {
                    double wunsch = Math.atan2(dz, dx);
                    double diff = Math.atan2(Math.sin(wunsch - richtung), Math.cos(wunsch - richtung));
                    richtung += diff * 0.015;
                }
            }
        }
        double tempo = alter < VORLAUF ? 0.05 : form == TornadoEntity.KEIL ? 0.14 : 0.19;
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
        if (form == TornadoEntity.WASSERHOSE) {
            boolean ueberWasser = world.getBlockState(new BlockPos(bx, (int) Math.floor(y) - 1, bz)).getFluidState().isStill();
            if (!ueberWasser) wasserhoseSchwaechung = Math.max(0f, wasserhoseSchwaechung - 0.006f);
        }
    }

    private void wind(float s) {
        float hoehe = TornadoEntity.hoehe(form);
        float kern = TornadoEntity.trichterRadius(0.05f, s, form, groesse) * 1.15f + 0.8f;
        double vMax = (0.45 + 0.3 * (groesse - 0.8)) * s;
        double einfluss = Math.max(28, kern * 3.5);
        Box box = new Box(x - einfluss, y - 6, z - einfluss, x + einfluss, y + hoehe, z + einfluss);

        for (Entity e : world.getOtherEntities(entity, box, e -> !e.isSpectator() && !(e instanceof TornadoEntity)
                && !(e instanceof LavabombeEntity) && !(e instanceof MeteorEntity) && !(e instanceof HagelkornEntity))) {
            double rel = e.getY() - y;
            float t = (float) MathHelper.clamp(rel / hoehe, 0, 1);
            double cx = x + TornadoEntity.versatzX(t, alter, form);
            double cz = z + TornadoEntity.versatzZ(t, alter, form);
            double dx = e.getX() - cx, dz = e.getZ() - cz;
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r > einfluss) continue;

            double ux = r > 0.01 ? dx / r : 0, uz = r > 0.01 ? dz / r : 0;
            double tx = -uz, tz = ux;
            double vt = vMax * (r < kern ? r / kern : kern / r);
            if (form == TornadoEntity.MEHRFACH && random.nextInt(6) == 0) vt *= 1.8; // Saugwirbel
            double vr = rel < 12 ? -0.35 * vt : 0.0;
            if (rel > hoehe - 14) vr = 0.3 * vMax;

            double k = (e instanceof ItemEntity || e instanceof FallingBlockEntity) ? 0.3
                    : e instanceof PlayerEntity ? 0.13 : 0.17;
            Vec3d v = e.getVelocity();
            double nvx = v.x + (tx * vt + ux * vr - v.x) * k;
            double nvz = v.z + (tz * vt + uz * vr - v.z) * k;
            double nvy = v.y;

            double trichter = TornadoEntity.trichterRadius(t, s, form, groesse) * 1.1 + 1.0;
            double maxHub = e instanceof FallingBlockEntity ? 18 : hoehe - 14;
            if (r < trichter && rel < maxHub) {
                nvy = Math.min(0.9, nvy + 0.04 + (0.07 + 0.13 * s) * (1 - r / trichter));
                e.fallDistance = 0;
            }
            e.setVelocity(nvx, nvy, nvz);
            e.velocityModified = true;

            if (r < kern && alter % 12 == 0 && e instanceof LivingEntity) {
                e.damage(world.getDamageSources().generic(), 2.0f * groesse);
            }
            if (form == TornadoEntity.FEUER && r < kern + 2) e.setOnFireFor(8);
        }
    }

    private float maxHaerte(boolean imKern) {
        if (!imKern) return form == TornadoEntity.KEIL ? 1.5f : 0.7f;
        return switch (form) {
            case TornadoEntity.SEIL -> 2.2f;
            case TornadoEntity.KEIL -> 3.6f;
            case TornadoEntity.MEHRFACH -> 3.2f;
            case TornadoEntity.WASSERHOSE -> 1.0f;
            case TornadoEntity.FEUER -> 1.2f;
            default -> 2.8f;
        };
    }

    private void zerstoeren(float s) {
        float kern = TornadoEntity.trichterRadius(0.05f, s, form, groesse) * 1.15f + 0.8f;
        int versuche = MathHelper.clamp((int) (kern * 1.2f), 3, 16);

        for (int i = 0; i < versuche; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(random.nextDouble()) * (kern + 4);
            int bx = MathHelper.floor(x + Math.cos(a) * r), bz = MathHelper.floor(z + Math.sin(a) * r);
            if (!Fx.geladen(world, bx, bz)) continue;
            BlockPos oben = new BlockPos(bx, world.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1, bz);
            BlockState st = world.getBlockState(oben);
            if (st.isAir() || !st.getFluidState().isEmpty()) continue;
            if (st.isReplaceable() || st.isIn(BlockTags.LEAVES)) {
                world.breakBlock(oben, false);
                continue;
            }
            if (!Fx.zerstoerbar(world, oben, st, maxHaerte(r < kern))) continue;
            if (truemmer.size() >= maxTruemmer || random.nextInt(3) > 0) {
                world.breakBlock(oben, false);
                continue;
            }
            FallingBlockEntity block = FallingBlockEntity.spawnFromBlock(world, oben, st);
            block.setVelocity(-Math.sin(a) * 0.45, 0.35 + random.nextDouble() * 0.3, Math.cos(a) * 0.45);
            block.velocityModified = true;
            block.setHurtEntities(2.5f, 20);
            truemmer.add(block);
        }

        // Schleifspur: Gras wird im Kern abgeschaelt
        for (int i = 0; i < 2; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = random.nextDouble() * kern;
            int bx = MathHelper.floor(x + Math.cos(a) * r), bz = MathHelper.floor(z + Math.sin(a) * r);
            if (!Fx.geladen(world, bx, bz)) continue;
            BlockPos boden = new BlockPos(bx, Fx.bodenY(world, bx, bz) - 1, bz);
            BlockState st = world.getBlockState(boden);
            if (st.isOf(Blocks.GRASS_BLOCK) || st.isOf(Blocks.PODZOL) || st.isOf(Blocks.FARMLAND) || st.isOf(Blocks.MYCELIUM)) {
                world.setBlockState(boden, (form == TornadoEntity.FEUER ? ModBloecke.VERBRANNTE_ERDE
                        : random.nextBoolean() ? Blocks.COARSE_DIRT : Blocks.DIRT).getDefaultState());
            }
        }

        // Laub wird im weiten Umkreis von den Baeumen gerissen
        int laub = form == TornadoEntity.KEIL ? 6 : 3;
        for (int i = 0; i < laub; i++) {
            double la = random.nextDouble() * Math.PI * 2;
            double lr = random.nextDouble() * (kern + 12);
            int lx = MathHelper.floor(x + Math.cos(la) * lr), lz = MathHelper.floor(z + Math.sin(la) * lr);
            if (!Fx.geladen(world, lx, lz)) continue;
            BlockPos p = new BlockPos(lx, world.getTopY(Heightmap.Type.WORLD_SURFACE, lx, lz) - 1, lz);
            if (world.getBlockState(p).isIn(BlockTags.LEAVES)) world.breakBlock(p, false);
        }
    }

    private void feuerLegen(float s) {
        float kern = TornadoEntity.trichterRadius(0.05f, s, form, groesse) + 4;
        for (int i = 0; i < 5; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = random.nextDouble() * kern;
            int bx = MathHelper.floor(x + Math.cos(a) * r), bz = MathHelper.floor(z + Math.sin(a) * r);
            if (!Fx.geladen(world, bx, bz)) continue;
            BlockPos p = new BlockPos(bx, world.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz), bz);
            BlockState unten = world.getBlockState(p.down());
            if (world.isAir(p) && zerstoerungAn() && (unten.isIn(BlockTags.LEAVES) || unten.isIn(BlockTags.LOGS)
                    || unten.isIn(BlockTags.PLANKS) || unten.isOf(Blocks.GRASS_BLOCK) || unten.isIn(BlockTags.WOOL))) {
                world.setBlockState(p, AbstractFireBlock.getState(world, p));
            }
        }
    }

    private void blitz() {
        LightningEntity blitz = EntityType.LIGHTNING_BOLT.create(world);
        if (blitz == null) return;
        double a = random.nextDouble() * Math.PI * 2;
        double d = 25 + random.nextDouble() * 70;
        int bx = MathHelper.floor(x + Math.cos(a) * d), bz = MathHelper.floor(z + Math.sin(a) * d);
        if (!Fx.geladen(world, bx, bz)) return;
        blitz.refreshPositionAfterTeleport(bx + 0.5, Fx.bodenY(world, bx, bz), bz + 0.5);
        blitz.setCosmetic(!zerstoerungAn() || random.nextInt(3) > 0);
        world.spawnEntity(blitz);
    }

    @Override
    public void stoppen() {
        if (entity != null) entity.discard();
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return form == TornadoEntity.FEUER ? Typ.FEUERWIRBEL : Typ.TORNADO;
    }

    /** Der Tornado zieht nicht mehr gezielt auf einen Spieler zu (Vorfuehrung). */
    public void zielLoeschen() {
        this.ziel = null;
    }

    @Override
    public Vec3d getPosition() {
        return new Vec3d(x, y, z);
    }
}
