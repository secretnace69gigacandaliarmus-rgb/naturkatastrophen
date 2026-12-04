package de.naturkatastrophen.item;

import de.naturkatastrophen.KatastrophenManager;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.World;

/** Nutellabrot: macht satt und schenkt eine Vorahnung der naechsten Katastrophe. */
public class NutellabrotItem extends Item {
    public NutellabrotItem(Settings settings) {
        super(settings);
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        ItemStack rest = super.finishUsing(stack, world, user);
        if (user instanceof ServerPlayerEntity sp) KatastrophenManager.visionZeigen(sp);
        return rest;
    }
}
