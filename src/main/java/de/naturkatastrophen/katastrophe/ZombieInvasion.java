package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.HubschrauberEntity;
import de.naturkatastrophen.entity.InvasionsZombieEntity;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.entity.SpawnReason;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Zombie-Invasion in drei Wellen unter einem blutroten Himmel. Die Zombies kriechen aus der Erde, bauen sich
 * zu dir hoch, graben sich durch, sprengen Waende, springen dich an und stapeln sich. Ab der zweiten Welle
 * kreisen Zombie-Hubschrauber ueber dir und werfen Nachschub und TNT ab.
 */
public class ZombieInvasion extends Katastrophe {
    private static final int[] WELLEN = {60, 1100, 2200};
    private static final int[] ANZAHL = {10, 16, 24};
    private static final int[] HUBSCHRAUBER = {0, 1, 2};
    private static final int MAX_ZOMBIES = 70;
    private static final int ENDE = 4400;

    private final Vec3d mitte;
    private final List<InvasionsZombieEntity> zombies = new ArrayList<>();
    private final List<HubschrauberEntity> hubschrauber = new ArrayList<>();
    private int welle;

    public ZombieInvasion(ServerWorld world, Vec3d mitte) {
        super(world);
        this.mitte = mitte;
        wetter(WetterTyp.BLUTMOND, mitte.x, mitte.z, 230);
    }

    @Override
    protected void tickIntern() {
        float s = MathHelper.clamp(alter / 160f, 0, 1) * MathHelper.clamp((ENDE - alter) / 160f, 0, 1);
        if (wetter != null) wetter.setzen(mitte.x, mitte.z, s);
        zombies.removeIf(z -> z.isRemoved() || !z.isAlive());
        hubschrauber.removeIf(h -> h.isRemoved() || !h.isAlive());

        if (welle < WELLEN.length && alter == WELLEN[welle]) {
            welleStarten(welle);
            welle++;
        }
        if (alter % 200 == 0) {
            for (ServerPlayerEntity sp : spielerInDerNaehe()) Fx.ton(world, sp.getX(), sp.getY(), sp.getZ(), ModSounds.HORDE, 3f, 0.8f + random.nextFloat() * 0.2f);
        }
        // Ende: alle Wellen vorbei und (fast) alle besiegt, oder Zeit um
        boolean geschafft = welle >= WELLEN.length && alter > WELLEN[WELLEN.length - 1] + 400 && zombies.size() < 3 && hubschrauber.isEmpty();
        if (geschafft || alter >= ENDE) {
            if (geschafft) Fx.warnung(world, mitte, 300, "INVASION ABGEWEHRT", "Die Horde ist besiegt!");
            stoppen();
        }
    }

    private List<ServerPlayerEntity> spielerInDerNaehe() {
        return world.getPlayers(p -> p.squaredDistanceTo(mitte) < 220 * 220);
    }

    private void welleStarten(int w) {
        List<ServerPlayerEntity> spieler = spielerInDerNaehe();
        if (spieler.isEmpty()) return;
        if (w > 0) Fx.warnung(world, mitte, 300, "WELLE " + (w + 1), w == 2 ? "Die letzte und größte Welle!" : "Sie kommen wieder – mehr als zuvor!");
        for (ServerPlayerEntity sp : spieler) {
            int n = ANZAHL[w];
            for (int i = 0; i < n && zombies.size() < MAX_ZOMBIES; i++) zombieSpawnen(sp);
            for (int i = 0; i < HUBSCHRAUBER[w]; i++) hubschrauberSpawnen(sp);
            Fx.ton(world, sp.getX(), sp.getY(), sp.getZ(), ModSounds.HORDE, 5f, 0.7f);
        }
    }

    private void zombieSpawnen(ServerPlayerEntity sp) {
        for (int versuch = 0; versuch < 10; versuch++) {
            double a = random.nextDouble() * Math.PI * 2, d = 20 + random.nextDouble() * 22;
            int x = MathHelper.floor(sp.getX() + Math.cos(a) * d), z = MathHelper.floor(sp.getZ() + Math.sin(a) * d);
            if (!Fx.geladen(world, x, z)) continue;
            int y = Fx.bodenY(world, x, z);
            BlockPos p = new BlockPos(x, y, z);
            if (!world.getBlockState(p.down()).getFluidState().isEmpty() || !world.isAir(p) || !world.isAir(p.up())) continue;
            InvasionsZombieEntity zb = ModEntities.INVASIONS_ZOMBIE.create(world);
            if (zb == null) return;
            zb.refreshPositionAndAngles(x + 0.5, y, z + 0.5, random.nextFloat() * 360, 0);
            zb.initialize(world, world.getLocalDifficulty(p), SpawnReason.EVENT, null, null);
            int r = random.nextInt(100);
            zb.ausruesten(r < 38 ? InvasionsZombieEntity.GRAEBER : r < 62 ? InvasionsZombieEntity.BAUMEISTER
                    : r < 78 ? InvasionsZombieEntity.SPRENGMEISTER : InvasionsZombieEntity.SPRINGER);
            if (!sp.isSpectator() && !sp.isCreative()) zb.setTarget(sp);
            world.spawnEntity(zb);
            zombies.add(zb);
            // kriecht aus der Erde
            BlockState boden = world.getBlockState(p.down());
            world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, boden), x + 0.5, y + 0.2, z + 0.5, 25, 0.4, 0.2, 0.4, 0.1);
            return;
        }
    }

    private void hubschrauberSpawnen(ServerPlayerEntity sp) {
        HubschrauberEntity h = ModEntities.HUBSCHRAUBER.create(world);
        if (h == null) return;
        double a = random.nextDouble() * Math.PI * 2;
        double y = Math.min(world.getTopY() - 10, sp.getY() + 35);
        h.refreshPositionAndAngles(sp.getX() + Math.cos(a) * 70, y, sp.getZ() + Math.sin(a) * 70, 0, 0);
        world.spawnEntity(h);
        hubschrauber.add(h);
        Fx.warnung(world, sp.getPos(), 50, "ZOMBIE-HUBSCHRAUBER", "Hol ihn mit Pfeilen vom Himmel!");
    }

    @Override
    public void stoppen() {
        for (InvasionsZombieEntity z : zombies) z.zerfallen();
        // auch die aus den Hubschraubern abgeworfenen
        net.minecraft.util.math.Box box = new net.minecraft.util.math.Box(mitte.x - 300, world.getBottomY(), mitte.z - 300,
                mitte.x + 300, world.getTopY(), mitte.z + 300);
        for (InvasionsZombieEntity z : world.getEntitiesByType(ModEntities.INVASIONS_ZOMBIE, box, e -> true)) z.zerfallen();
        for (HubschrauberEntity h : hubschrauber) h.abziehen();
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return Typ.ZOMBIES;
    }

    @Override
    public Vec3d getPosition() {
        return mitte;
    }
}
