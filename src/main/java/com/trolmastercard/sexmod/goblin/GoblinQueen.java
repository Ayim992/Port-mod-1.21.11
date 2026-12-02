package com.trolmastercard.sexmod.goblin;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.form.PlayerForms;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The goblin queen (the original's GoblinQueenAi): she sits on her throne, steals gold from a nearby player every 32000 ticks
 * by sending a thief, and breeds with whoever walks into the throne room (the partner is pinned down by her and two guards).
 * Afterwards she is pregnant for 8400 ticks and the two guards kneel as the partner's reward.
 */
public final class GoblinQueen {
    public static final int[] SIZE = {11, 6, 11};
    // The queen's seat inside the lair, by throne direction (the lair's minimum corner is the origin).
    public static final Vec3 THRONE_YAW_180 = new Vec3(5, 1, 9);
    public static final Vec3 THRONE_YAW_NEG_90 = new Vec3(1, 1, 5);
    public static final Vec3 THRONE_YAW_0 = new Vec3(5, 1, 1);
    public static final Vec3 THRONE_YAW_90 = new Vec3(9, 1, 5);
    // Where the queen and the guards land on the partner, by throne direction (relative to the throne).
    public static final Vec3 THROW_YAW_0 = new Vec3(3, -1, 6);
    public static final Vec3 THROW_YAW_90 = new Vec3(-6, -1, 3);
    public static final Vec3 THROW_YAW_180 = new Vec3(-3, -1, -6);
    public static final Vec3 THROW_YAW_NEG_90 = new Vec3(6, -1, -3);
    public static final Vec3 BREEDING_PLAYER = new Vec3(0, -1, -4);
    public static final Vec3 GUARD_LEFT = new Vec3(1, -1, -3);
    public static final Vec3 GUARD_RIGHT = new Vec3(-1, -1, -3);
    public static final int PREGNANCY_TICKS = 8400;
    public static final int STEAL_CYCLE = 32000;
    public static final int NOTICE_TICKS = 1200;
    public static final int JUMP_TICKS = 26;
    public static final int CUM_TICKS = 100;
    /** What the thief goes for. */
    public static final Set<Item> GOLD_ITEMS = Set.of(Items.GOLDEN_HOE, Items.GOLDEN_HORSE_ARMOR, Items.GOLD_INGOT, Items.GOLDEN_APPLE,
            Items.ENCHANTED_GOLDEN_APPLE, Items.GOLDEN_AXE, Items.GOLDEN_SHOVEL, Items.GOLDEN_PICKAXE, Items.GOLDEN_SWORD, Items.GOLDEN_CARROT,
            Items.GOLDEN_HELMET, Items.GOLDEN_BOOTS, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLD_NUGGET, Items.GOLD_BLOCK,
            Items.GOLD_ORE, Items.DEEPSLATE_GOLD_ORE, Items.NETHER_GOLD_ORE, Items.RAW_GOLD, Items.RAW_GOLD_BLOCK);
    /** The queen's genes (ears, hair and colours) and the genes her guards and thieves share with her. */
    public static final String QUEEN_DNA = "3-2-2-8-8-5-7-4-5-0";

    private final GirlEntity goblin;
    private final GoblinBrain brain;
    private Vec3 thronePos = Vec3.ZERO;
    private float throneYaw;
    private final List<UUID> guards = new ArrayList<>();
    private long impregnationTick = -1L;
    private long noticeTick;
    private int robTicks = 31520;
    private boolean reachedCum;
    private boolean farewell;
    private boolean recorded;

    GoblinQueen(GirlEntity goblin, GoblinBrain brain) {
        this.goblin = goblin;
        this.brain = brain;
    }

    public Vec3 thronePos() {
        return this.thronePos;
    }

    public float throneYaw() {
        return this.throneYaw;
    }

    public void setRobTicks(int ticks) {
        this.robTicks = ticks;
    }

    /** Makes this goblin the queen of a throne. */
    public void crown(Vec3 throne, float yaw) {
        this.thronePos = throne;
        this.throneYaw = yaw;
        this.goblin.setTribeLeader(true);
        this.goblin.setDna(QUEEN_DNA);
        this.goblin.setPos(throne);
        this.goblin.setYRot(yaw);
        this.goblin.yBodyRot = yaw;
        this.goblin.setYHeadRot(yaw);
        this.brain.setMode(GoblinBrain.Mode.SIT);
    }

    public static Vec3 seat(float yaw) {
        return switch ((int)yaw) {
            case -90 -> THRONE_YAW_NEG_90;
            case 0 -> THRONE_YAW_0;
            case 90 -> THRONE_YAW_90;
            default -> THRONE_YAW_180;
        };
    }

    private Vec3 landing() {
        return this.thronePos.add(switch ((int)this.throneYaw) {
            case -90 -> THROW_YAW_NEG_90;
            case 90 -> THROW_YAW_90;
            case 180 -> THROW_YAW_180;
            default -> THROW_YAW_0;
        });
    }

    /** The throne room: where a player triggers the breeding. */
    public AABB zone() {
        Vec3 origin = this.thronePos.subtract(0.5, 0.0, 0.5).subtract(seat(this.throneYaw));
        return new AABB(origin.x, origin.y, origin.z, origin.x + SIZE[0], origin.y + SIZE[1], origin.z + SIZE[2]);
    }

    public boolean pregnant() {
        return this.goblin.goblinPregnant();
    }

    public void tick(ServerLevel level) {
        if (!this.goblin.isTribeLeader()) return;
        if (!this.recorded) {
            this.recorded = true;
            GoblinLair.get(level).add(net.minecraft.core.BlockPos.containing(this.thronePos));
        }
        if (this.pregnant() && this.impregnationTick + PREGNANCY_TICKS < level.getGameTime()) this.goblin.setGoblinPregnant(false);
        if (this.brain.mode() == GoblinBrain.Mode.SIT) {
            if (this.goblin.position().distanceToSqr(this.thronePos) > 0.0025) this.goblin.setPos(this.thronePos);
            this.goblin.setYRot(this.throneYaw);
            this.goblin.yBodyRot = this.throneYaw;
            if (!this.goblin.inScene()) {
                this.tryStartBreeding(level);
                this.tickGoldSteal(level);
            }
        }
        if (this.brain.mode() == GoblinBrain.Mode.SCENE) this.syncGuards(level);
        this.checkFarewell(level);
    }

    // --- breeding ------------------------------------------------------------------------------

    private void tryStartBreeding(ServerLevel level) {
        if (this.goblin.getPassengers().size() > 0) return;
        List<ServerPlayer> players = level.getEntitiesOfClass(ServerPlayer.class, this.zone(),
                player -> !player.isSpectator() && !player.isPassenger() && !PlayerForms.isTransformed(player) && player.onGround());
        if (players.isEmpty()) return;
        ServerPlayer player = players.get(0);
        if (this.pregnant()) {
            if (this.noticeTick + NOTICE_TICKS < level.getGameTime()) {
                player.displayClientMessage(Component.translatable("msg.sexmod.goblin.pregnant"), true);
                this.noticeTick = level.getGameTime();
            }
            return;
        }
        this.startBreeding(level, player);
    }

    /** She and her guards leap onto the player (the original's JUMP_0/1/2) and the breeding scene begins. */
    public void startBreeding(ServerLevel level, ServerPlayer player) {
        this.reachedCum = false;
        this.farewell = false;
        List<GirlEntity> pair = this.ensureGuards(level);
        float yaw = player.getYRot() + 180.0F;
        this.goblin.setPos(player.getX(), player.getY(), player.getZ());
        this.goblin.setYRot(yaw);
        this.goblin.yBodyRot = yaw;
        for (GirlEntity guard : pair) {
            guard.setPos(player.getX(), player.getY(), player.getZ());
            guard.setYRot(yaw);
            guard.yBodyRot = yaw;
            guard.goblinBrain().setMode(GoblinBrain.Mode.GUARD_SCENE);
            guard.goblinBrain().setGuardOf(this.goblin.getUUID());
        }
        this.goblin.beginGoblinScene(player, "breeding");
        if (!this.goblin.inScene()) {
            // the scene could not start (the player is busy): the guards go back
            for (GirlEntity guard : pair) guard.discard();
            this.guards.clear();
            this.brain.setMode(GoblinBrain.Mode.SIT);
            return;
        }
        this.syncGuards(level);
    }

    /** Called whenever the queen's scene clip changes (before the client sees it). */
    public void onClip(String clip) {
        if (!(this.goblin.level() instanceof ServerLevel level)) return;
        switch (clip.toLowerCase()) {
            case "breeding_intro_1" -> {
                // the throw: she and the guards land on the pinned partner at the foot of the throne
                Vec3 spot = this.landing();
                this.goblin.setPos(spot);
                this.goblin.setSceneYaw(this.throneYaw);
                this.goblin.setYRot(this.throneYaw);
                this.goblin.yBodyRot = this.throneYaw;
                for (GirlEntity guard : this.liveGuards(level)) {
                    guard.setPos(spot);
                    guard.setYRot(this.throneYaw);
                    guard.yBodyRot = this.throneYaw;
                }
            }
            case "breeding_cum_1" -> {
                this.reachedCum = true;
                this.goblin.setGoblinPregnant(true);
                this.impregnationTick = level.getGameTime();
                this.noticeTick = level.getGameTime();
            }
            default -> {
            }
        }
    }

    /** The guards play the clip that matches the queen's. */
    private void syncGuards(ServerLevel level) {
        List<GirlEntity> pair = this.liveGuards(level);
        if (pair.size() < 2) return;
        String clip = this.goblin.getAnimation().toLowerCase();
        String first;
        String second;
        if (clip.startsWith("jump")) {
            first = "jump_2";
            second = "jump_3";
        } else if (clip.startsWith("breeding_intro")) {
            first = "breeding_intro_2";
            second = "breeding_intro_3";
        } else if (clip.startsWith("breeding_cum")) {
            first = "breeding_cum_2";
            second = "breeding_cum_3";
        } else if (clip.startsWith("breeding_fast")) {
            first = "breeding_2";
            second = "breeding_fast_3";
        } else if (clip.startsWith("breeding_slow")) {
            first = "breeding_2";
            second = "breeding_slow_3";
        } else {
            return;
        }
        if (!first.equals(pair.get(0).actionClip())) pair.get(0).setActionClip(first);
        if (!second.equals(pair.get(1).actionClip())) pair.get(1).setActionClip(second);
    }

    /** The scene is over: the partner is set down in front of the throne and the guards kneel as the reward. */
    public void finishBreeding(@Nullable ServerPlayer partner) {
        if (!(this.goblin.level() instanceof ServerLevel level)) return;
        this.brain.setMode(GoblinBrain.Mode.SIT);
        this.goblin.setPos(this.thronePos);
        this.goblin.setYRot(this.throneYaw);
        List<GirlEntity> pair = this.liveGuards(level);
        if (!this.reachedCum || partner == null || pair.size() < 2) {
            // an interrupted scene: nobody gets a reward
            for (GirlEntity guard : pair) guard.discard();
            this.guards.clear();
            return;
        }
        float yaw = this.throneYaw + 180.0F;
        Vec3[] spots = {this.thronePos.add(GoblinBrain.rotateYaw(GUARD_LEFT, yaw)), this.thronePos.add(GoblinBrain.rotateYaw(GUARD_RIGHT, yaw))};
        Vec3 player = this.thronePos.add(GoblinBrain.rotateYaw(BREEDING_PLAYER, yaw));
        for (int i = 0; i < 2; i++) {
            GirlEntity guard = pair.get(i);
            guard.setPos(spots[i]);
            guard.setYRot(0.0F);
            guard.goblinBrain().setMode(GoblinBrain.Mode.AWAIT);
        }
        partner.teleportTo(level, player.x, player.y, player.z, java.util.Set.of(), yaw, 30.0F, true);
        this.goblin.say("goblin.dialogue.thanks");
    }

    private void checkFarewell(ServerLevel level) {
        if (this.guards.isEmpty() || this.brain.mode() == GoblinBrain.Mode.SCENE) return;
        List<GirlEntity> pair = this.liveGuards(level);
        boolean taken = false;
        for (GirlEntity guard : pair) taken |= guard.isTamed();
        if (!taken) return;
        this.goblin.say("goblin.dialogue.farewell");
        for (GirlEntity guard : pair) {
            if (!guard.isTamed()) guard.goblinBrain().setMode(GoblinBrain.Mode.VANISH);
            else guard.goblinBrain().setGuardOf(null);
        }
        this.guards.clear();
    }

    private List<GirlEntity> liveGuards(ServerLevel level) {
        List<GirlEntity> live = new ArrayList<>();
        for (UUID id : this.guards) {
            if (level.getEntity(id) instanceof GirlEntity guard && !guard.isRemoved()) live.add(guard);
        }
        return live;
    }

    /** Her two guards; missing ones are made anew with her looks (the original's ensureGuardsSpawned). */
    public List<GirlEntity> ensureGuards(ServerLevel level) {
        List<GirlEntity> live = this.liveGuards(level);
        if (live.size() >= 2) return live;
        for (GirlEntity guard : live) guard.discard();
        this.guards.clear();
        List<GirlEntity> made = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            GirlEntity guard = makeGoblin(level, this.goblin.position(), this.goblin.getUUID(), this.goblin.dna());
            guard.goblinBrain().setMode(GoblinBrain.Mode.GUARD_SCENE);
            level.addFreshEntity(guard);
            this.guards.add(guard.getUUID());
            made.add(guard);
        }
        return made;
    }

    /** A goblin of this queen's clan: guards and thieves look like her (same ears, hair and skin). */
    public static GirlEntity makeGoblin(ServerLevel level, Vec3 at, UUID queen, String queenDna) {
        GirlEntity goblin = Main.GIRLS.get(GirlType.GOBLIN).get().create(level, EntitySpawnReason.MOB_SUMMONED);
        goblin.setPos(at);
        goblin.setDna(GoblinLook.clanDna(queenDna));
        goblin.goblinBrain().setGuardOf(queen);
        return goblin;
    }

    // --- gold ----------------------------------------------------------------------------------

    /** Every 32000 ticks she sends a thief after a gold item of the nearest player within 100 blocks who carries some. */
    private void tickGoldSteal(ServerLevel level) {
        if (this.goblin.isTamed() || this.pregnant()) return;
        if (++this.robTicks < STEAL_CYCLE) return;
        ServerPlayer player = null;
        List<Integer> slots = new ArrayList<>();
        double best = 100.0 * 100.0;
        for (ServerPlayer candidate : level.players()) {
            if (candidate.isSpectator() || !candidate.onGround()) continue;
            double dx = candidate.getX() - this.goblin.getX();
            double dz = candidate.getZ() - this.goblin.getZ();
            double distance = dx * dx + dz * dz;
            if (distance >= best) continue;
            List<Integer> found = new ArrayList<>();
            for (int slot = 0; slot < 36; slot++) {
                ItemStack stack = candidate.getInventory().getItem(slot);
                if (!stack.isEmpty() && GOLD_ITEMS.contains(stack.getItem())) found.add(slot);
            }
            if (found.isEmpty()) continue;
            best = distance;
            player = candidate;
            slots = found;
        }
        if (player == null) return;
        int slot = slots.get(this.goblin.getRandom().nextInt(slots.size()));
        ItemStack taken = player.getInventory().getItem(slot).copy();
        player.getInventory().setItem(slot, ItemStack.EMPTY);
        Vec3 behind = GoblinBrain.rotateYaw(new Vec3(0.0, 0.0, -0.2), player.getYHeadRot());
        GirlEntity thief = makeGoblin(level, new Vec3(player.getX() + behind.x, player.getY(), player.getZ() + behind.z), this.goblin.getUUID(), this.goblin.dna());
        thief.goblinBrain().setMode(GoblinBrain.Mode.RUN);
        thief.goblinBrain().setStolen(taken);
        level.addFreshEntity(thief);
        player.displayClientMessage(Component.translatable("msg.sexmod.goblin.stolen", thief.getDisplayName(), taken.getHoverName()), false);
        this.robTicks = 0;
    }

    // --- persistence -----------------------------------------------------------------------------

    void save(ValueOutput output) {
        if (!this.goblin.isTribeLeader()) return;
        output.putDouble("ThroneX", this.thronePos.x);
        output.putDouble("ThroneY", this.thronePos.y);
        output.putDouble("ThroneZ", this.thronePos.z);
        output.putFloat("ThroneYaw", this.throneYaw);
        output.putLong("Impregnation", this.impregnationTick);
        output.putInt("RobTicks", this.robTicks);
        output.putBoolean("Pregnant", this.goblin.goblinPregnant());
        ValueOutput.TypedOutputList<UUID> list = output.list("Guards", UUIDUtil.CODEC);
        for (UUID guard : this.guards) list.add(guard);
    }

    void load(ValueInput input) {
        this.thronePos = new Vec3(input.getDoubleOr("ThroneX", this.goblin.getX()), input.getDoubleOr("ThroneY", this.goblin.getY()), input.getDoubleOr("ThroneZ", this.goblin.getZ()));
        this.throneYaw = input.getFloatOr("ThroneYaw", this.goblin.getYRot());
        this.impregnationTick = input.getLongOr("Impregnation", -1L);
        this.robTicks = input.getIntOr("RobTicks", 31520);
        this.goblin.setGoblinPregnant(input.getBooleanOr("Pregnant", false));
        this.guards.clear();
        input.listOrEmpty("Guards", UUIDUtil.CODEC).forEach(this.guards::add);
    }
}
