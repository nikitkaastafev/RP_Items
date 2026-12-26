package com.example.rpitems;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.rptools.api.CurrencyAPI;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Sells a ticket on an empty-hand right-click on the cash register. Money is handled by RP Tools. */
public final class CashRegisterHandler {
    /** Price of one "Билет Метро" in ₽. */
    public static final int TICKET_PRICE = 100;
    public static final String NOT_ENOUGH_MONEY_MESSAGE = "Not enough money";
    /** A held right-click repeats every few ticks; this stops it from buying again and again. */
    private static final int COOLDOWN_TICKS = 20;
    private static final Map<UUID, Integer> LAST_CLICK = new HashMap<>();

    private CashRegisterHandler() {
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND
                || !event.getItemStack().isEmpty()
                || event.getEntity().isSpectator()
                || !event.getLevel().getBlockState(event.getPos()).is(RpItemsMod.CASH_REGISTER.get())) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));

        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        int now = player.server.getTickCount();
        Integer last = LAST_CLICK.get(player.getUUID());
        if (last != null && now >= last && now - last < COOLDOWN_TICKS) {
            return;
        }
        LAST_CLICK.put(player.getUUID(), now);

        if (!CurrencyAPI.removeBalance(player, TICKET_PRICE)) {
            player.sendSystemMessage(Component.literal(NOT_ENOUGH_MONEY_MESSAGE).withStyle(ChatFormatting.RED));
            player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 1.0F);
            return;
        }
        player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
        // Into the inventory, dropped if there is no room.
        ItemHandlerHelper.giveItemToPlayer(player, new ItemStack(RpItemsMod.METRO_TICKET.get()));
    }
}
