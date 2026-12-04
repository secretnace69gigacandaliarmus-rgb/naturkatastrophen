package de.naturkatastrophen.katastrophe;

import de.naturkatastrophen.entity.AlienEntity;
import de.naturkatastrophen.entity.MutterschiffEntity;
import de.naturkatastrophen.entity.UfoEntity;
import de.naturkatastrophen.registry.ModEntities;
import de.naturkatastrophen.registry.ModNetz;
import de.naturkatastrophen.registry.ModPartikel;
import de.naturkatastrophen.registry.ModSounds;
import de.naturkatastrophen.util.Fx;
import de.naturkatastrophen.wetter.WetterTyp;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

/**
 * Alien-Invasion: ein gigantisches Mutterschiff schiebt sich ueber den Himmel, kleine UFOs schwaermen aus,
 * schiessen mit Lasern und entfuehren Tiere, Aliens werden in Lichtsaeulen heruntergebeamt, und ab und zu
 * brennt der Todesstrahl des Mutterschiffs ein Loch in die Landschaft.
 */
public class AlienInvasion extends Katastrophe {
    private static final int ANKUNFT = 320;
    private static final int RUECKZUG = 3400;
    private static final int ENDE = 3800;

    private final Vec3d basis;
    private final Vec3d start;
    private Vec3d schwebePunkt;
    @Nullable private MutterschiffEntity schiff;
    private final List<UfoEntity> ufos = new ArrayList<>();
    private final List<AlienEntity> aliens = new ArrayList<>();
    private int todesstrahl = -1;
    @Nullable private Vec3d strahlZiel;
    private int beamen = -1;
    @Nullable private Vec3d beamZiel;

    public AlienInvasion(ServerWorld world, Vec3d basis, double winkel) {
        super(world);
        this.basis = basis;
        double hoehe = Math.min(world.getTopY() - 20, basis.y + 80);
        this.start = new Vec3d(basis.x + Math.cos(winkel) * 160, hoehe + 25, basis.z + Math.sin(winkel) * 160);
        this.schwebePunkt = new Vec3d(basis.x + Math.cos(winkel) * 25, hoehe, basis.z + Math.sin(winkel) * 25);
        schiff = ModEntities.MUTTERSCHIFF.create(world);
        if (schiff != null) {
            schiff.setPosition(start);
            world.spawnEntity(schiff);
        }
        wetter(WetterTyp.ALIEN, basis.x, basis.z, 280);
        Fx.ton(world, basis.x, basis.y + 30, basis.z, ModSounds.MUTTERSCHIFF, 30f, 0.8f);
        voegelFliehen(basis, 6);
    }

    @Override
    protected void tickIntern() {
        float sichtbar = MathHelper.clamp(alter / 200f, 0, 1) * MathHelper.clamp((ENDE - alter) / 200f, 0, 1);
        if (wetter != null) wetter.setzen(basis.x, basis.z, sichtbar);
        ufos.removeIf(Entity::isRemoved);
        aliens.removeIf(a -> a.isRemoved() || !a.isAlive());

        Vec3d pos = schiffPosition();
        if (schiff != null) {
            schiff.lebenszeichen();
            schiff.setPosition(pos);
        }
        if (alter % 160 == 0) Fx.ton(world, pos.x, pos.y, pos.z, ModSounds.MUTTERSCHIFF, 25f, 0.7f + random.nextFloat() * 0.2f);
        if (alter % 3 == 0) Fx.wackeln(world, pos, 160, 0.12f, ModNetz.ART_SONSTIGES);
        if (alter == ANKUNFT) Fx.warnung(world, basis, 400, "SIE SIND DA", "UFOs! Schieß sie mit Pfeilen ab!");

        if (alter >= ANKUNFT && alter < RUECKZUG) {
            if (alter % 140 == 0 && ufos.size() < 6) ufoStarten(pos);
            if (alter % 220 == 40 && aliens.size() < 20 && beamen < 0) {
                beamen = 0;
                beamZiel = landePunkt(10, 26);
            }
            if (alter % 520 == 300 && todesstrahl < 0) {
                todesstrahl = 0;
                strahlZiel = landePunkt(14, 36);
                if (strahlZiel != null) Fx.warnung(world, basis, 300, "TODESSTRAHL", "Weg vom grünen Leuchten!");
            }
            herunterbeamen(pos);
            todesstrahl(pos);
        }
        if (alter == RUECKZUG) {
            for (UfoEntity u : ufos) u.abziehen();
            for (AlienEntity a : aliens) a.abziehen();
            if (schiff != null) schiff.strahlAus();
            Fx.ton(world, pos.x, pos.y, pos.z, ModSounds.MUTTERSCHIFF, 30f, 0.5f);
        }
        if (alter >= ENDE) stoppen();
    }

