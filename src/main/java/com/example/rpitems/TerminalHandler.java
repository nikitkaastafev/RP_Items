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
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** All server-side logic of the terminal. Money is handled by RP Tools. */
public final class TerminalHandler {
    /** A held right-click repeats every few ticks; this stops it from paying again and again. */
    private static final int PAY_COOLDOWN_TICKS = 20;
    private static final double MAX_DISTANCE_SQR = 64.0;
    private static final Map<UUID, Integer> LAST_PAYMENT = new HashMap<>();

    private TerminalHandler() {
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND
                || event.getEntity().isSpectator()
                || !event.getLevel().getBlockState(event.getPos()).is(RpItemsMod.TERMINAL.get())) {
            return;
        }
        // Every click on a terminal is ours: no block placing or item use.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));

        if (!(event.getEntity() instanceof ServerPlayer player)
                || !(event.getLevel().getBlockEntity(event.getPos()) instanceof TerminalBlockEntity terminal)) {
            return;
        }
        boolean isOwner = player.getUUID().equals(terminal.owner());

        if (player.isShiftKeyDown()) {
            if (!player.getUUID().equals(terminal.placer())) {
                error(player, "Продавцом может стать только тот, кто поставил терминал");
                return;
            }
            terminal.setOwner(player.getUUID(), player.getGameProfile().getName());
            SellerPrefix.add(player);
            info(player, "Вы продавец этого терминала");
        } else if (isOwner) {
            open(player, terminal);
        } else {
            pay(player, terminal);
        }
    }

    private static void pay(ServerPlayer buyer, TerminalBlockEntity terminal) {
        int now = buyer.server.getTickCount();
        Integer last = LAST_PAYMENT.get(buyer.getUUID());
        // "now >= last": the tick counter restarts from 0 with the server.
        if (last != null && now >= last && now - last < PAY_COOLDOWN_TICKS) {
            return;
        }
        LAST_PAYMENT.put(buyer.getUUID(), now);

        int price = terminal.price();
        if (terminal.owner() == null) {
            error(buyer, "У терминала нет продавца");
        } else if (price <= 0) {
            error(buyer, "Продавец ещё не установил цену");
        } else if (terminal.sum() > Integer.MAX_VALUE - price) {
            error(buyer, "Терминал переполнен");
        } else if (!CurrencyAPI.removeBalance(buyer, price)) {
            error(buyer, "Недостаточно денег");
            buyer.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else {
            terminal.setSum(terminal.sum() + price);
            buyer.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            info(buyer, "Вы заплатили " + price + "₽ продавцу " + terminal.ownerName());
            ServerPlayer seller = buyer.server.getPlayerList().getPlayer(terminal.owner());
            if (seller != null) {
                info(seller, buyer.getGameProfile().getName() + " заплатил вам " + price + "₽ (в терминале "
                        + terminal.sum() + "₽)");
            }
        }
    }

    private static void open(ServerPlayer player, TerminalBlockEntity terminal) {
        PacketDistributor.sendToPlayer(player,
                new OpenTerminalPayload(terminal.getBlockPos(), terminal.price(), terminal.sum()));
    }

    /** A button of the seller's screen. The client is not trusted: owner and distance are checked again. */
    public static void onAction(ServerPlayer player, TerminalActionPayload action) {
        if (player.isSpectator()
                || player.distanceToSqr(action.pos().getCenter()) > MAX_DISTANCE_SQR
                || !player.level().isLoaded(action.pos())
                || !(player.level().getBlockEntity(action.pos()) instanceof TerminalBlockEntity terminal)
                || !player.getUUID().equals(terminal.owner())) {
            return;
        }
        if (action.withdraw()) {
            withdraw(player, terminal);
        } else {
            terminal.setPrice(action.price());
            info(player, "Цена: " + terminal.price() + "₽");
        }
        open(player, terminal); // refresh the numbers on the screen
    }

    private static void withdraw(ServerPlayer player, TerminalBlockEntity terminal) {
        // Never more than the balance can hold; the rest stays in the terminal.
        int amount = Math.min(terminal.sum(), Integer.MAX_VALUE - CurrencyAPI.getBalance(player));
        if (amount <= 0) {
            error(player, "Нечего снимать");
            return;
        }
        terminal.setSum(terminal.sum() - amount);
        CurrencyAPI.addBalance(player, amount);
        info(player, "Снято из терминала: " + amount + "₽");
    }

    /** Only the seller (or a creative player) may break an owned terminal; its money goes to the seller. */
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)
                || !(event.getLevel().getBlockEntity(event.getPos()) instanceof TerminalBlockEntity terminal)
                || terminal.owner() == null) {
            return;
        }
        if (!player.getUUID().equals(terminal.owner()) && !player.isCreative()) {
            event.setCanceled(true);
            error(player, "Это чужой терминал");
            return;
        }
        ServerPlayer seller = player.server.getPlayerList().getPlayer(terminal.owner());
        if (seller != null) {
            if (terminal.sum() > 0) {
                withdraw(seller, terminal);
            }
            SellerPrefix.remove(seller);
        }
    }

    private static void info(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.GRAY));
    }

    private static void error(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.RED));
    }
}
