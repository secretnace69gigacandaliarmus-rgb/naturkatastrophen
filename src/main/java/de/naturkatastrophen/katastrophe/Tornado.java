package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.HagelkornEntity;
import de.naturkatastrophen.entity.LavabombeEntity;
import de.naturkatastrophen.entity.MeteorEntity;
import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.entity.TruemmerEntity;
import de.naturkatastrophen.physik.Kraftfeld;
import de.naturkatastrophen.physik.Kraftfelder;
import de.naturkatastrophen.registry.ModBloecke;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.AbstractFireBlock;
import net.minecraft.block.Block;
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
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Tornado in sieben Formen (Seil, Kegel, Keil, Mehrfachwirbel, Wasserhose, Feuerwirbel, Staubteufel).
 * Erst zieht die Superzelle auf, dann senkt sich der Trichter. Das Windfeld (Rankine-Wirbel mit Einstroemung
 * am Boden, Aufwind im Kern und Ausstroemung oben) wirkt als Kraftfeld: Truemmer, ganze Baeume und Wesen
 * kreisen spiralfoermig nach oben und werden oben herausgeschleudert.
 */
public class Tornado extends Katastrophe implements Kraftfeld {
    private static final int VORLAUF = 160;

    private final int form;
    private final float groesse;
    private final int ef;
    private double x, y, z;
    private double richtung;
    @Nullable private UUID ziel;
    private final int dauer;
    @Nullable private TornadoEntity entity;
    private final List<TruemmerEntity> truemmer = new ArrayList<>();
    private final int maxTruemmer;
    private float wasserhoseSchwaechung = 1f;
    private float s;
    private final boolean eigenesWetter;

    public Tornado(ServerWorld world, Vec3d start, double startRichtung, @Nullable UUID ziel, int form, float groesse) {
        this(world, start, startRichtung, ziel, form, groesse, true);
    }

    public Tornado(ServerWorld world, Vec3d start, double startRichtung, @Nullable UUID ziel, int form, float groesse,
                   boolean eigenesWetter) {
        super(world);
        this.form = form;
        this.groesse = groesse;
        this.eigenesWetter = eigenesWetter;
        this.x = start.x;
        this.z = start.z;
        this.y = Fx.bodenY(world, MathHelper.floor(x), MathHelper.floor(z));
        this.richtung = startRichtung;
        this.ziel = ziel;
        this.ef = switch (form) {
            case TornadoEntity.SEIL -> groesse > 1.1f ? 2 : 1;
            case TornadoEntity.KEIL -> groesse > 1.55f ? 5 : 4;
            case TornadoEntity.MEHRFACH -> groesse > 1.3f ? 4 : 3;
            case TornadoEntity.WASSERHOSE, TornadoEntity.STAUBTEUFEL -> 0;
            case TornadoEntity.FEUER -> 2;
            default -> groesse > 1.2f ? 3 : 2;
        };
        int basis = switch (form) {
            case TornadoEntity.SEIL -> 1100;
            case TornadoEntity.KEIL -> 1900;
            case TornadoEntity.MEHRFACH -> 1700;
            case TornadoEntity.WASSERHOSE -> 1000;
            case TornadoEntity.FEUER -> 900;
            case TornadoEntity.STAUBTEUFEL -> 500;
            default -> 1500;
        };
        int vorlauf = form == TornadoEntity.STAUBTEUFEL ? 0 : VORLAUF;
        this.dauer = vorlauf + basis + random.nextInt(600);
        this.maxTruemmer = switch (form) {
            case TornadoEntity.KEIL -> 160;
            case TornadoEntity.MEHRFACH -> 120;
            case TornadoEntity.SEIL -> 50;
            case TornadoEntity.WASSERHOSE, TornadoEntity.STAUBTEUFEL -> 12;
            case TornadoEntity.FEUER -> 40;
            default -> 95;
        };

        this.entity = ModEntities.TORNADO.create(world);
        if (entity != null) {
            entity.setPosition(x, y, z);
            entity.setForm(form);
            entity.setGroesse(groesse);
            world.spawnEntity(entity);
        }
        if (eigenesWetter && form != TornadoEntity.STAUBTEUFEL) {
            WetterTyp wt = form == TornadoEntity.FEUER ? WetterTyp.RAUCH
                    : form == TornadoEntity.WASSERHOSE ? WetterTyp.GEWITTER : WetterTyp.SUPERZELLE;
            wetter(wt, x, z, form == TornadoEntity.FEUER ? 110 : 190 + 40 * groesse);
        }
        Kraftfelder.hinzufuegen(this);
        if (form != TornadoEntity.STAUBTEUFEL) voegelFliehen(new Vec3d(x, y, z), 5);
    }

