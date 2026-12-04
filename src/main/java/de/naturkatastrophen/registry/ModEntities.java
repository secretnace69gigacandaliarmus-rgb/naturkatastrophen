package de.naturkatastrophen.registry;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.entity.HagelkornEntity;
import de.naturkatastrophen.entity.LavabombeEntity;
import de.naturkatastrophen.entity.MeteorEntity;
import de.naturkatastrophen.entity.TornadoEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModEntities {
    public static final EntityType<TornadoEntity> TORNADO = Registry.register(Registries.ENTITY_TYPE,
            new Identifier(Naturkatastrophen.MOD_ID, "tornado"),
            FabricEntityTypeBuilder.<TornadoEntity>create(SpawnGroup.MISC, TornadoEntity::new)
                    .dimensions(EntityDimensions.fixed(6f, 50f))
                    .trackRangeBlocks(256).trackedUpdateRate(1)
                    .disableSummon().fireImmune().build());

    public static final EntityType<LavabombeEntity> LAVABOMBE = Registry.register(Registries.ENTITY_TYPE,
            new Identifier(Naturkatastrophen.MOD_ID, "lavabombe"),
            FabricEntityTypeBuilder.<LavabombeEntity>create(SpawnGroup.MISC, LavabombeEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6f, 0.6f))
                    .trackRangeBlocks(160).trackedUpdateRate(2).forceTrackedVelocityUpdates(true)
                    .disableSummon().fireImmune().build());

    public static final EntityType<MeteorEntity> METEOR = Registry.register(Registries.ENTITY_TYPE,
            new Identifier(Naturkatastrophen.MOD_ID, "meteor"),
            FabricEntityTypeBuilder.<MeteorEntity>create(SpawnGroup.MISC, MeteorEntity::new)
                    .dimensions(EntityDimensions.fixed(2f, 2f))
                    .trackRangeBlocks(512).trackedUpdateRate(1).forceTrackedVelocityUpdates(true)
                    .disableSummon().fireImmune().build());

    public static final EntityType<HagelkornEntity> HAGELKORN = Registry.register(Registries.ENTITY_TYPE,
            new Identifier(Naturkatastrophen.MOD_ID, "hagelkorn"),
            FabricEntityTypeBuilder.<HagelkornEntity>create(SpawnGroup.MISC, HagelkornEntity::new)
                    .dimensions(EntityDimensions.fixed(0.4f, 0.4f))
                    .trackRangeBlocks(96).trackedUpdateRate(2).forceTrackedVelocityUpdates(true)
                    .disableSummon().build());

    private ModEntities() {}

    public static void init() {}
}
