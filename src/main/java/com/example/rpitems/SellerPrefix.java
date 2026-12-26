package com.example.rpitems;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/** Gray "Продавец " prefix, done with a team like the passenger prefix of the validator. */
public final class SellerPrefix {
    public static final String TEAM_NAME = "tt_seller";
    public static final String PREFIX = "Продавец ";
    private static final String PREV_TEAM_KEY = "transporttools_seller_prev_team";

    private SellerPrefix() {
    }

    public static void add(ServerPlayer player) {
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
                CompoundTag data = persisted(player);
                data.putString(PREV_TEAM_KEY, current.getName());
                player.getPersistentData().put(Player.PERSISTED_NBT_TAG, data);
            }
            scoreboard.addPlayerToTeam(name, team);
        }
    }

    public static void remove(ServerPlayer player) {
        Scoreboard scoreboard = player.level().getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(TEAM_NAME);
        String name = player.getScoreboardName();
        if (team == null || scoreboard.getPlayersTeam(name) != team) {
            return;
        }
        scoreboard.removePlayerFromTeam(name, team);
        CompoundTag data = persisted(player);
        PlayerTeam previous = scoreboard.getPlayerTeam(data.getString(PREV_TEAM_KEY));
        if (previous != null) {
            scoreboard.addPlayerToTeam(name, previous);
        }
        data.remove(PREV_TEAM_KEY);
    }

    /** The part of the player's data that survives death. */
    private static CompoundTag persisted(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }
}
