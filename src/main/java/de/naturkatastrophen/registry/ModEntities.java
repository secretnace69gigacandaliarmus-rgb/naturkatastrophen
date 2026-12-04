package de.naturkatastrophen.registry;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.entity.LavabombeEntity;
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
                    .dimensions(EntityDimensions.fixed(4f, 40f))
                    .trackRangeBlocks(256).trackedUpdateRate(1)
                    .disableSummon().fireImmune().build());

    public static final EntityType<LavabombeEntity> LAVABOMBE = Registry.register(Registries.ENTITY_TYPE,
            new Identifier(Naturkatastrophen.MOD_ID, "lavabombe"),
            FabricEntityTypeBuilder.<LavabombeEntity>create(SpawnGroup.MISC, LavabombeEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6f, 0.6f))
                    .trackRangeBlocks(160).trackedUpdateRate(2).forceTrackedVelocityUpdates(true)
                    .disableSummon().fireImmune().build());

    private ModEntities() {}

    public static void init() {}
}
