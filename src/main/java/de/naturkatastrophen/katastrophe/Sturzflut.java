package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.registry.ModPartikel;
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
import net.minecraft.entity.Entity;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

/**
 * Sturzflut: nach Starkregen steigt ein Fluss oder See innerhalb von Sekunden ueber die Ufer und
 * ueberflutet die Niederungen. Danach sinkt das Wasser wieder und hinterlaesst Schlamm.
 */
public class Sturzflut extends Katastrophe {
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.MOVED;
    private static final int FLAGS_WEG = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
    private static final int RADIUS = 85;
    private static final int MAX_SPALTEN = 26000;

    private final BlockPos quelle;
    private final int basis;
    private final int anstieg;
    private final List<List<BlockPos>> ebenen = new ArrayList<>();
    private final Set<Long> geflutet = new HashSet<>();
    private final int anstiegsDauer = 640, halteDauer = 560;
    private int phaseSinken = -1;
    private final double stromX, stromZ;

    public Sturzflut(ServerWorld world, BlockPos quelle, int wasserspiegel) {
        super(world);
        this.quelle = quelle;
        this.basis = wasserspiegel;
        this.anstieg = 5 + random.nextInt(3);
        double a = random.nextDouble() * Math.PI * 2;
        this.stromX = Math.cos(a);
        this.stromZ = Math.sin(a);
        wetter(WetterTyp.STARKREGEN, quelle.getX(), quelle.getZ(), 160f);
        world.setWeather(0, 4000, true, true);
    }

    @Override
    protected void tickIntern() {
        if (wetter != null) {
            float s = phaseSinken < 0 ? MathHelper.clamp(alter / 200f, 0, 1) : MathHelper.clamp(1 - (alter - phaseSinken) / 400f, 0, 1);
            wetter.setzen(quelle.getX(), quelle.getZ(), s);
            wetter.wind(stromX * 0.12, stromZ * 0.12);
        }
        int schritt = anstiegsDauer / anstieg;
        if (phaseSinken < 0) {
            if (alter > 60 && (alter - 60) % schritt == 0 && ebenen.size() < anstieg) {
                ebeneFluten(basis + ebenen.size());
                Fx.ton(world, quelle.getX(), basis + 2, quelle.getZ(), ModSounds.TSUNAMI, 6f, 1.3f);
            }
            if (alter > 60 + anstiegsDauer + halteDauer) phaseSinken = alter;
        } else {
            int seit = alter - phaseSinken;
            if (seit % (schritt + 20) == 0 && !ebenen.isEmpty()) {
                ebeneLeeren(ebenen.remove(ebenen.size() - 1));
            }
            if (ebenen.isEmpty()) {
                schlamm();
                stoppen();
                return;
            }
        }
        stroemung();
    }

