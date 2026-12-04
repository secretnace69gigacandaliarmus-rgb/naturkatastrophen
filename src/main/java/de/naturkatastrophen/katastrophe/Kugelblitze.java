package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.KugelblitzEntity;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Ein Gewitter voller Kugelblitze, die durch die Gegend schweben, Schlaege austeilen und explodieren. */
public class Kugelblitze extends Katastrophe {
    private static final int DAUER = 2200;
    private final Vec3d mitte;
    private final List<KugelblitzEntity> kugeln = new ArrayList<>();

    public Kugelblitze(ServerWorld world, Vec3d mitte) {
        super(world);
        this.mitte = mitte;
        wetter(WetterTyp.GEWITTER, mitte.x, mitte.z, 180);
    }

    @Override
    protected void tickIntern() {
        float s = MathHelper.clamp(alter / 200f, 0, 1) * MathHelper.clamp((DAUER - alter) / 200f, 0, 1);
        if (wetter != null) wetter.setzen(mitte.x, mitte.z, s);
        kugeln.removeIf(Entity::isRemoved);
        if (alter >= DAUER) {
            stoppen();
            return;
        }
        if (alter > 120 && alter < DAUER - 300 && alter % 50 == 0 && kugeln.size() < 14) {
            for (ServerPlayerEntity sp : spielerNahe(mitte, 200)) {
                double a = random.nextDouble() * Math.PI * 2, d = 8 + random.nextDouble() * 22;
                int x = MathHelper.floor(sp.getX() + Math.cos(a) * d), z = MathHelper.floor(sp.getZ() + Math.sin(a) * d);
                if (!Fx.geladen(world, x, z)) continue;
                KugelblitzEntity k = ModEntities.KUGELBLITZ.create(world);
                if (k == null) continue;
                k.setPosition(x + 0.5, Fx.bodenY(world, x, z) + 1.5 + random.nextDouble() * 3, z + 0.5);
                k.setGroesse(0.4f + random.nextFloat() * 0.7f);
                world.spawnEntity(k);
                kugeln.add(k);
            }
        }
        if (random.nextInt(70) == 0) {
            for (ServerPlayerEntity sp : spielerNahe(mitte, 200)) {
                LightningEntity b = EntityType.LIGHTNING_BOLT.create(world);
                if (b == null) continue;
                double a = random.nextDouble() * Math.PI * 2, d = 20 + random.nextDouble() * 50;
                int x = MathHelper.floor(sp.getX() + Math.cos(a) * d), z = MathHelper.floor(sp.getZ() + Math.sin(a) * d);
                if (!Fx.geladen(world, x, z)) continue;
                b.refreshPositionAfterTeleport(x + 0.5, Fx.bodenY(world, x, z), z + 0.5);
                b.setCosmetic(!zerstoerungAn());
                world.spawnEntity(b);
            }
        }
    }

    @Override
    public void stoppen() {
        for (KugelblitzEntity k : kugeln) k.discard();
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return Typ.KUGELBLITZE;
    }

    @Override
    public Vec3d getPosition() {
        return mitte;
    }
}
