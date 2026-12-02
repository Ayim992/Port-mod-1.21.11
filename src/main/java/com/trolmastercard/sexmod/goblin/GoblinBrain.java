package com.trolmastercard.sexmod.goblin;

import com.trolmastercard.sexmod.GirlActions;
import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.GirlType;
import com.trolmastercard.sexmod.OpenMenuPayload;
import com.trolmastercard.sexmod.form.PlayerForms;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * The goblin's own state machine (the original's GoblinEntity/GoblinThrow/GoblinInteractions): she is picked up and
 * carried on a player's shoulder, thrown, runs off as a gold thief and is caught, stands guard where she was dropped;
 * her queen sits on a throne (see {@link GoblinQueen}). The paizuri, nelson and breeding scenes run on the ordinary
 * scene engine; this class only prepares them and cleans up afterwards.
 */
public final class GoblinBrain {
    /** What she is doing; {@link #clip} is the clip the clients play ("%" becomes 1 for the owner in first person, else 3). */
    public enum Mode {
        NULL(""), RUN("running"), PICK_UP("pick_up_%person"), SHOULDER("shoulder_idle"),
        CATCH("catch_%person"), CATCH_BJ("catch_%personBj"), CATCH_BJ_IDLE("catch_%personBj_idle"),
        THROWING("throw_%person"), THROWN("thrown"), STAND_UP("stand_up"),
        SIT("sit"), AWAIT("await_pick_up"), VANISH("await_pick_up"),
        /** A scene of the ordinary engine (or, for a guard, the queen's scene) has her. */
        SCENE(""), GUARD_SCENE("");

        public final String clip;

        Mode(String clip) {
            this.clip = clip;
        }
    }

    public static final int PICK_UP_TICKS = 45;
    public static final int LAUNCH_TICK = 15;
    public static final int THROW_END_TICK = 39;
    public static final int LAND_TICKS = 30;
    public static final int STAND_UP_TICKS = 37;
    public static final int CATCH_TICKS = 170;
    public static final int CATCH_BJ_TICKS = 28;
    public static final double CATCH_RANGE = 3.5;
    public static final float RUN_SPEED = 0.825F;
    /** A thief that has not been caught after this long has got away; she drops what she stole where she vanishes. */
    public static final int RUN_TIMEOUT = 12000;
    private static final double GUARD_RANGE = Math.sqrt(800.0);

    private final GirlEntity goblin;
    private final GoblinQueen queen;
    private Mode mode = Mode.NULL;
    private int ticks;
    private int landTicks;
    private int fadeTicks;
    private ItemStack stolen = ItemStack.EMPTY;
    private @Nullable BlockPos guardPost;
    private int guardPostTicks;
    private boolean checkedStray;
    private @Nullable UUID guardOf;

    public GoblinBrain(GirlEntity goblin) {
        this.goblin = goblin;
        this.queen = new GoblinQueen(goblin, this);
    }

    public GoblinQueen queen() {
        return this.queen;
    }

    public Mode mode() {
        return this.mode;
    }

    public ItemStack stolen() {
        return this.stolen;
    }

