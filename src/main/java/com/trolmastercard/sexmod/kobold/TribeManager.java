package com.trolmastercard.sexmod.kobold;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** All tribes of the world (the original's KoboldManager, saved under "tribes"). */
public final class TribeManager extends SavedData {
    public static final Codec<TribeManager> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Tribe.CODEC.listOf().fieldOf("tribes").forGetter(manager -> new ArrayList<>(manager.tribes.values()))).apply(instance, TribeManager::new));
    public static final SavedDataType<TribeManager> TYPE = new SavedDataType<>("sexmod_tribes", TribeManager::new, CODEC);

    private final Map<UUID, Tribe> tribes = new HashMap<>();

    public TribeManager() {}

    private TribeManager(List<Tribe> loaded) {
        for (Tribe tribe : loaded) this.tribes.put(tribe.id, tribe);
    }

    public static TribeManager get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public @Nullable Tribe tribe(@Nullable UUID id) {
        return id == null ? null : this.tribes.get(id);
    }

    public Iterable<Tribe> all() {
        return new ArrayList<>(this.tribes.values());
    }

    public @Nullable Tribe ofMaster(UUID master) {
        for (Tribe tribe : this.tribes.values()) {
            if (master.equals(tribe.master)) return tribe;
        }
        return null;
    }

    public Tribe create(KoboldColor color) {
        Tribe tribe = new Tribe(UUID.randomUUID(), "", color);
        this.tribes.put(tribe.id, tribe);
        this.setDirty();
        return tribe;
    }

    public void remove(Tribe tribe) {
        this.tribes.remove(tribe.id);
        this.setDirty();
    }

    // --- founding, claiming and growing -----------------------------------------------------------

    /** A tribe egg: four kobolds of one colour appear around the spot, the first of them (the biggest) leads. */
    public static Tribe spawnTribe(ServerLevel level, Vec3 at) {
        TribeManager manager = get(level);
        Tribe tribe = manager.create(KoboldColor.random(level.getRandom()));
        for (int i = 0; i < 4; i++) {
            GirlEntity kobold = Main.GIRLS.get(GirlType.KOBOLD).get().create(level, EntitySpawnReason.SPAWN_ITEM_USE);
            if (kobold == null) continue;
            kobold.snapTo(at.x + level.getRandom().nextDouble() * 2.0 - 1.0, at.y, at.z + level.getRandom().nextDouble() * 2.0 - 1.0, level.getRandom().nextFloat() * 360.0F, 0.0F);
            kobold.randomizeLook();
            kobold.setBodyColor(tribe.color.name());
            kobold.setTribe(tribe.id);
            if (i == 0) {
                kobold.setBodySize(0.25F);
                kobold.setTribeLeader(true);
                tribe.leader = kobold.getUUID();
            }
            tribe.members.add(kobold.getUUID());
            level.addFreshEntity(kobold);
        }
        tribe.home = BlockPosUtil.of(at);
        manager.setDirty();
        return tribe;
    }

    /** A player takes an unclaimed tribe with the dragon staff: every member becomes theirs and the tribe has a name. */
    public static boolean claim(ServerLevel level, ServerPlayer player, Tribe tribe, String name) {
        if (tribe.claimed() || name.isBlank()) return false;
        tribe.name = name.strip().substring(0, Math.min(15, name.strip().length()));
        tribe.master = player.getUUID();
        tribe.follow = true;
        for (UUID member : tribe.members) {
            if (level.getEntity(member) instanceof GirlEntity kobold) kobold.setOwner(player.getUUID());
        }
        player.displayClientMessage(Component.translatable("msg.sexmod.tribe_formed", tribe.name).withStyle(tribe.chat()), false);
        get(level).setDirty();
        return true;
    }

    /** A hatched egg joins its tribe: same colour, same master, and the master is told. */
    public static void joinOnHatch(ServerLevel level, GirlEntity kobold, @Nullable UUID tribeId) {
        Tribe tribe = get(level).tribe(tribeId);
        if (tribe == null) return;
        kobold.setTribe(tribe.id);
        kobold.setBodyColor(tribe.color.name());
        tribe.members.add(kobold.getUUID());
        if (tribe.master != null) kobold.setOwner(tribe.master);
        get(level).setDirty();
    }

    /** A member died: the tribe loses her, and with her last member it is gone. */
    public static void onMemberDeath(ServerLevel level, GirlEntity kobold) {
        TribeManager manager = get(level);
        Tribe tribe = manager.tribe(kobold.tribeId());
        if (tribe == null) return;
        tribe.members.remove(kobold.getUUID());
        for (KoboldTask task : tribe.tasks) task.workers.remove(kobold.getUUID());
        Player master = tribe.master == null ? null : level.getPlayerByUUID(tribe.master);
        if (master != null) {
            master.displayClientMessage(Component.translatable("msg.sexmod.kobold_perished", kobold.getDisplayName()).withStyle(tribe.chat()), false);
        }
        if (tribe.members.isEmpty()) {
            if (master != null) master.displayClientMessage(Component.translatable("msg.sexmod.tribe_eradicated").withStyle(tribe.chat()), false);
            manager.remove(tribe);
        } else {
            if (kobold.getUUID().equals(tribe.leader)) tribe.leader = tribe.members.iterator().next();
            manager.setDirty();
        }
    }
}
