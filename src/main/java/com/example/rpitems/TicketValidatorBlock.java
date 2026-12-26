package com.example.rpitems;

import java.util.Locale;

import com.mojang.serialization.MapCodec;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.Team;

/**
 * Right-click with a valid "Билет Метро": ticket becomes used, player gets the gray
 * "Пассажир" prefix, "-1 поездка" (green) + XP-pickup sound are sent to that player only.
 * Right-click again with any item / empty hand (even an already-used ticket): the prefix is removed.
 * Right-click with an already-used ticket while having no prefix: red "already used" message only.
 * A ticket is single-use; "used" is a data component on that ItemStack (saved, synced, survives relog).
 *
 * First successful use also grants the advancement "Приятной поездки! <3".
 * Removing the prefix sends the gray message "Роль снята, хорошего дня!".
 *
 * Lamp (block state "lamp"): gray by default; green for 2.5 s after a successful use; red for 2.5 s
 * (plus an error sound for that player) after trying an already-used ticket.
 *
 * The prefix is implemented as a scoreboard team prefix, so it shows in chat, above the head
 * and in the tab list, and is synced to all clients by vanilla.
 */
public class TicketValidatorBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<TicketValidatorBlock> CODEC = simpleCodec(TicketValidatorBlock::new);

    /** The lamp: one pixel on the front face. Server-controlled block state, synced to clients by vanilla. */
    public static final EnumProperty<LampState> LAMP = EnumProperty.create("lamp", LampState.class);
    /** How long the lamp stays green / red before returning to gray (50 ticks = 2.5 s). */
    private static final int LAMP_RESET_TICKS = 50;

    public enum LampState implements StringRepresentable {
        GRAY, GREEN, RED;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** Internal team name used for the prefix. */
    public static final String TEAM_NAME = "tt_passenger";
    /** The prefix text (note the trailing space before the player's name). */
    public static final String PREFIX = "Пассажир ";
    /** Shown (red) when right-clicking with a ticket that was already used. */
    public static final String ALREADY_USED_MESSAGE = "Этим билетом уже кто-то воспользовался";
    /** Gray chat message sent when the player right-clicks again and the prefix is removed. */
    public static final String ROLE_REMOVED_MESSAGE = "Роль снята, хорошего дня!";
    /** Advancement granted on the first successful ticket use (data/rp_items/advancement/first_ride.json). */
    private static final String FIRST_RIDE_ADVANCEMENT = "first_ride";
    private static final String FIRST_RIDE_CRITERION = "used_ticket";
    /** Persistent-data key: the team the player was in before becoming a passenger. */
    private static final String PREV_TEAM_KEY = "transporttools_prev_team";
    /** Ticket cooldown (ticks) so that a held right-click can't burn through a whole stack. */
    private static final int TICKET_COOLDOWN = 20;

    public TicketValidatorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LAMP, LampState.GRAY));
    }

    @Override
    protected MapCodec<TicketValidatorBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LAMP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        boolean isTicket = stack.is(RpItemsMod.METRO_TICKET.get());
        boolean usedTicket = isTicket && MetroTicketItem.isUsed(stack);   // per-stack data component
        boolean validTicket = isTicket && !usedTicket;
        boolean passenger = isPassenger(player);
        boolean onCooldown = isTicket && player.getCooldowns().isOnCooldown(stack.getItem());
        boolean server = !level.isClientSide && player instanceof ServerPlayer;

        if (validTicket) {
            // Fresh ticket: use it (unless the short anti-spam cooldown is running).
            if (!onCooldown && server) {
                useTicket((ServerPlayer) player, stack);
                setLamp((ServerLevel) level, pos, state, LampState.GREEN);
            }
        } else if (passenger) {
            // Any item / empty hand / already-used ticket: remove the prefix.
            if (server) {
                removePrefix((ServerPlayer) player);
            }
        } else if (usedTicket) {
            // Already-used ticket and nothing to remove: tell the player, do nothing else.
            if (!onCooldown && server) {
                ServerPlayer serverPlayer = (ServerPlayer) player;
                serverPlayer.sendSystemMessage(Component.literal(ALREADY_USED_MESSAGE).withStyle(ChatFormatting.RED));
                serverPlayer.getCooldowns().addCooldown(stack.getItem(), TICKET_COOLDOWN);
                serverPlayer.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 1.0F);
                setLamp((ServerLevel) level, pos, state, LampState.RED);
            }
        } else {
            // Not a ticket, no prefix: behave like a normal block (blocks can be placed against it).
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Switch the lamp and schedule the reset back to GRAY. */
    private void setLamp(ServerLevel level, BlockPos pos, BlockState state, LampState lamp) {
        level.setBlock(pos, state.setValue(LAMP, lamp), Block.UPDATE_ALL);
        level.scheduleTick(pos, this, LAMP_RESET_TICKS);
    }

    /** Scheduled tick: lamp back to GRAY (scheduled ticks are saved with the chunk, so this survives restarts). */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(LAMP) != LampState.GRAY) {
            level.setBlock(pos, state.setValue(LAMP, LampState.GRAY), Block.UPDATE_ALL);
        }
    }

    private static boolean isPassenger(Player player) {
        Team team = player.getTeam();
        return team != null && TEAM_NAME.equals(team.getName());
    }

    private static void useTicket(ServerPlayer player, ItemStack stack) {
        // Mark exactly one ticket as used (split it off a stack if needed).
        ItemStack usedTicket = stack;
        if (stack.getCount() > 1) {
            usedTicket = stack.copyWithCount(1);
            stack.shrink(1);
        }
        usedTicket.set(RpItemsMod.USED.get(), true);
        if (usedTicket != stack && !player.getInventory().add(usedTicket)) {
            player.drop(usedTicket, false);
        }
        player.getCooldowns().addCooldown(usedTicket.getItem(), TICKET_COOLDOWN);

        addPrefix(player);

        // Only to this player:
        player.sendSystemMessage(Component.literal("-1 поездка").withStyle(ChatFormatting.GREEN));
        player.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);

        grantFirstRideAdvancement(player);
    }

    /** Award the advancement; award() does nothing if the player already has it, so only the first use counts. */
    private static void grantFirstRideAdvancement(ServerPlayer player) {
        if (player.getServer() == null) {
            return;
        }
        AdvancementHolder advancement = player.getServer().getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(RpItemsMod.MODID, FIRST_RIDE_ADVANCEMENT));
        if (advancement != null) {
            player.getAdvancements().award(advancement, FIRST_RIDE_CRITERION);
        }
    }

    private static void addPrefix(ServerPlayer player) {
        Scoreboard scoreboard = player.level().getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(TEAM_NAME);
        if (team == null) {
            team = scoreboard.addPlayerTeam(TEAM_NAME);
        }
        team.setPlayerPrefix(Component.literal(PREFIX).withStyle(ChatFormatting.GRAY));

        String name = player.getScoreboardName();
        PlayerTeam current = scoreboard.getPlayersTeam(name);
        if (current != team) {
            if (current != null) {
                // remember the player's own team so it can be restored later
                player.getPersistentData().putString(PREV_TEAM_KEY, current.getName());
            }
            scoreboard.addPlayerToTeam(name, team);
        }
    }

    private static void removePrefix(ServerPlayer player) {
        Scoreboard scoreboard = player.level().getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(TEAM_NAME);
        String name = player.getScoreboardName();
        if (team != null && scoreboard.getPlayersTeam(name) == team) {
            scoreboard.removePlayerFromTeam(name, team);
        }
        CompoundTag data = player.getPersistentData();
        if (data.contains(PREV_TEAM_KEY)) {
            PlayerTeam previous = scoreboard.getPlayerTeam(data.getString(PREV_TEAM_KEY));
            if (previous != null) {
                scoreboard.addPlayerToTeam(name, previous);
            }
            data.remove(PREV_TEAM_KEY);
        }
        player.sendSystemMessage(Component.literal(ROLE_REMOVED_MESSAGE).withStyle(ChatFormatting.GRAY));
    }
}