    public void setStolen(ItemStack stack) {
        this.stolen = stack;
        this.goblin.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    /** Which queen's guard she is (a stray guard that is not in a scene disappears). */
    public void setGuardOf(@Nullable UUID queenId) {
        this.guardOf = queenId;
    }

    public @Nullable UUID guardOf() {
        return this.guardOf;
    }

    public void setMode(Mode next) {
        this.mode = next;
        this.ticks = 0;
        this.landTicks = 0;
        this.goblin.setActionClip(next.clip);
        boolean glued = next == Mode.PICK_UP || next == Mode.SHOULDER || next == Mode.CATCH || next == Mode.CATCH_BJ || next == Mode.CATCH_BJ_IDLE
                || next == Mode.THROWING || next == Mode.SIT || next == Mode.GUARD_SCENE || next == Mode.SCENE;
        this.goblin.noPhysics = glued && next != Mode.SIT && next != Mode.SCENE;
        this.goblin.setNoGravity(glued);
        if (!glued) this.goblin.setNoGravity(false);
        this.goblin.getNavigation().stop();
    }

    /** Not moving on her own (the ordinary AI is suspended). */
    public boolean immobile() {
        return this.mode != Mode.NULL && this.mode != Mode.RUN && this.mode != Mode.THROWN;
    }

    /** Whether a player's click can target her (she is not on someone's shoulder or in a scene). */
    public boolean pickable() {
        return this.mode == Mode.NULL || this.mode == Mode.RUN || this.mode == Mode.AWAIT || this.mode == Mode.SIT;
    }

    public boolean carried() {
        return this.mode == Mode.PICK_UP || this.mode == Mode.SHOULDER || this.mode == Mode.CATCH || this.mode == Mode.CATCH_BJ
                || this.mode == Mode.CATCH_BJ_IDLE || this.mode == Mode.THROWING;
    }

    /** True while the owner's player entity should be dragged along with this goblin (a transformed goblin player being carried or thrown). */
    public boolean carriesPlayerForm() {
        return this.goblin.isPlayerForm() && (this.carried() || this.mode == Mode.THROWN || this.mode == Mode.STAND_UP);
    }

    // --- interaction ---------------------------------------------------------------------------

    /** Right-click: pick her up, or catch the thief. */
    public InteractionResult interact(ServerPlayer player) {
        if (this.goblin.isTribeLeader()) return InteractionResult.SUCCESS;
        if (this.mode == Mode.RUN) {
            if (this.goblin.distanceTo(player) > CATCH_RANGE) {
                player.displayClientMessage(Component.translatable("msg.sexmod.goblin.closer"), true);
            } else {
                this.catchBy(player);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.mode != Mode.NULL && this.mode != Mode.AWAIT) return InteractionResult.SUCCESS;
        if (carrying(player.level(), player.getUUID())) {
            player.displayClientMessage(Component.translatable("msg.sexmod.goblin.carrying"), true);
        } else {
            this.pickUp(player);
        }
        return InteractionResult.SUCCESS;
    }

    /** Whether the player already carries a goblin (one per player). */
    public static boolean carrying(net.minecraft.world.level.Level level, UUID player) {
        if (!(level instanceof ServerLevel server)) return false;
        for (net.minecraft.world.entity.Entity entity : server.getAllEntities()) {
            if (entity instanceof GirlEntity girl && girl.girlType() == GirlType.GOBLIN && !girl.isRemoved()
                    && player.equals(girl.carrierId()) && girl.goblinBrain().carried()) return true;
        }
        return false;
    }

    public void pickUp(Player player) {
        this.goblin.setCarrier(player.getUUID());
        this.goblin.setTamed(true);
        this.setMode(Mode.PICK_UP);
        this.ticks = PICK_UP_TICKS;
    }

    public void catchBy(Player player) {
        this.goblin.setCarrier(player.getUUID());
        this.goblin.setYRot(player.getYRot());
        this.setMode(Mode.CATCH);
        this.goblin.setDeltaMovement(Vec3.ZERO);
    }

    /** The menu choice "take ur stuff back": her loot returns to the player and she is thrown away. */
    public void takeStuffBack(ServerPlayer player) {
        if (this.mode != Mode.CATCH_BJ_IDLE || !player.getUUID().equals(this.goblin.carrierId())) return;
        this.returnStolen(player);
        this.startThrow();
    }

    public void returnStolen(ServerPlayer player) {
        if (this.stolen.isEmpty()) return;
        ItemStack item = this.stolen.copy();
        if (!player.getInventory().add(item)) player.drop(item, false);
        this.setStolen(ItemStack.EMPTY);
    }

    public void startThrow() {
        if (this.mode != Mode.SHOULDER && this.mode != Mode.CATCH_BJ_IDLE && this.mode != Mode.PICK_UP) return;
        this.setMode(Mode.THROWING);
    }

    /** Handles the actions of the catch menu and the shoulder pad; true when it was one of hers. */
    public boolean handleAction(ServerPlayer player, String actionId) {
        switch (actionId) {
            case "take_stuff" -> {
                this.takeStuffBack(player);
                return true;
            }
            case "throw" -> {
                if (this.mode == Mode.SHOULDER && player.getUUID().equals(this.goblin.carrierId())) this.startThrow();
                return true;
            }
            case "use_her" -> {
                if (this.mode == Mode.CATCH_BJ_IDLE && player.getUUID().equals(this.goblin.carrierId())) this.goblin.performAction(player, "paizuri");
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    /** A scene is about to start: she steps off the shoulder and stands where the partner is, facing them. */
    public void beforeScene(ServerPlayer player, GirlActions.Action action) {
        this.goblin.setCarrier(null);
        if (this.mode == Mode.SHOULDER || this.mode == Mode.CATCH_BJ_IDLE || this.mode == Mode.PICK_UP) {
            this.goblin.setPos(player.getX(), player.getY(), player.getZ());
            this.goblin.setYRot(action.id().equals("nelson") ? player.getYRot() : player.getYRot() + 180.0F);
        }
        this.setMode(Mode.SCENE);
        this.goblin.noPhysics = false;
        this.goblin.setNoGravity(false);
    }

    /** A scene of hers ended: the queen's breeding is wrapped up, a paizuri takes her home or leaves her tamed. */
    public void onSceneEnded(GirlActions.@Nullable Action ended, @Nullable ServerPlayer partner) {
        if (this.mode != Mode.SCENE) return;
        this.setMode(Mode.NULL);
        if (ended != null && ended.id().equals("breeding")) {
            this.queen.finishBreeding(partner);
            return;
        }
        if (this.goblin.isTribeLeader()) {
            this.setMode(Mode.SIT);
            return;
        }
        this.setStolen(ItemStack.EMPTY);
        if (ended != null && ended.id().equals("paizuri") && !this.goblin.isTamed() && !this.goblin.isPlayerForm()) {
            // an untamed thief goes back to the lair
            if (this.goblin.level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.POOF, this.goblin.getX(), this.goblin.getY() + 0.5, this.goblin.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
            this.goblin.discard();
        }
    }

    // --- tick ----------------------------------------------------------------------------------

    public void tick(ServerLevel level) {
        if (!this.checkedStray) {
            this.checkedStray = true;
            // A guard that is loaded without a queen's scene around her (after a reload) is gone, like the original's gravity check.
            if (this.guardOf != null && !this.goblin.isTamed() && !this.goblin.isTribeLeader() && this.mode == Mode.NULL && !this.goblin.isPlayerForm()) {
                this.goblin.discard();
                return;
            }
        }
        this.queen.tick(level);
        Player owner = this.goblin.carrierPlayer();
        switch (this.mode) {
            case PICK_UP -> {
                if (!this.glue(owner)) return;
                if (--this.ticks <= 0) this.setMode(Mode.SHOULDER);
            }
            case SHOULDER -> {
                if (!this.glue(owner)) return;
                this.goblin.fallDistance = 0.0;
            }
            case CATCH -> {
                if (!this.glue(owner)) return;
                if (++this.ticks >= CATCH_TICKS) this.setMode(Mode.CATCH_BJ);
            }
            case CATCH_BJ -> {
                if (!this.glue(owner)) return;
                if (++this.ticks >= CATCH_BJ_TICKS) {
                    this.setMode(Mode.CATCH_BJ_IDLE);
                    if (owner instanceof ServerPlayer serverPlayer && serverPlayer.connection != null && serverPlayer.connection.hasChannel(OpenMenuPayload.TYPE)) {
                        PacketDistributor.sendToPlayer(serverPlayer, new OpenMenuPayload(this.goblin.getId()));
                    }
                }
            }
            case CATCH_BJ_IDLE -> this.glue(owner);
            case THROWING -> this.tickThrow(owner);
            case THROWN -> this.tickThrown(level);
            case STAND_UP -> {
                if (++this.ticks >= STAND_UP_TICKS) this.setMode(Mode.NULL);
            }
            case RUN -> this.tickRun(level);
            case VANISH -> {
                if (++this.ticks >= 20) {
                    level.sendParticles(ParticleTypes.POOF, this.goblin.getX(), this.goblin.getY() + 0.5, this.goblin.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
                    this.goblin.discard();
                }
            }
            case NULL -> this.tickGuard(level);
            default -> {
            }
        }
    }

    /** Sticks her to the owner (position and facing); releases her when the owner is gone or far away. */
    private boolean glue(@Nullable Player owner) {
        if (owner == null || owner.isRemoved() || this.goblin.distanceTo(owner) > 10.0F) {
            this.release();
            return false;
        }
        this.goblin.setPos(owner.getX(), owner.getY(), owner.getZ());
        this.goblin.setYRot(owner.getYRot());
        this.goblin.yBodyRot = owner.yBodyRot;
        this.goblin.setYHeadRot(owner.getYHeadRot());
        this.goblin.setDeltaMovement(Vec3.ZERO);
        return true;
    }

    private void release() {
        this.goblin.setCarrier(null);
        this.setMode(Mode.NULL);
    }

    // --- throwing ------------------------------------------------------------------------------

    private void tickThrow(@Nullable Player owner) {
        if (this.ticks < LAUNCH_TICK) {
            if (!this.glue(owner)) return;
        }
        this.ticks++;
        if (this.ticks == LAUNCH_TICK && owner != null) {
            float pitch = owner.getXRot();
            float yaw = owner.getYHeadRot();
            Vec3 eye = owner.position().add(0.0, owner.getEyeHeight(), 0.0);
            Vec3 start = eye.add(rotate(new Vec3(0.4, 0.0, 0.0), pitch, yaw));
            Vec3 velocity = rotate(new Vec3(0.0, 0.0, 1.5), pitch, yaw);
            this.goblin.noPhysics = false;
            this.goblin.setNoGravity(false);
            this.goblin.setPos(start);
            this.goblin.setDeltaMovement(velocity);
            this.goblin.setYRot(yaw);
            this.goblin.hurtMarked = true;
        }
        if (this.ticks >= LAUNCH_TICK) {
            this.goblin.noPhysics = false;
            this.goblin.setNoGravity(false);
        }
        if (this.ticks >= THROW_END_TICK) {
            this.goblin.setCarrier(null);
            this.setMode(Mode.THROWN);
        }
    }

    private void tickThrown(ServerLevel level) {
        if (this.goblin.onGround()) {
            if (++this.landTicks >= LAND_TICKS) this.setMode(Mode.STAND_UP);
            if (!this.goblin.isTamed() && !this.goblin.isPlayerForm() && this.landTicks >= 20) this.vanish(level);
        } else if (this.goblin.isInWater() && !this.goblin.isTamed() && !this.goblin.isPlayerForm()) {
            if (++this.fadeTicks >= 20) this.vanish(level);
        }
    }

    /** An untamed thief that was thrown away fades out. */
    private void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.POOF, this.goblin.getX(), this.goblin.getY() + 0.5, this.goblin.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
        this.goblin.discard();
    }

    /** The original's rotateVectorPitchYaw. */
    public static Vec3 rotate(Vec3 vec, float pitch, float yaw) {
        double p = Math.toRadians(pitch);
        double rx = vec.x;
        double ry = vec.y * Math.cos(p) - vec.z * Math.sin(p);
        double rz = vec.y * Math.sin(p) + vec.z * Math.cos(p);
        double y = Math.toRadians(yaw);
        double y90 = Math.toRadians(yaw + 90.0F);
        return new Vec3(-Math.sin(y90) * rx - Math.sin(y) * rz, ry, Math.cos(y90) * rx + Math.cos(y) * rz);
    }

    public static Vec3 rotateYaw(Vec3 vec, float yaw) {
        return rotate(vec, 0.0F, yaw);
    }

    // --- the thief ------------------------------------------------------------------------------

    private void tickRun(ServerLevel level) {
        if (++this.ticks >= RUN_TIMEOUT) {
            if (!this.stolen.isEmpty()) this.goblin.spawnAtLocation(level, this.stolen.copy());
            this.setStolen(ItemStack.EMPTY);
            this.vanish(level);
            return;
        }
        if (!this.goblin.onGround()) return;
        Player player = level.getNearestPlayer(this.goblin, 100.0);
        if (player == null) return;
        Vec3 away = this.goblin.position().subtract(player.position());
        double ax = Math.abs(away.x);
        double az = Math.abs(away.z);
        double total = ax + az;
        double wx = total == 0.0 ? 1.0 : ax / total;
        double wz = total == 0.0 ? 0.0 : az / total;
        for (double distance = 20.0; distance > 0.0; distance--) {
            Vec3 target = this.goblin.position().add((away.x > 0.0 ? 1 : -1) * wx * distance, 0.0, (away.z > 0.0 ? 1 : -1) * wz * distance);
            this.goblin.getNavigation().stop();
            if (this.goblin.getNavigation().moveTo(target.x, target.y, target.z, RUN_SPEED)) return;
        }
    }

    // --- standing guard (tamed, dropped goblins) ------------------------------------------------------

    private void tickGuard(ServerLevel level) {
        if (!this.goblin.isTamed() || this.goblin.isPlayerForm() || this.goblin.inScene() || this.goblin.carrierId() != null || this.goblin.isTribeLeader()) return;
        Player player = level.getNearestPlayer(this.goblin, 15.0);
        if (player != null && player.distanceTo(this.goblin) < 2.0F) {
            this.goblin.getNavigation().stop();
            this.goblin.getLookControl().setLookAt(player, 30.0F, 30.0F);
            return;
        }
        if (this.guardPost == null || this.goblin.distanceToSqr(Vec3.atCenterOf(this.guardPost)) > GUARD_RANGE * GUARD_RANGE || this.guardPostTicks > 100) {
            int dx = (this.goblin.getRandom().nextBoolean() ? 1 : -1) * this.goblin.getRandom().nextInt(5);
            int dz = (this.goblin.getRandom().nextBoolean() ? 1 : -1) * this.goblin.getRandom().nextInt(5);
            BlockPos here = this.goblin.blockPosition();
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, here.getX() + dx, here.getZ() + dz);
            this.guardPost = new BlockPos(here.getX() + dx, y, here.getZ() + dz);
            this.guardPostTicks = 0;
        }
        if (Math.sqrt(this.guardPost.distSqr(this.goblin.blockPosition())) > 2.0) {
            this.goblin.getNavigation().moveTo(this.guardPost.getX() + 0.5, this.guardPost.getY(), this.guardPost.getZ() + 0.5, 0.3);
        } else {
            this.guardPostTicks++;
        }
    }

    // --- queen's loot and persistence ---------------------------------------------------------------

    /** She died: what she stole drops. */
    public void onDeath(ServerLevel level) {
        if (!this.stolen.isEmpty()) {
            this.goblin.spawnAtLocation(level, this.stolen.copy());
            this.setStolen(ItemStack.EMPTY);
        }
    }

    public void save(ValueOutput output) {
        if (!this.stolen.isEmpty()) output.store("Stolen", ItemStack.CODEC, this.stolen);
        if (this.guardOf != null) output.store("GuardOf", net.minecraft.core.UUIDUtil.CODEC, this.guardOf);
        this.queen.save(output);
    }

    public void load(ValueInput input) {
        this.stolen = input.read("Stolen", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        this.guardOf = input.read("GuardOf", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        this.queen.load(input);
        if (this.goblin.isTribeLeader()) this.setMode(Mode.SIT);
    }
}
