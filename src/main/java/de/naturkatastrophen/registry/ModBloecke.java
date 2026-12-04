package de.naturkatastrophen.registry;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.block.AscheSchichtBlock;
import de.naturkatastrophen.block.GluehendesLavagesteinBlock;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.CarpetBlock;
import net.minecraft.block.LeavesBlock;
import de.naturkatastrophen.block.EiszapfenBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.PillarBlock;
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

    public static final Block METEORITENGESTEIN = registrieren("meteoritengestein", new Block(
            AbstractBlock.Settings.create().mapColor(MapColor.BLACK).requiresTool()
                    .strength(2.5f, 9f).sounds(BlockSoundGroup.ANCIENT_DEBRIS)));

    public static final Block METEOREISEN = registrieren("meteoreisen", new Block(
            AbstractBlock.Settings.create().mapColor(MapColor.IRON_GRAY).requiresTool()
                    .strength(5f, 12f).sounds(BlockSoundGroup.METAL)));

    public static final Block VERKOHLTER_STAMM = registrieren("verkohlter_stamm", new PillarBlock(
            AbstractBlock.Settings.create().mapColor(MapColor.BLACK).strength(1.0f).sounds(BlockSoundGroup.WOOD)));

    public static final Block VERBRANNTE_ERDE = registrieren("verbrannte_erde", new Block(
            AbstractBlock.Settings.create().mapColor(MapColor.BROWN).strength(0.5f).sounds(BlockSoundGroup.ROOTED_DIRT)));

    public static final Block FLUGSAND = registrieren("flugsand", new AscheSchichtBlock(
            AbstractBlock.Settings.create().mapColor(MapColor.PALE_YELLOW).replaceable().notSolid().strength(0.1f)
                    .sounds(BlockSoundGroup.SAND)
                    .blockVision((state, world, pos) -> state.get(SnowBlock.LAYERS) >= 8)
                    .pistonBehavior(PistonBehavior.DESTROY)));

    public static final Block HAGELEIS = registrieren("hageleis", new Block(
            AbstractBlock.Settings.create().mapColor(MapColor.PALE_PURPLE).strength(0.5f).slipperiness(0.98f)
                    .sounds(BlockSoundGroup.GLASS)));

    public static final Block ALIENLEGIERUNG = registrieren("alienlegierung", new Block(
            AbstractBlock.Settings.create().mapColor(MapColor.EMERALD_GREEN).requiresTool()
                    .strength(6f, 20f).sounds(BlockSoundGroup.NETHERITE).luminance(state -> 6)));

    public static final Block FAULGEROELL = registrieren("faulgeroell", new Block(
            AbstractBlock.Settings.create().mapColor(MapColor.DARK_GREEN).strength(1.1f, 3f)
                    .sounds(BlockSoundGroup.NETHERRACK)));

    public static final Block GLATTEIS = registrieren("glatteis", new CarpetBlock(
            AbstractBlock.Settings.create().mapColor(MapColor.PALE_PURPLE).strength(0.2f).slipperiness(0.989f)
                    .nonOpaque().sounds(BlockSoundGroup.GLASS).pistonBehavior(PistonBehavior.DESTROY)));

    public static final Block EISZAPFEN = registrieren("eiszapfen", new EiszapfenBlock(
            AbstractBlock.Settings.create().mapColor(MapColor.PALE_PURPLE).strength(0.3f).nonOpaque().noCollision()
                    .sounds(BlockSoundGroup.GLASS).pistonBehavior(PistonBehavior.DESTROY)));

    public static final Block VERDORRTES_GRAS = registrieren("verdorrtes_gras", new Block(
            AbstractBlock.Settings.create().mapColor(MapColor.TERRACOTTA_YELLOW).strength(0.6f)
                    .sounds(BlockSoundGroup.GRASS)));

    public static final Block VERDORRTES_LAUB = registrieren("verdorrtes_laub", new LeavesBlock(
            AbstractBlock.Settings.create().mapColor(MapColor.TERRACOTTA_BROWN).strength(0.2f).ticksRandomly()
                    .sounds(BlockSoundGroup.GRASS).nonOpaque().burnable()
                    .allowsSpawning((state, world, pos, type) -> false)
                    .suffocates((state, world, pos) -> false).blockVision((state, world, pos) -> false)
                    .pistonBehavior(PistonBehavior.DESTROY).solidBlock((state, world, pos) -> false)));

    private ModBloecke() {}

    private static Block registrieren(String name, Block block) {
        Identifier id = new Identifier(Naturkatastrophen.MOD_ID, name);
        Registry.register(Registries.BLOCK, id, block);
        Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
        return block;
    }

    public static void init() {
        net.fabricmc.fabric.api.registry.FlammableBlockRegistry.getDefaultInstance().add(VERDORRTES_LAUB, 60, 100);
        net.fabricmc.fabric.api.registry.FlammableBlockRegistry.getDefaultInstance().add(VERKOHLTER_STAMM, 5, 5);
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(eintraege -> {
            eintraege.add(VULKANGESTEIN);
            eintraege.add(LAVAGESTEIN);
            eintraege.add(GLUEHENDES_LAVAGESTEIN);
            eintraege.add(BIMSSTEIN);
            eintraege.add(VULKANASCHE);
            eintraege.add(VULKANASCHE_BLOCK);
            eintraege.add(METEORITENGESTEIN);
            eintraege.add(METEOREISEN);
            eintraege.add(VERKOHLTER_STAMM);
            eintraege.add(VERBRANNTE_ERDE);
            eintraege.add(FLUGSAND);
            eintraege.add(HAGELEIS);
            eintraege.add(ALIENLEGIERUNG);
            eintraege.add(FAULGEROELL);
            eintraege.add(GLATTEIS);
            eintraege.add(EISZAPFEN);
            eintraege.add(VERDORRTES_GRAS);
            eintraege.add(VERDORRTES_LAUB);
        });
    }
}
