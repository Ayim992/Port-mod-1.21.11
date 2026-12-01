package com.trolmastercard.sexmod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Bed search and bed-side placement for the "beddable" girls (Jenny, Bia, Luna). The four stand positions and
 * yaws are the original's: she stands on one open side of a bed block and faces it.
 */
public final class GirlBeds {
    /** Stand offset from the bed block's corner, per side (north, south, west, east). */
    private static final double[][] STAND = {{0.5, -0.5}, {0.5, 1.5}, {-0.5, 0.5}, {1.5, 0.5}};
    private static final int[][] OPEN = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
    private static final int[] YAWS = {0, 180, -90, 90};

    public enum Rule {
        NONE,
        /** Any free side of the bed. */
        ANY,
        /** Only an end of the bed, where the block on the opposite side is also bed (Bia). */
        END
    }

    public record Spot(BlockPos bed, Vec3 stand, int yaw) {}

    private GirlBeds() {}

    /** Beds within the original's search radius (22 blocks, +-3 high), nearest first. */
    public static List<BlockPos> bedsNear(Level level, BlockPos origin) {
        List<BlockPos> beds = new ArrayList<>();
        for (int dx = -22; dx <= 22; dx++) {
            for (int dz = -22; dz <= 22; dz++) {
                for (int dy = -3; dy <= 3; dy++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (level.getBlockState(pos).is(BlockTags.BEDS)) beds.add(pos);
                }
            }
        }
        beds.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
        return beds;
    }

    /** Result of a search: a spot, or the reason there is none. */
    public record Result(@Nullable Spot spot, boolean bedSeen) {}

    public static Result find(Level level, BlockPos girlPos, Rule rule) {
        List<BlockPos> beds = bedsNear(level, girlPos);
        for (BlockPos bed : beds) {
            Spot spot = spotFor(level, girlPos, bed, rule);
            if (spot != null) return new Result(spot, true);
        }
        return new Result(null, !beds.isEmpty());
    }

    private static @Nullable Spot spotFor(Level level, BlockPos girlPos, BlockPos bed, Rule rule) {
        Spot best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int side = 0; side < 4; side++) {
            BlockPos stand = bed.offset(OPEN[side][0], 0, OPEN[side][1]);
            if (!level.getBlockState(stand).isAir() || !level.getBlockState(stand.above()).isAir()) continue;
            if (!level.getBlockState(stand.below()).isFaceSturdy(level, stand.below(), Direction.UP)) continue;
            if (rule == Rule.END && !level.getBlockState(bed.offset(-OPEN[side][0], 0, -OPEN[side][1])).is(BlockTags.BEDS)) continue;
            Vec3 position = new Vec3(bed.getX() + STAND[side][0], bed.getY(), bed.getZ() + STAND[side][1]);
            double distance = girlPos.distToCenterSqr(position);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = new Spot(bed, position, YAWS[side]);
            }
        }
        return best;
    }
}
