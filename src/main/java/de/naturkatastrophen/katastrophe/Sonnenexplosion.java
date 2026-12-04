package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PillarBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Sonnenexplosion (sehr selten): die Sonne blaeht sich rot auf, flackert, dann ein greller Blitz. Eine
 * Hitzewelle versengt die Oberflaeche: Laub verbrennt, Gras verkohlt, Wasser verdampft, Sand wird zu Glas,
 * wer im Freien steht, brennt. Danach bleibt der Himmel lange dunkel und rot, bis eine neue Sonne aufgeht.
 * Unter der Erde ist man sicher.
 */
public class Sonnenexplosion extends Katastrophe {
    private static final int SCHWELLEN = 700;
    private static final int HITZE = 1050;
    private static final int TOT = 2700;
    private static final int ENDE = 3100;
    private static final long SONNENZEIT = 1800;

    private final Vec3d mitte;
    private final long zeitVorher;

    public Sonnenexplosion(ServerWorld world, Vec3d mitte) {
        super(world);
        this.mitte = mitte;
        this.zeitVorher = world.getTimeOfDay();
        wetter(WetterTyp.SONNE, mitte.x, mitte.z, 3000);
        if (wetter != null) wetter.setzen(mitte.x, mitte.z, 1f);
    }

    @Override
    public boolean warntSelbst() {
        return true;
    }

