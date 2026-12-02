package com.trolmastercard.sexmod.form;

import com.mojang.brigadier.CommandDispatcher;
import com.trolmastercard.sexmod.Config;
import com.trolmastercard.sexmod.GirlActions;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.registry.ModEffects;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * The horny-potion transformation. A transformed player is invisible and followed by a bound proxy
 * character of the chosen type; other players ask the proxy for scenes and the owner accepts or
 * declines. (The original had a separate entity class per character for this; the proxy reuses the
 * NPC scene engine instead.)
 */
@EventBusSubscriber(modid = Main.MODID)
public final class PlayerForms {
    private static final String KEY = "sexmod_form";
    private static final long REQUEST_TIMEOUT_TICKS = 1200L;
    private static final Set<GirlType> FLIERS = Set.of(GirlType.ALLIE, GirlType.BEE, GirlType.GALATH);

    /** Set by the client entrypoint: opens the girl picker with the player's current form id ("" = none). */
    public static Consumer<String> openPicker = form -> {};

    private static final Map<UUID, UUID> PROXIES = new HashMap<>();
    private static final Set<UUID> PICKING = new HashSet<>();
    private static final Map<UUID, Request> PENDING = new HashMap<>();
    private static final Map<UUID, Vec3> FROZEN = new HashMap<>();

    public record Request(UUID requester, UUID proxy, String action, long expires) {}

    private PlayerForms() {}

    // --- state ----------------------------------------------------------------------------------

    public static @Nullable GirlType formOf(Player player) {
        String id = player.getPersistentData().getStringOr(KEY, "");
        for (GirlType type : GirlType.values()) {
            if (type.id.equals(id)) return type;
        }
        return null;
    }

    public static boolean isTransformed(Player player) {
        return formOf(player) != null;
    }

    public static @Nullable GirlEntity proxyOf(ServerPlayer player) {
        UUID id = PROXIES.get(player.getUUID());
        if (id == null || !(player.level() instanceof ServerLevel level)) return null;
        return level.getEntity(id) instanceof GirlEntity girl && !girl.isRemoved() ? girl : null;
    }

    // --- transform / revert ---------------------------------------------------------------------

    public static void transform(ServerPlayer player, GirlType type) {
        discardProxy(player);
        player.getPersistentData().putString(KEY, type.id);
        player.setInvisible(true);
        spawnProxy(player, type);
        updateFlight(player, type);
        player.displayClientMessage(Component.translatable("msg.sexmod.transformed", Component.translatable("entity.sexmod." + type.id)), true);
    }

    public static void revert(ServerPlayer player) {
        discardProxy(player);
        player.getPersistentData().remove(KEY);
        FROZEN.remove(player.getUUID());
        player.setInvisible(false);
        updateFlight(player, null);
        player.displayClientMessage(Component.translatable("msg.sexmod.reverted"), true);
    }

    private static GirlEntity spawnProxy(ServerPlayer player, GirlType type) {
        ServerLevel level = player.level();
        GirlEntity proxy = Main.GIRLS.get(type).get().create(level, EntitySpawnReason.COMMAND);
        proxy.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
        proxy.becomePlayerForm(player);
        level.addFreshEntity(proxy);
        PROXIES.put(player.getUUID(), proxy.getUUID());
        return proxy;
    }

    private static void discardProxy(ServerPlayer player) {
        GirlEntity proxy = proxyOf(player);
        if (proxy != null) {
            proxy.ejectPassengers();
            proxy.discard();
        }
        PROXIES.remove(player.getUUID());
    }

    private static void updateFlight(ServerPlayer player, @Nullable GirlType type) {
        if (player.isCreative() || player.isSpectator()) return;
        boolean fly = type != null && FLIERS.contains(type) && Config.ALLOW_FLYING.get();
        player.getAbilities().mayfly = fly;
        if (!fly) player.getAbilities().flying = false;
        player.onUpdateAbilities();
    }