    private Vec3d schiffPosition() {
        if (alter < ANKUNFT) {
            double t = alter / (double) ANKUNFT;
            t = t * t * (3 - 2 * t);
            return start.lerp(schwebePunkt, t);
        }
        if (alter > RUECKZUG) {
            double t = (alter - RUECKZUG) / (double) (ENDE - RUECKZUG);
            return schwebePunkt.add(0, t * t * 160, t * 40);
        }
        // langsames Kreisen ueber dem Gebiet
        double w = (alter - ANKUNFT) * 0.0015;
        return schwebePunkt.add(Math.cos(w) * 12 - 12, Math.sin(alter * 0.01) * 1.5, Math.sin(w) * 12);
    }

    /** Eine Stelle am Boden nahe einem Spieler. */
    @Nullable
    private Vec3d landePunkt(double min, double max) {
        List<ServerPlayerEntity> spieler = world.getPlayers(p -> !p.isSpectator() && p.squaredDistanceTo(basis) < 200 * 200);
        Vec3d um = spieler.isEmpty() ? basis : spieler.get(random.nextInt(spieler.size())).getPos();
        for (int i = 0; i < 20; i++) {
            double a = random.nextDouble() * Math.PI * 2, d = min + random.nextDouble() * (max - min);
            int x = MathHelper.floor(um.x + Math.cos(a) * d), z = MathHelper.floor(um.z + Math.sin(a) * d);
            if (!Fx.geladen(world, x, z)) continue;
            return new Vec3d(x + 0.5, Fx.bodenY(world, x, z), z + 0.5);
        }
        return null;
    }

    private void ufoStarten(Vec3d pos) {
        UfoEntity u = ModEntities.UFO.create(world);
        if (u == null) return;
        u.refreshPositionAndAngles(pos.x + random.nextGaussian() * 6, pos.y - 6, pos.z + random.nextGaussian() * 6, 0, 0);
        u.setVelocity(random.nextGaussian() * 0.4, -0.3, random.nextGaussian() * 0.4);
        world.spawnEntity(u);
        ufos.add(u);
        Fx.partikel(world, ModPartikel.STRAHL, pos.x, pos.y - 5, pos.z, 40, 3, 1, 3, 0.2);
    }

    /** Eine gruene Lichtsaeule setzt 3 bis 5 Aliens ab. */
    private void herunterbeamen(Vec3d pos) {
        if (beamen < 0 || beamZiel == null) {
            beamen = -1;
            return;
        }
        beamen++;
        if (schiff != null) schiff.strahl(1, beamZiel);
        for (int i = 0; i < 6; i++) {
            double h = random.nextDouble() * (pos.y - beamZiel.y);
            Fx.partikelGenau(world, ModPartikel.STRAHL, beamZiel.x + random.nextGaussian() * 1.2, beamZiel.y + h,
                    beamZiel.z + random.nextGaussian() * 1.2, 0, -0.3, 0);
        }
        if (beamen == 1) Fx.ton(world, beamZiel.x, beamZiel.y, beamZiel.z, ModSounds.UFO, 6f, 0.6f);
        if (beamen == 30) {
            int n = 3 + random.nextInt(3);
            for (int i = 0; i < n; i++) {
                AlienEntity a = ModEntities.ALIEN.create(world);
                if (a == null) continue;
                a.refreshPositionAndAngles(beamZiel.x + random.nextGaussian() * 1.5, beamZiel.y, beamZiel.z + random.nextGaussian() * 1.5,
                        random.nextFloat() * 360, 0);
                a.initialize(world, world.getLocalDifficulty(a.getBlockPos()), SpawnReason.EVENT, null, null);
                world.spawnEntity(a);
                aliens.add(a);
            }
            Fx.partikel(world, ModPartikel.STRAHL, beamZiel.x, beamZiel.y + 1, beamZiel.z, 60, 1.5, 1.5, 1.5, 0.2);
        }
        if (beamen > 50) {
            beamen = -1;
            if (schiff != null && todesstrahl < 0) schiff.strahlAus();
        }
    }

