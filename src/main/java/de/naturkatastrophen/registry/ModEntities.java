package de.naturkatastrophen.registry;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.entity.AlienEntity;
import de.naturkatastrophen.entity.HagelkornEntity;
import de.naturkatastrophen.entity.HubschrauberEntity;
import de.naturkatastrophen.entity.InvasionsZombieEntity;
import de.naturkatastrophen.entity.KugelblitzEntity;
import de.naturkatastrophen.entity.LaserEntity;
import de.naturkatastrophen.entity.LavabombeEntity;
import de.naturkatastrophen.entity.MeteorEntity;
import de.naturkatastrophen.entity.MutterschiffEntity;
import de.naturkatastrophen.entity.SchwarzesLochEntity;
import de.naturkatastrophen.entity.TornadoEntity;
import de.naturkatastrophen.entity.TruemmerEntity;
import de.naturkatastrophen.entity.TsunamiEntity;
import de.naturkatastrophen.entity.UfoEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModEntities {
    public static final EntityType<TornadoEntity> TORNADO = registrieren("tornado",
            FabricEntityTypeBuilder.<TornadoEntity>create(SpawnGroup.MISC, TornadoEntity::new)
                    .dimensions(EntityDimensions.fixed(6f, 50f))
                    .trackRangeBlocks(320).trackedUpdateRate(1)
                    .disableSummon().fireImmune().build());

    public static final EntityType<LavabombeEntity> LAVABOMBE = registrieren("lavabombe",
            FabricEntityTypeBuilder.<LavabombeEntity>create(SpawnGroup.MISC, LavabombeEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6f, 0.6f))
                    .trackRangeBlocks(160).trackedUpdateRate(2).forceTrackedVelocityUpdates(true)
                    .disableSummon().fireImmune().build());

    public static final EntityType<MeteorEntity> METEOR = registrieren("meteor",
            FabricEntityTypeBuilder.<MeteorEntity>create(SpawnGroup.MISC, MeteorEntity::new)
                    .dimensions(EntityDimensions.fixed(2f, 2f))
                    .trackRangeBlocks(800).trackedUpdateRate(1).forceTrackedVelocityUpdates(true)
                    .disableSummon().fireImmune().build());

    public static final EntityType<HagelkornEntity> HAGELKORN = registrieren("hagelkorn",
            FabricEntityTypeBuilder.<HagelkornEntity>create(SpawnGroup.MISC, HagelkornEntity::new)
                    .dimensions(EntityDimensions.fixed(0.4f, 0.4f))
                    .trackRangeBlocks(96).trackedUpdateRate(2).forceTrackedVelocityUpdates(true)
                    .disableSummon().build());

    public static final EntityType<TruemmerEntity> TRUEMMER = registrieren("truemmer",
            FabricEntityTypeBuilder.<TruemmerEntity>create(SpawnGroup.MISC, TruemmerEntity::new)
                    .dimensions(EntityDimensions.fixed(0.9f, 0.9f))
                    .trackRangeBlocks(192).trackedUpdateRate(1).forceTrackedVelocityUpdates(true)
                    .disableSummon().build());

    public static final EntityType<TsunamiEntity> TSUNAMI = registrieren("tsunami",
            FabricEntityTypeBuilder.<TsunamiEntity>create(SpawnGroup.MISC, TsunamiEntity::new)
                    .dimensions(EntityDimensions.fixed(1f, 1f))
                    .trackRangeBlocks(400).trackedUpdateRate(1)
                    .disableSummon().fireImmune().build());

    public static final EntityType<SchwarzesLochEntity> SCHWARZES_LOCH = registrieren("schwarzes_loch",
            FabricEntityTypeBuilder.<SchwarzesLochEntity>create(SpawnGroup.MISC, SchwarzesLochEntity::new)
                    .dimensions(EntityDimensions.fixed(2f, 2f))
                    .trackRangeBlocks(320).trackedUpdateRate(2)
                    .disableSummon().fireImmune().build());

    public static final EntityType<KugelblitzEntity> KUGELBLITZ = registrieren("kugelblitz",
            FabricEntityTypeBuilder.<KugelblitzEntity>create(SpawnGroup.MISC, KugelblitzEntity::new)
                    .dimensions(EntityDimensions.fixed(0.8f, 0.8f))
                    .trackRangeBlocks(160).trackedUpdateRate(1).forceTrackedVelocityUpdates(true)
                    .disableSummon().fireImmune().build());

    public static final EntityType<MutterschiffEntity> MUTTERSCHIFF = registrieren("mutterschiff",
            FabricEntityTypeBuilder.<MutterschiffEntity>create(SpawnGroup.MISC, MutterschiffEntity::new)
                    .dimensions(EntityDimensions.fixed(8f, 4f))
                    .trackRangeBlocks(640).trackedUpdateRate(1)
                    .disableSummon().fireImmune().build());

    public static final EntityType<UfoEntity> UFO = registrieren("ufo",
            FabricEntityTypeBuilder.<UfoEntity>create(SpawnGroup.MONSTER, UfoEntity::new)
                    .dimensions(EntityDimensions.fixed(4.5f, 1.6f))
                    .trackRangeBlocks(320).trackedUpdateRate(1).forceTrackedVelocityUpdates(true)
                    .fireImmune().build());

    public static final EntityType<AlienEntity> ALIEN = registrieren("alien",
            FabricEntityTypeBuilder.<AlienEntity>create(SpawnGroup.MONSTER, AlienEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6f, 2.2f))
                    .trackRangeBlocks(128).build());

    public static final EntityType<LaserEntity> LASER = registrieren("laser",
            FabricEntityTypeBuilder.<LaserEntity>create(SpawnGroup.MISC, LaserEntity::new)
                    .dimensions(EntityDimensions.fixed(0.3f, 0.3f))
                    .trackRangeBlocks(160).trackedUpdateRate(1).forceTrackedVelocityUpdates(true)
                    .disableSummon().fireImmune().build());

    public static final EntityType<InvasionsZombieEntity> INVASIONS_ZOMBIE = registrieren("invasions_zombie",
            FabricEntityTypeBuilder.<InvasionsZombieEntity>create(SpawnGroup.MONSTER, InvasionsZombieEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6f, 1.95f))
                    .trackRangeBlocks(128).build());

    public static final EntityType<HubschrauberEntity> HUBSCHRAUBER = registrieren("zombie_hubschrauber",
            FabricEntityTypeBuilder.<HubschrauberEntity>create(SpawnGroup.MONSTER, HubschrauberEntity::new)
                    .dimensions(EntityDimensions.fixed(4f, 3f))
                    .trackRangeBlocks(320).trackedUpdateRate(1).forceTrackedVelocityUpdates(true)
                    .build());

    private ModEntities() {}

    private static <T extends Entity> EntityType<T> registrieren(String name, EntityType<T> typ) {
        return Registry.register(Registries.ENTITY_TYPE, new Identifier(Naturkatastrophen.MOD_ID, name), typ);
    }

    public static void init() {
        FabricDefaultAttributeRegistry.register(UFO, UfoEntity.erstelleAttribute());
        FabricDefaultAttributeRegistry.register(ALIEN, AlienEntity.erstelleAttribute());
        FabricDefaultAttributeRegistry.register(INVASIONS_ZOMBIE, InvasionsZombieEntity.erstelleAttribute());
        FabricDefaultAttributeRegistry.register(HUBSCHRAUBER, HubschrauberEntity.erstelleAttribute());
    }
}
