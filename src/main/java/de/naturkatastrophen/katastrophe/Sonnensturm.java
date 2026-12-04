package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Sonnensturm: geladene Teilchen treffen die Erde. Riesige Polarlichter wabern ueber den verdunkelten Himmel,
 * Blitze schlagen in Metall ein (Eisenbloecke, Schienen, Kupfer, Blitzableiter - und Spieler in Eisenruestung),
 * Lampen flackern, Tueren springen auf und zu.
 */
public class Sonnensturm extends Katastrophe {
    private static final int DAUER = 3000;
    private final Vec3d mitte;

    public Sonnensturm(ServerWorld world, Vec3d mitte) {
        super(world);
        this.mitte = mitte;
        wetter(WetterTyp.POLARLICHT, mitte.x, mitte.z, 700);
    }

    @Override
    protected void tickIntern() {
        float s = MathHelper.clamp(alter / 300f, 0, 1) * MathHelper.clamp((DAUER - alter) / 300f, 0, 1);
        if (wetter != null) wetter.setzen(mitte.x, mitte.z, s);
        if (alter >= DAUER) {
            stoppen();
            return;
        }
        if (s < 0.3f) return;
        for (ServerPlayerEntity sp : spielerNahe(mitte, 600)) {
            if (alter % 6 == 0) Fx.partikel(world, ModPartikel.FUNKE, sp.getX(), sp.getY() + 25, sp.getZ(), 6, 30, 8, 30, 0.05);
            if (random.nextInt(18) == 0) metallBlitz(sp);
            if (alter % 8 == 0) emp(sp);
            // Spieler in Metallruestung oder mit Metall in der Hand ziehen Blitze an
            if (Fx.imFreien(world, sp) && !sp.isSpectator() && metall(sp) && random.nextInt(500) == 0) blitz(sp.getBlockPos());
            if (Fx.imFreien(world, sp) && !sp.isSpectator() && random.nextInt(900) == 0) {
                sp.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, 160, 0));
            }
        }
    }

    private boolean metall(ServerPlayerEntity sp) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack st = sp.getEquippedStack(slot);
            if (st.isEmpty()) continue;
            String id = Registries.ITEM.getId(st.getItem()).getPath();
            if (id.contains("iron") || id.contains("chainmail") || id.contains("netherite") || id.contains("golden")) return true;
        }
        return false;
    }

    private static boolean istMetall(BlockState s) {
        String id = Registries.BLOCK.getId(s.getBlock()).getPath();
        return id.contains("iron") || id.contains("copper") || id.contains("rail") || id.contains("lightning_rod")
                || id.contains("anvil") || id.contains("chain") || id.contains("cauldron") || id.contains("hopper")
                || id.contains("gold_block") || id.contains("lantern") || id.contains("meteoreisen") || id.contains("alienlegierung");
    }

    /** Sucht Metall in der Naehe und laesst einen Blitz einschlagen. */
    private void metallBlitz(ServerPlayerEntity sp) {
        for (int i = 0; i < 40; i++) {
            BlockPos p = sp.getBlockPos().add(random.nextInt(49) - 24, random.nextInt(21) - 8, random.nextInt(49) - 24);
            if (!Fx.geladen(world, p.getX(), p.getZ())) continue;
            if (istMetall(world.getBlockState(p)) && world.isSkyVisible(p.up())) {
                blitz(p.up());
                return;
            }
        }
    }

    private void blitz(BlockPos p) {
        LightningEntity b = EntityType.LIGHTNING_BOLT.create(world);
        if (b == null) return;
        b.refreshPositionAfterTeleport(Vec3d.ofBottomCenter(p));
        b.setCosmetic(!zerstoerungAn());
        world.spawnEntity(b);
    }

    /** Elektromagnetischer Puls: Lampen flackern, Tueren und Klappen schlagen. */
    private void emp(ServerPlayerEntity sp) {
        for (int i = 0; i < 25; i++) {
            BlockPos p = sp.getBlockPos().add(random.nextInt(33) - 16, random.nextInt(13) - 4, random.nextInt(33) - 16);
            BlockState s = world.getBlockState(p);
            String id = Registries.BLOCK.getId(s.getBlock()).getPath();
            if (id.equals("redstone_lamp") && s.contains(Properties.LIT)) {
                world.setBlockState(p, s.with(Properties.LIT, !s.get(Properties.LIT)), 2);
                Fx.partikel(world, ModPartikel.FUNKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.1);
            } else if ((id.endsWith("_door") || id.endsWith("_trapdoor")) && s.contains(Properties.OPEN) && random.nextInt(4) == 0) {
                if (id.endsWith("_door") && s.contains(Properties.DOUBLE_BLOCK_HALF)
                        && s.get(Properties.DOUBLE_BLOCK_HALF) != net.minecraft.block.enums.DoubleBlockHalf.LOWER) continue;
                boolean offen = !s.get(Properties.OPEN);
                world.setBlockState(p, s.with(Properties.OPEN, offen), 10);
                if (id.endsWith("_door")) {
                    BlockState oben = world.getBlockState(p.up());
                    if (oben.isOf(s.getBlock())) world.setBlockState(p.up(), oben.with(Properties.OPEN, offen), 10);
                }
                world.playSound(null, p, offen ? SoundEvents.BLOCK_IRON_DOOR_OPEN : SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.BLOCKS, 1f, 1f);
                Fx.partikel(world, ModPartikel.FUNKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0.1);
            }
        }
    }

    @Override
    public Typ getTyp() {
        return Typ.SONNENSTURM;
    }

    @Override
    public Vec3d getPosition() {
        return mitte;
    }
}
