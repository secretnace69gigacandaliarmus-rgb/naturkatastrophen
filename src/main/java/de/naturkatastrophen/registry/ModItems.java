package de.naturkatastrophen.registry;

import de.naturkatastrophen.Naturkatastrophen;
import de.naturkatastrophen.item.NutellaItem;
import de.naturkatastrophen.item.NutellabrotItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.FoodComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

/** Eigene Gegenstaende. */
public final class ModItems {
    public static final Item NUTELLA = registrieren("nutella", new NutellaItem(new Item.Settings()
            .maxCount(16).recipeRemainder(Items.GLASS_BOTTLE)
            .food(new FoodComponent.Builder().hunger(3).saturationModifier(0.4f).alwaysEdible().build())));

    public static final Item NUTELLABROT = registrieren("nutellabrot", new NutellabrotItem(new Item.Settings()
            .food(new FoodComponent.Builder().hunger(8).saturationModifier(0.9f).alwaysEdible()
                    .statusEffect(new StatusEffectInstance(ModEffekte.VORAHNUNG, 20 * 60 * 6, 0), 1f).build())));

    private ModItems() {}

    private static Item registrieren(String name, Item item) {
        return Registry.register(Registries.ITEM, new Identifier(Naturkatastrophen.MOD_ID, name), item);
    }

    public static void init() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(e -> {
            e.add(NUTELLA);
            e.add(NUTELLABROT);
        });
    }
}