    public int getForm() {
        return form;
    }

    /** Staerke auf der Enhanced-Fujita-Skala (0..5). */
    public int ef() {
        return ef;
    }

    @Override
    public String warnTitel() {
        if (form == TornadoEntity.WASSERHOSE) return "WASSERHOSE";
        if (form == TornadoEntity.FEUER) return getTyp().warnung;
        return "EF" + ef + "-TORNADO";
    }

    @Override
    protected void tickIntern() {
        if (alter > dauer || entity == null || entity.isRemoved()) {
            stoppen();
            return;
        }
        bewegen();
        if (istBeendet()) return;

        s = staerke();
        entity.setPosition(x, y, z);
        entity.setStaerke(s);
        entity.lebenszeichen();
        if (wetter != null) {
            float himmel = MathHelper.clamp(alter / 200f, 0f, 1f) * MathHelper.clamp((dauer - alter) / 200f, 0f, 1f);
            wetter.setzen(x, z, himmel);
            wetter.wind(Math.cos(richtung) * 0.2, Math.sin(richtung) * 0.2);
        }
        if (alter % 100 == 0) tiereFliehen(new Vec3d(x, y, z), 70);
        if (s <= 0.01f) return;

        wind();
        truemmer.removeIf(Entity::isRemoved);
        if (zerstoerungAn() && s > 0.3f) zerstoeren();
        if (form == TornadoEntity.FEUER) feuerLegen();

        if (alter % 2 == 0) Fx.wackeln(world, new Vec3d(x, y, z), 70 + ef * 12, (0.3f + 0.08f * ef) * s * groesse, ModNetz.ART_SONSTIGES);
        if (form != TornadoEntity.FEUER && form != TornadoEntity.STAUBTEUFEL && random.nextInt(120) == 0) blitz();
        if (ef >= 4 && alter % 60 == 0) Fx.ton(world, x, y + 10, z, ModSounds.TORNADO, 6f + ef, 0.6f);
    }