    /** Der Todesstrahl: eine gleissende Saeule, die sich in den Boden brennt und am Ende explodiert. */
    private void todesstrahl(Vec3d pos) {
        if (todesstrahl < 0 || strahlZiel == null) return;
        todesstrahl++;
        if (todesstrahl < 40) {
            // Zielmarkierung am Boden
            Fx.partikel(world, ModPartikel.STRAHL, strahlZiel.x, strahlZiel.y + 0.5, strahlZiel.z, 10, 3, 0.1, 3, 0.02);
            return;
        }
        if (schiff != null) schiff.strahl(2, strahlZiel);
        if (todesstrahl == 40) Fx.ton(world, strahlZiel.x, strahlZiel.y, strahlZiel.z, ModSounds.LASER, 20f, 0.4f);
        if (todesstrahl % 4 == 0) Fx.wackeln(world, strahlZiel, 60, 0.6f, ModNetz.ART_SONSTIGES);
        Fx.partikel(world, ModPartikel.FUNKE, strahlZiel.x, strahlZiel.y + 1, strahlZiel.z, 20, 2, 1, 2, 0.4);
        Fx.partikel(world, ModPartikel.RAUCHSAEULE, strahlZiel.x, strahlZiel.y + 2, strahlZiel.z, 2, 2, 1, 2, 0.05);
        // Loch brennen
        if (zerstoerungAn() && todesstrahl % 3 == 0) {
            int tiefe = (todesstrahl - 40) / 3;
            int r = 3;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (dx * dx + dz * dz > r * r + 1) continue;
                    BlockPos p = BlockPos.ofFloored(strahlZiel.x + dx, strahlZiel.y - tiefe, strahlZiel.z + dz);
                    for (int k = 0; k < 6; k++) {
                        BlockPos q = p.up(k);
                        BlockState s = world.getBlockState(q);
                        if (!s.isAir() && Fx.zerstoerbar(world, q, s, 50f)) {
                            world.setBlockState(q, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                        }
                    }
                }
            }
        }
        Box box = new Box(strahlZiel.x - 5, strahlZiel.y - 20, strahlZiel.z - 5, strahlZiel.x + 5, pos.y, strahlZiel.z + 5);
        for (Entity e : world.getOtherEntities(schiff, box, e -> e instanceof LivingEntity && !(e instanceof AlienEntity) && !(e instanceof UfoEntity))) {
            e.damage(world.getDamageSources().inFire(), 6f);
            e.setOnFireFor(6);
        }
        if (todesstrahl > 130) {
            boolean z = zerstoerungAn();
            world.createExplosion(null, strahlZiel.x, strahlZiel.y - 3, strahlZiel.z, 5f, z, z ? World.ExplosionSourceType.TNT : World.ExplosionSourceType.NONE);
            Fx.blendung(world, strahlZiel, 120, 0.5f, 0x9CFFB4);
            todesstrahl = -1;
            strahlZiel = null;
            if (schiff != null) schiff.strahlAus();
        }
    }

    @Override
    public void stoppen() {
        if (schiff != null) schiff.discard();
        for (UfoEntity u : ufos) u.discard();
        for (AlienEntity a : aliens) {
            if (a.isAlive()) a.discard();
        }
        super.stoppen();
    }

    @Override
    public Typ getTyp() {
        return Typ.ALIENS;
    }

    @Override
    public Vec3d getPosition() {
        return schiffPosition();
    }
}