    @Override
    protected void tickIntern() {
        // die Sonne steht fest am Morgenhimmel, damit man sie sieht
        if (alter < TOT) world.setTimeOfDay(SONNENZEIT);
        if (wetter != null) {
            // extra: 0..1 Aufblaehen, 1..2 Explosion und Hitze, 2..3 tote Sonne, 3..4 neue Sonne
            float extra;
            if (alter < SCHWELLEN) extra = alter / (float) SCHWELLEN;
            else if (alter < HITZE) extra = 1 + (alter - SCHWELLEN) / (float) (HITZE - SCHWELLEN);
            else if (alter < TOT) extra = 2 + (alter - HITZE) / (float) (TOT - HITZE);
            else extra = 3 + (alter - TOT) / (float) (ENDE - TOT);
            wetter.extra = extra;
            wetter.setzen(mitte.x, mitte.z, alter > ENDE - 120 ? (ENDE - alter) / 120f : 1f);
        }

        if (alter == 1) Fx.warnung(world, mitte, 5000, "DIE SONNE WIRD INSTABIL", "Etwas stimmt nicht mit der Sonne ...");
        if (alter == SCHWELLEN - 260) Fx.warnung(world, mitte, 5000, getTyp().warnung, getTyp().rat);
        if (alter < SCHWELLEN) {
            if (alter % 40 == 0) Fx.wackeln(world, mitte, 5000, 0.08f + 0.3f * alter / SCHWELLEN, ModNetz.ART_SONSTIGES);
            if (alter % 100 == 0) {
                for (ServerPlayerEntity sp : world.getPlayers()) voegelFliehen(sp.getPos().add(30, 0, 0), 3);
            }
            return;
        }
        if (alter == SCHWELLEN) {
            Fx.blendung(world, mitte, 100000, 1f, 0xFFFFF0);
            for (ServerPlayerEntity sp : world.getPlayers()) {
                Fx.ton(world, sp.getX(), sp.getY() + 20, sp.getZ(), ModSounds.SONNENEXPLOSION, 4f, 0.8f);
                if (Fx.imFreien(world, sp)) sp.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 100, 0));
            }
        }
        if (alter < HITZE) {
            hitze((alter - SCHWELLEN) / (float) (HITZE - SCHWELLEN));
            return;
        }
        if (alter == HITZE) {
            for (ServerPlayerEntity sp : world.getPlayers()) Fx.ton(world, sp.getX(), sp.getY() + 20, sp.getZ(), ModSounds.WIND, 3f, 0.5f);
        }
        if (alter >= TOT && alter == TOT) Fx.warnung(world, mitte, 5000, "EINE NEUE SONNE", "Das Licht kehrt zurück ...");
        if (alter >= ENDE) {
            world.setTimeOfDay(zeitVorher + alter);
            stoppen();
        }
    }

    /** Hitzewelle: verbrennt die Oberflaeche rund um alle Spieler, wer im Freien ist, faengt Feuer. */
    private void hitze(float anteil) {
        float staerke = anteil < 0.15f ? anteil / 0.15f : 1f - Math.max(0, anteil - 0.7f) / 0.3f;
        if (alter % 3 == 0) Fx.wackeln(world, mitte, 100000, 0.4f * staerke, ModNetz.ART_SONSTIGES);
        for (ServerPlayerEntity sp : world.getPlayers()) {
            if (!sp.isSpectator() && Fx.imFreien(world, sp) && alter % 10 == 0) {
                sp.setOnFireFor(4);
                sp.damage(world.getDamageSources().inFire(), 1.5f * staerke);
            }
            // Funken und Hitzeflimmern
            Fx.partikel(world, ModPartikel.GLUT, sp.getX(), sp.getY() + 12, sp.getZ(), (int) (12 * staerke), 30, 8, 30, 0.1);
            if (!zerstoerungAn()) continue;
            int n = (int) (70 * staerke);
            for (int i = 0; i < n; i++) {
                double x = sp.getX() + random.nextGaussian() * 50, z = sp.getZ() + random.nextGaussian() * 50;
                if (!Fx.geladen(world, (int) Math.floor(x), (int) Math.floor(z))) continue;
                BlockPos p = Fx.oberflaeche(world, x, z);
                versengen(p);
            }
        }
        Box box = new Box(mitte.x - 400, world.getBottomY(), mitte.z - 400, mitte.x + 400, world.getTopY(), mitte.z + 400);
        if (alter % 20 == 0) {
            for (Entity e : world.getOtherEntities(null, box, e -> e instanceof LivingEntity && !(e instanceof ServerPlayerEntity))) {
                if (Fx.imFreien(world, e)) {
                    e.setOnFireFor(6);
                    e.damage(world.getDamageSources().inFire(), 3f * staerke);
                }
            }
        }
    }

    private void versengen(BlockPos p) {
        BlockState s = world.getBlockState(p);
        if (s.isIn(BlockTags.LEAVES)) {
            world.setBlockState(p, random.nextInt(3) == 0 ? AbstractFireBlock.getState(world, p) : Blocks.AIR.getDefaultState());
        } else if (s.isIn(BlockTags.LOGS)) {
            BlockState kohle = ModBloecke.VERKOHLTER_STAMM.getDefaultState();
            if (s.contains(PillarBlock.AXIS)) kohle = kohle.with(PillarBlock.AXIS, s.get(PillarBlock.AXIS));
            world.setBlockState(p, kohle);
        } else if (s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.PODZOL) || s.isOf(Blocks.MYCELIUM)) {
            world.setBlockState(p, ModBloecke.VERBRANNTE_ERDE.getDefaultState());
            if (random.nextInt(5) == 0 && world.isAir(p.up())) world.setBlockState(p.up(), AbstractFireBlock.getState(world, p.up()));
        } else if (s.isOf(Blocks.WATER)) {
            world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            Fx.partikel(world, ModPartikel.DAMPF, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 2, 0.3, 0.2, 0.3, 0.02);
        } else if (s.isOf(Blocks.SAND) || s.isOf(Blocks.RED_SAND)) {
            if (random.nextInt(3) == 0) world.setBlockState(p, Blocks.GLASS.getDefaultState());
        } else if (s.isOf(Blocks.SNOW) || s.isOf(Blocks.ICE) || s.isOf(Blocks.SNOW_BLOCK) || s.isOf(Blocks.POWDER_SNOW)) {
            world.setBlockState(p, Blocks.AIR.getDefaultState());
        } else if (s.isReplaceable() || s.isIn(BlockTags.FLOWERS) || s.isIn(BlockTags.CROPS)) {
            world.setBlockState(p, random.nextInt(2) == 0 ? AbstractFireBlock.getState(world, p) : Blocks.AIR.getDefaultState());
        } else if ((s.isIn(BlockTags.PLANKS) || s.isIn(BlockTags.WOOL)) && world.isAir(p.up())) {
            world.setBlockState(p.up(), AbstractFireBlock.getState(world, p.up()));
        }
    }

    @Override
    public void stoppen() {
        if (alter < ENDE) world.setTimeOfDay(zeitVorher + alter);
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return Typ.SONNENEXPLOSION;
    }

    @Override
    public Vec3d getPosition() {
        return mitte;
    }
}
