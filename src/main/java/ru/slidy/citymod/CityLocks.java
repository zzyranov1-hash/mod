package ru.slidy.citymod;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Opens vanilla iron doors when the correct code is entered and closes them again
 * after a few seconds.
 */
public final class CityLocks {
    private static final List<CloseTask> TASKS = new ArrayList<>();

    private CityLocks() {
    }

    private record CloseTask(ServerWorld world, BlockPos lower, long closeAt, int retries) {
    }

    public static void clear() {
        TASKS.clear();
    }

    /**
     * Finds an iron door placed next to the keypad and returns the position of its lower half.
     */
    public static BlockPos findDoorNear(ServerWorld world, BlockPos keypadPos) {
        for (Direction dir : Direction.Type.HORIZONTAL) {
            BlockPos neighbor = keypadPos.offset(dir);
            BlockState state = world.getBlockState(neighbor);
            if (state.isOf(Blocks.IRON_DOOR)) {
                if (state.get(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                    return neighbor;
                }
                if (state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
                    return neighbor.down();
                }
            }
        }
        return null;
    }

    public static void open(ServerWorld world, BlockPos lower, int ticks) {
        BlockState lowerState = world.getBlockState(lower);
        if (!lowerState.isOf(Blocks.IRON_DOOR) || lowerState.get(DoorBlock.HALF) != DoubleBlockHalf.LOWER) {
            return;
        }
        BlockPos upper = lower.up();
        BlockState upperState = world.getBlockState(upper);
        if (!upperState.isOf(Blocks.IRON_DOOR)) {
            return;
        }
        // Flag 2: send the change to clients without triggering neighbour/redstone updates.
        world.setBlockState(lower, lowerState.with(DoorBlock.OPEN, true), 2);
        world.setBlockState(upper, upperState.with(DoorBlock.OPEN, true), 2);
        TASKS.add(new CloseTask(world, lower, world.getTime() + ticks, 0));
    }

    public static void tick(MinecraftServer server) {
        if (TASKS.isEmpty()) {
            return;
        }
        List<CloseTask> postponed = new ArrayList<>();
        Iterator<CloseTask> iterator = TASKS.iterator();
        while (iterator.hasNext()) {
            CloseTask task = iterator.next();
            if (task.world().getTime() < task.closeAt()) {
                continue;
            }
            iterator.remove();
            if (playerNear(task.world(), task.lower())) {
                if (task.retries() < 5) {
                    postponed.add(new CloseTask(task.world(), task.lower(), task.world().getTime() + 20, task.retries() + 1));
                }
                continue;
            }
            close(task.world(), task.lower());
        }
        TASKS.addAll(postponed);
    }

    private static boolean playerNear(ServerWorld world, BlockPos lower) {
        for (ServerPlayerEntity player : world.getPlayers()) {
            BlockPos pos = player.getBlockPos();
            if (Math.abs(pos.getX() - lower.getX()) <= 1
                    && Math.abs(pos.getZ() - lower.getZ()) <= 1
                    && pos.getY() >= lower.getY()
                    && pos.getY() <= lower.getY() + 1) {
                return true;
            }
        }
        return false;
    }

    private static void close(ServerWorld world, BlockPos lower) {
        BlockState lowerState = world.getBlockState(lower);
        if (!lowerState.isOf(Blocks.IRON_DOOR) || lowerState.get(DoorBlock.HALF) != DoubleBlockHalf.LOWER) {
            return;
        }
        BlockPos upper = lower.up();
        BlockState upperState = world.getBlockState(upper);
        world.setBlockState(lower, lowerState.with(DoorBlock.OPEN, false), 2);
        if (upperState.isOf(Blocks.IRON_DOOR)) {
            world.setBlockState(upper, upperState.with(DoorBlock.OPEN, false), 2);
        }
    }
}