    /** Flutet alle Luftstellen auf Hoehe y, die mit dem Wasser verbunden sind (Flutfuellung). */
    private void ebeneFluten(int y) {
        List<BlockPos> gesetzt = new ArrayList<>();
        ArrayDeque<BlockPos> offen = new ArrayDeque<>();
        Set<Long> gesehen = new HashSet<>();
        // Start: alle Wasserstellen der Ebene darunter, sonst die Quelle
        for (BlockPos p : ebenen.isEmpty() ? List.of(quelle.withY(y)) : ebenen.get(ebenen.size() - 1)) {
            BlockPos q = p.withY(y);
            if (gesehen.add(q.asLong())) offen.add(q);
        }
        if (ebenen.isEmpty()) {
            for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) {
                BlockPos q = quelle.add(dx, 0, dz).withY(y);
                if (gesehen.add(q.asLong())) offen.add(q);
            }
        }
        BlockState wasser = Blocks.WATER.getDefaultState();
        while (!offen.isEmpty() && gesetzt.size() < MAX_SPALTEN) {
            BlockPos p = offen.poll();
            int dx = p.getX() - quelle.getX(), dz = p.getZ() - quelle.getZ();
            if (dx * dx + dz * dz > RADIUS * RADIUS || !Fx.geladen(world, p.getX(), p.getZ())) continue;
            BlockState st = world.getBlockState(p);
            boolean frei = st.isAir() || (zerstoerungAn() && st.isReplaceable() && st.getFluidState().isEmpty())
                    || st.isIn(BlockTags.FLOWERS) || st.isIn(BlockTags.CROPS);
            boolean nass = st.isOf(Blocks.WATER);
            if (!frei && !nass) continue;
            if (frei) {
                world.setBlockState(p, wasser, FLAGS);
                gesetzt.add(p);
                geflutet.add(BlockPos.asLong(p.getX(), 0, p.getZ()));
            }
            for (BlockPos n : new BlockPos[]{p.north(), p.south(), p.east(), p.west()}) {
                if (gesehen.add(n.asLong())) offen.add(n);
            }
        }
        ebenen.add(gesetzt);
    }

    private void ebeneLeeren(List<BlockPos> ebene) {
        for (BlockPos p : ebene) {
            if (world.getBlockState(p).isOf(Blocks.WATER)) world.setBlockState(p, Blocks.AIR.getDefaultState(), FLAGS_WEG);
        }
        // verirrtes, fliessendes Wasser direkt darueber/daneben entfernen
        for (BlockPos p : ebene) {
            BlockPos q = p.up();
            BlockState s = world.getBlockState(q);
            if (s.isOf(Blocks.WATER) && !s.getFluidState().isStill()) world.setBlockState(q, Blocks.AIR.getDefaultState(), FLAGS_WEG);
        }
    }

    /** Stroemung reisst Wesen mit, Schaum und Treibgut auf der Oberflaeche. */
    private void stroemung() {
        if (ebenen.isEmpty()) return;
        List<BlockPos> oben = ebenen.get(ebenen.size() - 1);
        if (oben.isEmpty()) return;
        for (int i = 0; i < 18; i++) {
            BlockPos p = oben.get(random.nextInt(oben.size()));
            boolean nahe = false;
            for (ServerPlayerEntity sp : world.getPlayers()) if (sp.squaredDistanceTo(Vec3d.ofCenter(p)) < 120 * 120) nahe = true;
            if (!nahe) continue;
            Fx.partikelGenau(world, i % 3 == 0 ? ModPartikel.TRUEMMER : ModPartikel.SPRITZER, p.getX() + random.nextDouble(),
                    p.getY() + 1.05, p.getZ() + random.nextDouble(), stromX * 0.25, 0.02, stromZ * 0.25);
            if (i % 6 == 0) Fx.partikelGenau(world, ModPartikel.WASSERNEBEL, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5,
                    stromX * 0.1, 0.03, stromZ * 0.1);
        }
        if (alter % 2 == 0) {
            Box box = new Box(quelle).expand(RADIUS, 12, RADIUS);
            for (Entity e : world.getOtherEntities(null, box, e -> e.isTouchingWater() && !e.isSpectator())) {
                if (geflutet.contains(BlockPos.asLong(e.getBlockX(), 0, e.getBlockZ()))) schubsen(e, stromX * 0.06, 0.01, stromZ * 0.06);
            }
        }
    }

    /** Zurueck bleibt Schlamm in den Niederungen. */
    private void schlamm() {
        if (!zerstoerungAn()) return;
        List<Long> liste = new ArrayList<>(geflutet);
        for (int i = 0; i < Math.min(900, liste.size() / 3); i++) {
            long k = liste.get(random.nextInt(liste.size()));
            int x = BlockPos.unpackLongX(k), z = BlockPos.unpackLongZ(k);
            if (!Fx.geladen(world, x, z)) continue;
            BlockPos p = new BlockPos(x, world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
            BlockState s = world.getBlockState(p);
            if (s.isOf(Blocks.GRASS_BLOCK) || s.isOf(Blocks.DIRT) || s.isOf(Blocks.FARMLAND) || s.isOf(Blocks.SAND)) {
                world.setBlockState(p, Blocks.MUD.getDefaultState());
            }
        }
    }

    @Override
    public void stoppen() {
        for (int i = ebenen.size() - 1; i >= 0; i--) ebeneLeeren(ebenen.get(i));
        ebenen.clear();
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return Typ.STURZFLUT;
    }

    @Override
    public Vec3d getPosition() {
        return Vec3d.ofCenter(quelle.withY(basis));
    }
}
