package com.trolmastercard.sexmod.kobold;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import org.jspecify.annotations.Nullable;

/**
 * One kobold tribe: its colour and name, its master once somebody has claimed it, the members and their leader, the home they
 * return to, the beds and chests their master marked, the work orders and whether they follow the master.
 */
public final class Tribe {
    public final UUID id;
    public String name;
    public KoboldColor color;
    public @Nullable UUID master;
    public @Nullable UUID leader;
    public final Set<UUID> members = new LinkedHashSet<>();
    public @Nullable BlockPos home;
    public final Set<BlockPos> beds = new LinkedHashSet<>();
    public final Set<BlockPos> chests = new LinkedHashSet<>();
    public final List<KoboldTask> tasks = new ArrayList<>();
    public boolean follow;
    /** Resting at night, working by day (not saved: worked out from the time). */
    public transient boolean resting;
    public transient int alertTicks;
    /** Whoever attacked a member lately: the leader goes after them. */
    public final transient Set<UUID> combatants = new LinkedHashSet<>();
    public transient long lastAlert;
    /** When set, the tribe works or rests regardless of the clock (used by tests and commands). */
    public transient @Nullable Boolean forcedRest;

    public static final Codec<Tribe> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(tribe -> tribe.id),
            Codec.STRING.fieldOf("name").forGetter(tribe -> tribe.name),
            Codec.STRING.fieldOf("color").forGetter(tribe -> tribe.color.name()),
            UUIDUtil.CODEC.optionalFieldOf("master").forGetter(tribe -> Optional.ofNullable(tribe.master)),
            UUIDUtil.CODEC.optionalFieldOf("leader").forGetter(tribe -> Optional.ofNullable(tribe.leader)),
            UUIDUtil.CODEC.listOf().fieldOf("members").forGetter(tribe -> new ArrayList<>(tribe.members)),
            BlockPos.CODEC.optionalFieldOf("home").forGetter(tribe -> Optional.ofNullable(tribe.home)),
            BlockPos.CODEC.listOf().fieldOf("beds").forGetter(tribe -> new ArrayList<>(tribe.beds)),
            BlockPos.CODEC.listOf().fieldOf("chests").forGetter(tribe -> new ArrayList<>(tribe.chests)),
            KoboldTask.CODEC.listOf().fieldOf("tasks").forGetter(tribe -> tribe.tasks),
            Codec.BOOL.fieldOf("follow").forGetter(tribe -> tribe.follow)).apply(instance, Tribe::load));

    public Tribe(UUID id, String name, KoboldColor color) {
        this.id = id;
        this.name = name;
        this.color = color;
    }

    private static Tribe load(UUID id, String name, String color, Optional<UUID> master, Optional<UUID> leader, List<UUID> members,
            Optional<BlockPos> home, List<BlockPos> beds, List<BlockPos> chests, List<KoboldTask> tasks, boolean follow) {
        Tribe tribe = new Tribe(id, name, KoboldColor.byName(color));
        tribe.master = master.orElse(null);
        tribe.leader = leader.orElse(null);
        tribe.members.addAll(members);
        tribe.home = home.orElse(null);
        tribe.beds.addAll(beds);
        tribe.chests.addAll(chests);
        tribe.tasks.addAll(tasks);
        tribe.follow = follow;
        return tribe;
    }

    public boolean claimed() {
        return this.master != null;
    }

    /** The original's capacity gate: the beds marked (two blocks each) must cover every member before the tribe works. */
    public int bedCount() {
        return this.beds.size() / 2;
    }

    public boolean hasBedsForAll() {
        return this.bedCount() >= this.members.size();
    }

    /** Chat colour of the tribe, from its colour. */
    public net.minecraft.ChatFormatting chat() {
        return this.color.chat;
    }
}
