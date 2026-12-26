package com.example.rpitems;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class MetroTicketItem extends Item {
    public MetroTicketItem(Item.Properties properties) {
        super(properties);
    }

    /** Per-stack "used" flag (data component {@code rp_items:used}). */
    public static boolean isUsed(ItemStack stack) {
        return stack.getOrDefault(RpItemsMod.USED.get(), false);
    }

    /** True for a "Билет Метро" that has not been used yet. */
    public static boolean isValid(ItemStack stack) {
        return stack.is(RpItemsMod.METRO_TICKET.get()) && !isUsed(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        if (isUsed(stack)) {
            tooltip.add(Component.translatable("tooltip.rp_items.used").withStyle(ChatFormatting.RED));
        }
    }
}
