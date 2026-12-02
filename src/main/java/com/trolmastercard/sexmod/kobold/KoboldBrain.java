package com.trolmastercard.sexmod.kobold;

import com.trolmastercard.sexmod.GirlEntity;
import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.registry.ModSounds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What a kobold of a tribe does when nobody is playing with her (the original's KoboldTribeState and KoboldMining): fights for
 * the tribe (the leader), follows her master, sleeps at night, and by day works the tasks her master gave the tribe, felling a
 * tree or digging a corridor, carrying the loot to the tribe's chests.
 */
public final class KoboldBrain {
    private static final int CHOP_TICKS = 14;
    private static final int ATTACK_CYCLE = 84;

    private final GirlEntity kobold;
    private @Nullable KoboldTask task;
    private int workTicks;
    private int attackTicks;
    private int greetCooldown;
    private int fullReminder;
    private boolean slept;

    public KoboldBrain(GirlEntity kobold) {
        this.kobold = kobold;
    }

    public @Nullable KoboldTask task() {
        return this.task;
    }

    public void tick(ServerLevel level) {
        if (this.kobold.inScene() || this.kobold.isPlayerForm() || !this.kobold.isAlive()) return;
        if (this.kobold.tickCount % 100 == 0 && this.kobold.getHealth() < this.kobold.getMaxHealth() && this.attackTicks == 0) {
            this.kobold.heal(2.0F);
            level.sendParticles(ParticleTypes.HEART, this.kobold.getX(), this.kobold.getY() + 0.8, this.kobold.getZ(), 1, 0.2, 0.2, 0.2, 0.0);
        }
        Tribe tribe = TribeManager.get(level).tribe(this.kobold.tribeId());
        if (tribe == null) return;
        if (this.greetCooldown > 0) this.greetCooldown--;
        if (this.tickCombat(level, tribe)) return;
        if (this.attackTicks > 0) this.endAttack();
        Player master = tribe.master == null ? null : level.getPlayerByUUID(tribe.master);
        if (tribe.resting) {
            this.releaseTask(tribe);
            this.tickRest(level, tribe);
            return;
        }
        if (this.slept) this.wake();
        if (this.tickTask(level, tribe)) return;
        if (master != null && tribe.follow) {
            this.followMaster(master);
            return;
        }
        if (master != null && this.greetCooldown == 0 && this.kobold.distanceToSqr(master) < 4.0 && !this.kobold.getNavigation().isInProgress()) {
            this.greet(level);
        }
        this.goHomeIfFar(level, tribe);
    }

    // --- master ------------------------------------------------------------------------------------

    private void greet(ServerLevel level) {
        this.greetCooldown = 300;
        this.kobold.say("kobold.dialogue.heymaster");
        this.kobold.playSound(ModSounds.pick("girls.kobold.heymaster", this.kobold.getRandom()), 1.0F, 1.0F);
    }

    private void followMaster(Player master) {
        double distance = Math.sqrt(this.kobold.distanceToSqr(master));
        if (distance > 15.0) {
            this.kobold.teleportTo(master.getX(), master.getY(), master.getZ());
            this.kobold.getNavigation().stop();
        } else if (distance > 3.0) {
            double speed = (master.isSprinting() ? 0.7 : 0.35) + Math.floor(distance / 5.0) * 0.3;
            if (this.kobold.getNavigation().isDone() || this.kobold.tickCount % 10 == 0) this.kobold.getNavigation().moveTo(master, 1.0 + speed);
        } else {
            this.kobold.getNavigation().stop();
        }
    }

    private void goHomeIfFar(ServerLevel level, Tribe tribe) {
        BlockPos home = tribe.home;
        if (home == null) return;
        double distance = Math.sqrt(this.kobold.distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5));
        if (distance > 40.0) {
            this.kobold.teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        } else if (distance > 12.0 && this.kobold.getNavigation().isDone()) {
            this.kobold.getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 1.0);
        }
    }

    // --- night ---------------------------------------------------------------------------------------

    private void tickRest(ServerLevel level, Tribe tribe) {
        BlockPos bed = this.bedFor(tribe);
        if (bed == null) {
            // No bed: she rests at home, and the tribe makes itself a fire there.
            if (tribe.home != null) {
                BlockPos fire = tribe.home.above();
                if (level.getBlockState(fire).isAir() && level.getBlockState(tribe.home).isSolidRender() && this.kobold.tickCount % 200 == 0) {
                    level.setBlockAndUpdate(fire, Main.INERT_FIRE.get().defaultBlockState());
                }
                this.goTowards(tribe.home, 3.0);
            }
            return;
        }
        if (this.kobold.distanceToSqr(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5) > 2.0 && !this.slept) {
            this.goTowards(bed, 1.5);
            return;
        }
        if (!this.slept) {
            this.slept = true;
            this.kobold.getNavigation().stop();
            this.kobold.teleportTo(bed.getX() + 0.5, bed.getY() + 0.6, bed.getZ() + 0.5);
            this.kobold.setActionClip("sleep");
        }
    }

    private @Nullable BlockPos bedFor(Tribe tribe) {
        List<BlockPos> beds = new ArrayList<>(tribe.beds);
        if (beds.isEmpty()) return null;
        int index = new ArrayList<>(tribe.members).indexOf(this.kobold.getUUID());
        if (index < 0) return null;
        int slot = index * 2;
        return slot < beds.size() ? beds.get(slot) : null;
    }

    private void wake() {
        this.slept = false;
        this.kobold.setActionClip("");
    }

    // --- tasks -----------------------------------------------------------------------------------------

    /** Returns true while she is busy with a task. */
    private boolean tickTask(ServerLevel level, Tribe tribe) {
        if (this.task != null && !tribe.tasks.contains(this.task)) this.releaseTask(tribe);
        if (this.task == null) {
            if (!tribe.hasBedsForAll() || this.kobold.tickCount % 40 != 0) return false;
            for (KoboldTask candidate : tribe.tasks) {
                if (candidate.hasRoom() && !candidate.workers.contains(this.kobold.getUUID())) {
                    this.task = candidate;
                    candidate.workers.add(this.kobold.getUUID());
                    this.workTicks = 0;
                    this.kobold.say(candidate.type == KoboldTask.Type.FALL_TREE ? "kobold.dialogue.fallTree" : "kobold.dialogue.mine");
                    if (candidate.blocks == null) candidate.blocks = plan(level, candidate);
                    break;
                }
            }
            if (this.task == null) return false;
        }
        KoboldTask current = this.task;
        if (current.blocks == null) current.blocks = plan(level, current);
        // her bag is full: off to the tribe's chests
        if (this.bagFull()) {
            this.deliver(level, tribe);
            return true;
        }
        // the next block of the order
        BlockPos target = this.nextBlock(level, current);
        if (target == null) {
            this.finish(level, tribe, current);
            return true;
        }
        double distance = Math.sqrt(this.kobold.distanceToSqr(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5));
        if (distance > 3.2) {
            this.kobold.setActionClip("");
            if (this.kobold.getNavigation().isDone() || this.kobold.tickCount % 20 == 0) {
                this.kobold.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
            }
            if (this.kobold.getNavigation().isDone() && distance > 8.0) {
                // stuck: she is carried to the spot (the original teleports the worker to the target)
                this.kobold.teleportTo(target.getX() + 0.5, target.getY() + 1.0, target.getZ() + 0.5);
            }
            return true;
        }
        this.kobold.getNavigation().stop();
        this.kobold.getLookControl().setLookAt(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
        if (!"fall_tree".equals(this.kobold.actionClip())) this.kobold.setActionClip("fall_tree");
        if (++this.workTicks >= CHOP_TICKS) {
            this.workTicks = 0;
            this.breakBlock(level, current, target);
        }
        return true;
    }

    private @Nullable BlockPos nextBlock(ServerLevel level, KoboldTask task) {
        while (task.index < task.blocks.size()) {
            BlockPos pos = task.blocks.get(task.index);
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !level.getFluidState(pos).isEmpty()) {
                task.index++;
                continue;
            }
            return pos;
        }
        return null;
    }

    private void breakBlock(ServerLevel level, KoboldTask task, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getDestroySpeed(level, pos) < 0.0F) {
            task.index++;
            return;
        }
        BlockEntity entity = level.getBlockEntity(pos);
        ItemStack tool = new ItemStack(task.type == KoboldTask.Type.FALL_TREE ? net.minecraft.world.item.Items.IRON_AXE : net.minecraft.world.item.Items.IRON_PICKAXE);
        List<ItemStack> drops = net.minecraft.world.level.block.Block.getDrops(state, level, pos, entity, this.kobold, tool);
        level.destroyBlock(pos, false, this.kobold);
        for (ItemStack drop : drops) {
            ItemStack rest = this.kobold.storage().addItem(drop);
            if (!rest.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, pos, rest);
        }
        task.index++;
    }

    private boolean bagFull() {
        Container bag = this.kobold.storage();
        for (int i = 0; i < bag.getContainerSize(); i++) {
            if (bag.getItem(i).isEmpty()) return false;
        }
        return true;
    }

    private void deliver(ServerLevel level, Tribe tribe) {
        BlockPos chest = nearest(tribe.chests, this.kobold.blockPosition());
        if (chest == null) {
            if (++this.fullReminder % 300 == 1 && tribe.master != null && level.getPlayerByUUID(tribe.master) instanceof Player master) {
                master.displayClientMessage(Component.translatable("msg.sexmod.kobold_bag_full", this.kobold.getDisplayName()).withStyle(tribe.chat()), true);
            }
            this.kobold.setActionClip("");
            return;
        }
        if (this.kobold.distanceToSqr(chest.getX() + 0.5, chest.getY() + 0.5, chest.getZ() + 0.5) > 6.0) {
            this.goTowards(chest, 2.0);
            return;
        }
        if (level.getBlockEntity(chest) instanceof Container container) {
            Container bag = this.kobold.storage();
            for (int i = 0; i < bag.getContainerSize(); i++) {
                ItemStack stack = bag.getItem(i);
                if (stack.isEmpty()) continue;
                ItemStack rest = insert(container, stack.copy());
                bag.setItem(i, rest);
            }
        }
    }

    private static ItemStack insert(Container container, ItemStack stack) {
        for (int i = 0; i < container.getContainerSize() && !stack.isEmpty(); i++) {
            ItemStack there = container.getItem(i);
            if (there.isEmpty()) {
                container.setItem(i, stack.copy());
                return ItemStack.EMPTY;
            }
            if (ItemStack.isSameItemSameComponents(there, stack) && there.getCount() < there.getMaxStackSize()) {
                int move = Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount());
                there.grow(move);
                stack.shrink(move);
            }
        }
        container.setChanged();
        return stack;
    }

    private static @Nullable BlockPos nearest(Set<BlockPos> positions, BlockPos from) {
        BlockPos best = null;
        double distance = Double.MAX_VALUE;
        for (BlockPos pos : positions) {
            double d = pos.distSqr(from);
            if (d < distance) {
                distance = d;
                best = pos;
            }
        }
        return best;
    }

    private void finish(ServerLevel level, Tribe tribe, KoboldTask finished) {
        this.kobold.setActionClip("");
        finished.workers.remove(this.kobold.getUUID());
        this.task = null;
        if (finished.workers.isEmpty() || finished.index >= finished.blocks.size()) {
            tribe.tasks.remove(finished);
            TribeManager.get(level).setDirty();
            if (tribe.tasks.isEmpty()) this.kobold.say("kobold.dialogue.somewhereElse");
        }
    }

    private void releaseTask(Tribe tribe) {
        if (this.task != null) {
            this.task.workers.remove(this.kobold.getUUID());
            this.task = null;
            this.kobold.setActionClip("");
        }
    }

    /** The blocks of an order: a tree's connected logs, bottom to top, or the corridor through the marked block. */
    public static List<BlockPos> plan(ServerLevel level, KoboldTask task) {
        List<BlockPos> blocks = new ArrayList<>();
        if (task.type == KoboldTask.Type.FALL_TREE) {
            Set<BlockPos> seen = new HashSet<>();
            Deque<BlockPos> queue = new ArrayDeque<>();
            queue.add(task.pos);
            seen.add(task.pos);
            while (!queue.isEmpty() && seen.size() < 256) {
                BlockPos at = queue.poll();
                blocks.add(at);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            BlockPos next = at.offset(dx, dy, dz);
                            if (seen.contains(next) || !level.getBlockState(next).is(BlockTags.LOGS)) continue;
                            seen.add(next);
                            queue.add(next);
                        }
                    }
                }
            }
            blocks.sort(java.util.Comparator.comparingInt(BlockPos::getY));
            return blocks;
        }
        Direction side = task.facing.getClockWise();
        for (int step = 0; step < 30; step++) {
            for (int lateral = -1; lateral <= 1; lateral++) {
                for (int up = 0; up < 2; up++) {
                    blocks.add(task.pos.relative(task.facing, step).relative(side, lateral).above(up));
                }
            }
        }
        return blocks;
    }

    // --- fighting ---------------------------------------------------------------------------------------

    /** Hurt members call the leader to arms; only the leader fights, the rest hold still. Returns true while it goes on. */
    private boolean tickCombat(ServerLevel level, Tribe tribe) {
        if (tribe.alertTicks <= 0) return false;
        if (!this.kobold.isTribeLeader()) {
            if (this.kobold.tickCount % 20 == 0) this.kobold.getNavigation().stop();
            return true;
        }
        LivingEntity enemy = null;
        double best = 30.0 * 30.0;
        for (java.util.UUID id : tribe.combatants) {
            if (level.getEntity(id) instanceof LivingEntity candidate && candidate.isAlive() && !(candidate instanceof Player player && player.isCreative())) {
                double d = this.kobold.distanceToSqr(candidate);
                if (d < best) {
                    best = d;
                    enemy = candidate;
                }
            }
        }
        if (enemy == null) {
            tribe.combatants.clear();
            tribe.alertTicks = 0;
            return false;
        }
        this.kobold.getLookControl().setLookAt(enemy);
        if (this.attackTicks == 0) {
            if (this.kobold.distanceToSqr(enemy) > 2.25) {
                this.kobold.getNavigation().moveTo(enemy, 1.7);
                return true;
            }
            this.attackTicks = 1;
            this.kobold.setActionClip("attack");
            this.kobold.getNavigation().stop();
        } else if (++this.attackTicks == 32) {
            if (this.kobold.distanceToSqr(enemy) < 9.0) enemy.hurtServer(level, level.damageSources().mobAttack(this.kobold), 5.0F);
        } else if (this.attackTicks >= ATTACK_CYCLE) {
            this.endAttack();
        }
        return true;
    }

    private void endAttack() {
        this.attackTicks = 0;
        this.kobold.setActionClip("");
    }

    // --- walking ---------------------------------------------------------------------------------------

    private void goTowards(BlockPos pos, double within) {
        Vec3 at = Vec3.atBottomCenterOf(pos);
        if (this.kobold.position().distanceToSqr(at) > within * within && (this.kobold.getNavigation().isDone() || this.kobold.tickCount % 20 == 0)) {
            this.kobold.getNavigation().moveTo(at.x, at.y, at.z, 1.0);
        }
    }
}
