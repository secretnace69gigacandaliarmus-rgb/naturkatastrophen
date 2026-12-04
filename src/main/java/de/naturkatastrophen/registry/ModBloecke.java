package de.naturkatastrophen.registry;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.block.AscheSchichtBlock;
import de.naturkatastrophen.block.GluehendesLavagesteinBlock;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.SnowBlock;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

/** Eigene Bloecke mit eigenen Texturen. */
public final class ModBloecke {
    public static final Block VULKANGESTEIN = registrieren("vulkangestein", new Block(
            AbstractBlock.Settings.create().mapColor(MapColor.BLACK).requiresTool()
                    .strength(1.5f, 6f).sounds(BlockSoundGroup.BASALT)));

    public static final Block LAVAGESTEIN = registrieren("lavagestein", new Block(
            AbstractBlock.Settings.create().mapColor(MapColor.DEEPSLATE_GRAY).requiresTool()
                    .strength(1.5f, 6f).sounds(BlockSoundGroup.BASALT)));

    public static final Block GLUEHENDES_LAVAGESTEIN = registrieren("gluehendes_lavagestein",
            new GluehendesLavagesteinBlock(AbstractBlock.Settings.create().mapColor(MapColor.ORANGE)
                    .requiresTool().strength(1.5f, 6f).sounds(BlockSoundGroup.BASALT)
                    .luminance(state -> 10).ticksRandomly()
                    .allowsSpawning((state, world, pos, type) -> false)));

    public static final Block BIMSSTEIN = registrieren("bimsstein", new Block(
            AbstractBlock.Settings.create().mapColor(MapColor.PALE_YELLOW).requiresTool()
                    .strength(0.8f, 2f).sounds(BlockSoundGroup.TUFF)));

    public static final Block VULKANASCHE_BLOCK = registrieren("vulkanasche_block", new Block(
            AbstractBlock.Settings.create().mapColor(MapColor.GRAY).strength(0.5f).sounds(BlockSoundGroup.SAND)));

    public static final Block VULKANASCHE = registrieren("vulkanasche", new AscheSchichtBlock(
            AbstractBlock.Settings.create().mapColor(MapColor.GRAY).replaceable().notSolid().strength(0.1f)
                    .sounds(BlockSoundGroup.SAND)
                    .blockVision((state, world, pos) -> state.get(SnowBlock.LAYERS) >= 8)
                    .pistonBehavior(PistonBehavior.DESTROY)));

    private ModBloecke() {}

    private static Block registrieren(String name, Block block) {
        Identifier id = new Identifier(Naturkatastrophen.MOD_ID, name);
        Registry.register(Registries.BLOCK, id, block);
        Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
        return block;
    }

    public static void init() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(eintraege -> {
            eintraege.add(VULKANGESTEIN);
            eintraege.add(LAVAGESTEIN);
            eintraege.add(GLUEHENDES_LAVAGESTEIN);
            eintraege.add(BIMSSTEIN);
            eintraege.add(VULKANASCHE);
            eintraege.add(VULKANASCHE_BLOCK);
        });
    }
}