    /** Vorlauf (Superzelle zieht auf), Trichter senkt sich, Reifephase, Aufloesung. */
    private float staerke() {
        int vorlauf = form == TornadoEntity.STAUBTEUFEL ? 0 : VORLAUF;
        float entstehen = MathHelper.clamp((alter - vorlauf) / 240f, 0f, 1f);
        float aufloesen = MathHelper.clamp((dauer - alter) / 260f, 0f, 1f);
        float st = Math.min(entstehen * entstehen * (3 - 2 * entstehen), aufloesen) * wasserhoseSchwaechung;
        return MathHelper.clamp(st * (0.9f + 0.1f * (float) Math.sin(alter * 0.05)), 0f, 1f);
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
        double tempo = alter < VORLAUF && form != TornadoEntity.STAUBTEUFEL ? 0.05
                : form == TornadoEntity.KEIL ? 0.15 : form == TornadoEntity.STAUBTEUFEL ? 0.12 : 0.2;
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

    // ------------------------------------------------------------ Windfeld

    private float kern() {
        return TornadoEntity.trichterRadius(0.05f, s, form, groesse) * 1.15f + 0.8f;
    }

    private double vMax() {
        return (0.42 + 0.09 * ef + 0.2 * (groesse - 0.8)) * s;
    }

    /**
     * Sollgeschwindigkeit der Luft an einer Stelle: Drehung (Rankine), Einstroemung in Bodennaehe,
     * Aufwind im Trichter, Ausstroemung an der Wolkenbasis. null ausserhalb.
     */
    @Nullable
    private Vec3d luft(Vec3d p) {
        if (s < 0.02f) return null;
        float hoehe = TornadoEntity.hoehe(form);
        double rel = p.y - y;
        if (rel < -6 || rel > hoehe + 20) return null;
        float t = (float) MathHelper.clamp(rel / hoehe, 0, 1);
        double cx = x + TornadoEntity.versatzX(t, alter, form);
        double cz = z + TornadoEntity.versatzZ(t, alter, form);
        double dx = p.x - cx, dz = p.z - cz;
        double r = Math.sqrt(dx * dx + dz * dz);
        float kern = kern();
        double einfluss = Math.max(30, kern * 4.0);
        if (r > einfluss) return null;
        double ux = r > 0.01 ? dx / r : 0, uz = r > 0.01 ? dz / r : 0;
        double vm = vMax();
        double vt = vm * (r < kern ? r / kern : kern / r);
        double tx = -uz * vt, tz = ux * vt;
        // Saugwirbel des Mehrfachwirbels: kleine, extrem schnelle Wirbel, die um das Zentrum kreisen
        if (form == TornadoEntity.MEHRFACH) {
            double trichter = TornadoEntity.trichterRadius(t, s, form, groesse);
            for (int n = 0; n < 4; n++) {
                double w = alter * 0.07 + n * Math.PI / 2 + t * 1.3;
                double sx = cx + Math.cos(w) * trichter * 0.55, sz = cz + Math.sin(w) * trichter * 0.55;
                double ex = p.x - sx, ez = p.z - sz;
                double er = Math.sqrt(ex * ex + ez * ez);
                double sk = 2.5 * groesse;
                if (er < sk * 4) {
                    double sv = vm * 0.9 * (er < sk ? er / sk : sk / er);
                    tx += -ez / Math.max(0.1, er) * sv;
                    tz += ex / Math.max(0.1, er) * sv;
                }
            }
        }
        double trichter = TornadoEntity.trichterRadius(t, s, form, groesse) * 1.25 + 1.0;
        double vr = rel < 16 ? -0.4 * vt : 0.0;
        double vy = 0;
        if (r < trichter) vy = (0.5 + 0.5 * s + 0.06 * ef) * (1 - 0.6 * r / trichter);
        if (rel > hoehe - 14) {        // oben: raus aus dem Trichter, die Truemmer regnen ringsum herab
            vr = 0.55 * vm;
            vy *= 0.25;
        }
        return new Vec3d(tx + ux * vr, vy, tz + uz * vr);
    }

    @Nullable
    @Override
    public Vec3d beschleunigung(Vec3d pos, Vec3d v) {
        Vec3d soll = luft(pos);
        if (soll == null) return null;
        return soll.subtract(v).multiply(0.14);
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
    public double daempfung() {
        return 0.985;
    }

    private void wind() {
        float hoehe = TornadoEntity.hoehe(form);
        double einfluss = Math.max(30, kern() * 4.0);
        Box box = new Box(x - einfluss, y - 6, z - einfluss, x + einfluss, y + hoehe, z + einfluss);
        float kern = kern();

        for (Entity e : world.getOtherEntities(entity, box, e -> !e.isSpectator() && !(e instanceof TornadoEntity)
                && !(e instanceof TruemmerEntity) && !(e instanceof LavabombeEntity) && !(e instanceof MeteorEntity)
                && !(e instanceof HagelkornEntity))) {
            if (e instanceof PlayerEntity p && p.getAbilities().flying) continue;
            Vec3d soll = luft(e.getPos());
            if (soll == null) continue;
            double k = (e instanceof ItemEntity || e instanceof FallingBlockEntity) ? 0.3
                    : e instanceof PlayerEntity ? 0.12 : 0.16;
            if (form == TornadoEntity.STAUBTEUFEL) k *= 0.4;
            Vec3d v = e.getVelocity();
            double nvx = v.x + (soll.x - v.x) * k;
            double nvz = v.z + (soll.z - v.z) * k;
            double nvy = v.y;
            if (soll.y > 0.05) {
                // im Trichter hochgerissen: Wesen fliegen spiralfoermig mit
                nvy = Math.min(1.1, nvy + soll.y * 0.16 + 0.03);
                e.fallDistance = 0;
            }
            e.setVelocity(nvx, nvy, nvz);
            e.velocityModified = true;

            double dx = e.getX() - x, dz = e.getZ() - z;
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r < kern && alter % 12 == 0 && e instanceof LivingEntity && form != TornadoEntity.STAUBTEUFEL) {
                e.damage(world.getDamageSources().generic(), 1.5f + 0.7f * ef);
            }
            if (form == TornadoEntity.FEUER && r < kern + 2) e.setOnFireFor(8);
        }
    }

    // ------------------------------------------------------------ Zerstoerung

    private float maxHaerte(boolean imKern) {
        if (!imKern) return ef >= 4 ? 2.0f : ef >= 2 ? 0.8f : 0.5f;
        return switch (ef) {
            case 0 -> 0.6f;
            case 1 -> 1.6f;
            case 2 -> 2.2f;
            case 3 -> 3.0f;
            case 4 -> 4.0f;
            default -> 5.5f;
        };
    }

    private void zerstoeren() {
        float kern = kern();
        int versuche = MathHelper.clamp((int) (kern * (1.0f + 0.25f * ef)), 3, 30);
        if (form == TornadoEntity.STAUBTEUFEL) versuche = 2;

        for (int i = 0; i < versuche; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(random.nextDouble()) * (kern + 5);
            int bx = MathHelper.floor(x + Math.cos(a) * r), bz = MathHelper.floor(z + Math.sin(a) * r);
            if (!Fx.geladen(world, bx, bz)) continue;
            BlockPos oben = new BlockPos(bx, world.getTopY(Heightmap.Type.WORLD_SURFACE, bx, bz) - 1, bz);
            BlockState st = world.getBlockState(oben);
            if (st.isAir() || !st.getFluidState().isEmpty()) continue;
            boolean imKern = r < kern;
            if ((st.isIn(BlockTags.LOGS) || st.isIn(BlockTags.LEAVES)) && (imKern || ef >= 3) && ef >= 1) {
                baumEntwurzeln(oben);
                continue;
            }
            if (st.isReplaceable() || st.isIn(BlockTags.LEAVES) || st.isIn(BlockTags.FLOWERS)) {
                world.breakBlock(oben, false);
                continue;
            }
            if (!Fx.zerstoerbar(world, oben, st, maxHaerte(imKern))) continue;
            world.setBlockState(oben, Blocks.AIR.getDefaultState());
            if (truemmer.size() < maxTruemmer && random.nextInt(3) > 0) {
                wegschleudern(Vec3d.ofCenter(oben), st, a, 0.7f + random.nextFloat() * 0.5f);
            }
        }

        // Schleifspur: im Kern wird der Boden abgetragen, bei EF4+ auch die oberste Erdschicht
        for (int i = 0; i < 2 + ef; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = random.nextDouble() * kern;
            int bx = MathHelper.floor(x + Math.cos(a) * r), bz = MathHelper.floor(z + Math.sin(a) * r);
            if (!Fx.geladen(world, bx, bz)) continue;
            BlockPos boden = new BlockPos(bx, Fx.bodenY(world, bx, bz) - 1, bz);
            BlockState st = world.getBlockState(boden);
            if (st.isOf(Blocks.GRASS_BLOCK) || st.isOf(Blocks.PODZOL) || st.isOf(Blocks.FARMLAND) || st.isOf(Blocks.MYCELIUM)) {
                world.setBlockState(boden, (form == TornadoEntity.FEUER ? ModBloecke.VERBRANNTE_ERDE
                        : random.nextBoolean() ? Blocks.COARSE_DIRT : Blocks.DIRT).getDefaultState());
            } else if (ef >= 4 && (st.isOf(Blocks.DIRT) || st.isOf(Blocks.COARSE_DIRT) || st.isOf(Blocks.SAND))
                    && random.nextInt(4) == 0 && truemmer.size() < maxTruemmer) {
                world.setBlockState(boden, Blocks.AIR.getDefaultState());
                wegschleudern(Vec3d.ofCenter(boden), st, a, 0.8f);
            }
        }

        // Laub wird im weiten Umkreis von den Baeumen gerissen
        int laub = 2 + ef * 2;
        for (int i = 0; i < laub; i++) {
            double la = random.nextDouble() * Math.PI * 2;
            double lr = random.nextDouble() * (kern + 14);
            int lx = MathHelper.floor(x + Math.cos(la) * lr), lz = MathHelper.floor(z + Math.sin(la) * lr);
            if (!Fx.geladen(world, lx, lz)) continue;
            BlockPos p = new BlockPos(lx, world.getTopY(Heightmap.Type.WORLD_SURFACE, lx, lz) - 1, lz);
            if (world.getBlockState(p).isIn(BlockTags.LEAVES)) world.breakBlock(p, false);
        }
    }

    /** Ein Block wird vom Wirbel erfasst: Startgeschwindigkeit entlang der Drehung und nach oben. */
    private void wegschleudern(Vec3d p, BlockState st, double winkel, float g) {
        Vec3d v = new Vec3d(-Math.sin(winkel) * 0.5, 0.4 + random.nextDouble() * 0.35, Math.cos(winkel) * 0.5);
        TruemmerEntity t = TruemmerEntity.erzeugen(world, p.add(0, 0.6, 0), st, v, g);
        if (t != null) {
            t.platzChance(0.4f).schaden(0.8f + 0.15f * ef);
            truemmer.add(t);
        }
    }

    /** Reisst einen ganzen Baum samt Wurzel aus: Stamm und Aeste fliegen als Truemmer mit. */
    private void baumEntwurzeln(BlockPos start) {
        Set<BlockPos> baum = new HashSet<>();
        ArrayDeque<BlockPos> offen = new ArrayDeque<>();
        offen.add(start);
        int maxY = start.getY() + 30;
        while (!offen.isEmpty() && baum.size() < 180) {
            BlockPos p = offen.poll();
            if (!baum.add(p)) continue;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos n = p.add(dx, dy, dz);
                        if (baum.contains(n) || n.getY() > maxY || Math.abs(n.getX() - start.getX()) > 7
                                || Math.abs(n.getZ() - start.getZ()) > 7) continue;
                        BlockState st = world.getBlockState(n);
                        if (st.isIn(BlockTags.LOGS) || st.isIn(BlockTags.LEAVES)) offen.add(n);
                    }
                }
            }
        }
        if (baum.isEmpty()) return;
        double a = Math.atan2(start.getZ() - z, start.getX() - x);
        for (BlockPos p : baum) {
            BlockState st = world.getBlockState(p);
            world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
            boolean stamm = st.isIn(BlockTags.LOGS);
            if (truemmer.size() >= maxTruemmer) continue;
            if (stamm || random.nextInt(4) == 0) {
                double w = a + Math.PI / 2 + random.nextGaussian() * 0.3;
                Vec3d v = new Vec3d(Math.cos(w) * 0.45, 0.45 + random.nextDouble() * 0.4, Math.sin(w) * 0.45);
                TruemmerEntity t = TruemmerEntity.erzeugen(world, Vec3d.ofCenter(p), st, v, stamm ? 1f : 0.8f);
                if (t != null) {
                    t.platzChance(stamm ? 0.3f : 0.03f).schaden(stamm ? 1.2f : 0.3f);
                    truemmer.add(t);
                }
            }
        }
        Fx.partikel(world, net.minecraft.particle.ParticleTypes.CLOUD, start.getX() + 0.5, start.getY(), start.getZ() + 0.5,
                12, 1.5, 1, 1.5, 0.05);
        world.playSound(null, start, net.minecraft.sound.SoundEvents.BLOCK_WOOD_BREAK, net.minecraft.sound.SoundCategory.BLOCKS, 3f, 0.5f);
    }

    private void feuerLegen() {
        float kern = kern() + 4;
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
        Kraftfelder.entfernen(this);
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