    // --- per tick -------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        tickPlayer(player);
    }

    public static void tickPlayer(ServerPlayer player) {
        MobEffectInstance horny = player.getEffect(ModEffects.HORNY);
        if (horny != null && horny.getDuration() <= 3500) {
            player.removeEffect(ModEffects.HORNY);
            PICKING.add(player.getUUID());
            GirlType current = formOf(player);
            if (player.connection != null && player.connection.hasChannel(OpenPickerPayload.TYPE)) {
                PacketDistributor.sendToPlayer(player, new OpenPickerPayload(current == null ? "" : current.id));
            }
        }
        expireRequest(player);
        GirlType type = formOf(player);
        if (type == null) return;
        if (!player.isInvisible()) player.setInvisible(true);
        GirlEntity proxy = proxyOf(player);
        if (proxy == null || proxy.girlType() != type) proxy = spawnProxy(player, type);
        if (proxy.inScene()) {
            Vec3 frozen = FROZEN.computeIfAbsent(player.getUUID(), id -> player.position());
            if (player.distanceToSqr(frozen) > 0.04) {
                player.setDeltaMovement(Vec3.ZERO);
                if (player.connection != null) {
                    player.connection.teleport(frozen.x, frozen.y, frozen.z, player.getYRot(), player.getXRot());
                } else {
                    player.setPos(frozen);
                }
            }
        } else if (proxy.girlType() == GirlType.GOBLIN && proxy.goblinBrain().carriesPlayerForm()) {
            // a transformed goblin that someone carries or throws takes the player along (the original threw the player's own entity)
            FROZEN.remove(player.getUUID());
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0;
            if (player.connection != null) {
                player.connection.teleport(proxy.getX(), proxy.getY(), proxy.getZ(), player.getYRot(), player.getXRot());
            } else {
                player.setPos(proxy.position());
            }
        } else {
            FROZEN.remove(player.getUUID());
            proxy.setPos(player.getX(), player.getY(), player.getZ());
            proxy.setYRot(player.getYRot());
            proxy.yBodyRot = player.yBodyRot;
            proxy.setYHeadRot(player.getYHeadRot());
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            discardProxy(player);
            PICKING.remove(player.getUUID());
            PENDING.remove(player.getUUID());
            FROZEN.remove(player.getUUID());
        }
    }

    // --- picker packets -------------------------------------------------------------------------

    public static void onPick(ServerPlayer player, String form) {
        if (!PICKING.remove(player.getUUID())) return;
        if (form.isEmpty()) {
            if (isTransformed(player)) revert(player);
            return;
        }
        for (GirlType type : GirlType.values()) {
            if (type.id.equals(form)) {
                transform(player, type);
                return;
            }
        }
    }

    // --- scene requests -------------------------------------------------------------------------

    /** Another player asked a transformed player's character for a scene. */
    public static void request(ServerPlayer requester, GirlEntity proxy, String actionId) {
        Player owner = proxy.getOwnerPlayer();
        if (owner == null || owner.getUUID().equals(requester.getUUID())) return;
        boolean known = GirlActions.DRESS.equals(actionId) || GirlActions.STRIP.equals(actionId) || GirlActions.find(proxy.girlType(), actionId) != null;
        if (!known) return;
        if (proxy.inScene()) {
            requester.displayClientMessage(Component.translatable("msg.sexmod.busy", proxy.getDisplayName()), true);
            return;
        }
        PENDING.put(owner.getUUID(), new Request(requester.getUUID(), proxy.getUUID(), actionId, proxy.level().getGameTime() + REQUEST_TIMEOUT_TICKS));
        Component accept = Component.translatable("msg.sexmod.accept").withStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/sexmod accept")).withColor(0x55FF55));
        Component decline = Component.translatable("msg.sexmod.decline").withStyle(Style.EMPTY.withClickEvent(new ClickEvent.RunCommand("/sexmod decline")).withColor(0xFF5555));
        owner.displayClientMessage(Component.translatable("msg.sexmod.request", requester.getDisplayName(), actionName(actionId))
                .append(" ").append(accept).append(" ").append(decline), false);
        owner.displayClientMessage(Component.translatable("msg.sexmod.request_timeout_note"), false);
        requester.displayClientMessage(Component.translatable("msg.sexmod.request_sent", owner.getDisplayName()), true);
    }

    private static Component actionName(String actionId) {
        return Component.translatable("action.sexmod." + actionId);
    }

    public static boolean accept(ServerPlayer owner) {
        Request request = PENDING.remove(owner.getUUID());
        if (request == null || owner.level().getGameTime() > request.expires()) {
            owner.displayClientMessage(Component.translatable("msg.sexmod.no_request"), false);
            return false;
        }
        Player requester = owner.level().getPlayerByUUID(request.requester());
        if (!(requester instanceof ServerPlayer actor) || !(owner.level().getEntity(request.proxy()) instanceof GirlEntity proxy) || proxy.inScene()) {
            owner.displayClientMessage(Component.translatable("msg.sexmod.no_request"), false);
            return false;
        }
        proxy.approvedRequest = true;
        proxy.performAction(actor, request.action());
        proxy.approvedRequest = false;
        return true;
    }

    public static boolean decline(ServerPlayer owner) {
        Request request = PENDING.remove(owner.getUUID());
        if (request == null) return false;
        Player requester = owner.level().getPlayerByUUID(request.requester());
        if (requester != null) requester.displayClientMessage(Component.translatable("msg.sexmod.request_declined", owner.getDisplayName()), false);
        return true;
    }

    private static void expireRequest(ServerPlayer owner) {
        Request request = PENDING.get(owner.getUUID());
        if (request == null || owner.level().getGameTime() <= request.expires()) return;
        PENDING.remove(owner.getUUID());
        Player requester = owner.level().getPlayerByUUID(request.requester());
        if (requester != null) requester.displayClientMessage(Component.translatable("msg.sexmod.request_expired"), false);
    }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("sexmod")
                .then(Commands.literal("accept").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    if (com.trolmastercard.sexmod.NpcRequests.hasPending(player)) return com.trolmastercard.sexmod.NpcRequests.accept(player) ? 1 : 0;
                    return accept(player) ? 1 : 0;
                }))
                .then(Commands.literal("decline").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    if (com.trolmastercard.sexmod.NpcRequests.hasPending(player)) return com.trolmastercard.sexmod.NpcRequests.decline(player) ? 1 : 0;
                    return decline(player) ? 1 : 0;
                }))
                .then(Commands.literal("revert").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    if (!isTransformed(player)) return 0;
                    revert(player);
                    return 1;
                })));
    }
}
