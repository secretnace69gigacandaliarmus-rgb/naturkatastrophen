package de.naturkatastrophen.item;

import net.minecraft.advancement.criterion.Criteria;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;

/** Ein Glas Nuss-Nougat-Creme: kann direkt geloeffelt werden, das leere Glas bleibt uebrig. */
public class NutellaItem extends Item {
    public NutellaItem(Settings settings) {
        super(settings);
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        super.finishUsing(stack, world, user);
        if (user instanceof ServerPlayerEntity sp) {
            Criteria.CONSUME_ITEM.trigger(sp, stack);
            sp.incrementStat(Stats.USED.getOrCreateStat(this));
        }
        if (stack.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
        if (user instanceof PlayerEntity p && !p.getAbilities().creativeMode) {
            ItemStack glas = new ItemStack(Items.GLASS_BOTTLE);
            if (!p.getInventory().insertStack(glas)) p.dropItem(glas, false);
        }
        return stack;
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.EAT;
    }

    @Override
    public SoundEvent getEatSound() {
        return SoundEvents.ENTITY_GENERIC_EAT;
    }
}
