package com.trolmastercard.sexmod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * Autonomous advances (the wild bee, a pregnant slime girl) never force a scene on a player: the character asks
 * and the player accepts or declines (/sexmod accept | decline). The original started these scenes by itself.
 */
public final class NpcRequests {
    public static final long TIMEOUT_TICKS = 1200L;

    private record Pending(UUID girl, String action, long expires) {}

    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private NpcRequests() {}

    public static void ask(ServerPlayer player, GirlEntity girl, String actionId) {
        PENDING.put(player.getUUID(), new Pending(girl.getUUID(), actionId, girl.level().getGameTime() + TIMEOUT_TICKS));
        Component accept = Component.translatable("msg.sexmod.accept").withStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/sexmod accept")).withColor(0x55FF55));
        Component decline = Component.translatable("msg.sexmod.decline").withStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/sexmod decline")).withColor(0xFF5555));
        player.displayClientMessage(Component.translatable("msg.sexmod.npc_request", girl.getDisplayName(), Component.translatable("action.sexmod." + actionId))
                .append(" ").append(accept).append(" ").append(decline), false);
    }

    public static boolean hasPending(ServerPlayer player) {
        return PENDING.containsKey(player.getUUID());
    }

    public static boolean accept(ServerPlayer player) {
        Pending pending = PENDING.remove(player.getUUID());
        if (pending == null || player.level().getGameTime() > pending.expires()) return false;
        if (!(player.level().getEntity(pending.girl()) instanceof GirlEntity girl) || girl.inScene()) return false;
        return girl.startApproved(player, pending.action());
    }

    public static boolean decline(ServerPlayer player) {
        Pending pending = PENDING.remove(player.getUUID());
        if (pending == null) return false;
        if (player.level().getEntity(pending.girl()) instanceof GirlEntity girl) girl.onAdvanceDeclined(player);
        return true;
    }

    public static @Nullable String pendingAction(ServerPlayer player) {
        Pending pending = PENDING.get(player.getUUID());
        return pending == null ? null : pending.action();
    }
}
