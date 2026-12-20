package ru.slidy.citymod;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

/**
 * Handles the one-time city generation when a world is started.
 *
 * <p>The "city already exists" flag is a set of {@code citymod:code_lock} marker blocks
 * hidden in the city structure (under the fountain pedestal and in the plinth under the
 * four corner plots). That block never generates naturally, so the check has no false
 * positives and needs no extra save data.</p>
 */
public final class CityGenerator {
    /** The city is built north of the world spawn. */
    private static final int SOUTH_OFFSET = 54;

    private static CityBuild current;

    private CityGenerator() {
    }

    public static void onServerStarted(MinecraftServer server) {
        current = null;
        CityLocks.clear();

        ServerWorld world = server.getOverworld();
        BlockPos spawn = world.getSpawnPos();
        int centerX = spawn.getX();
        int centerZ = spawn.getZ() - SOUTH_OFFSET;

        if (cityExists(world, centerX, centerZ)) {
            CityMod.LOGGER.info("Slidy City already exists in this world, skipping generation");
            return;
        }

        int topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
        int baseY = topY - 1;
        int originX = centerX - CityBuild.SIZE / 2;
        int originZ = centerZ - CityBuild.SIZE / 2;

        CityMod.LOGGER.info("Slidy City generation started: origin=({}, {}), baseY={}", originX, originZ, baseY);
        current = new CityBuild(world, originX, originZ, baseY);
        current.queue();
    }

    public static void tick(MinecraftServer server) {
        CityBuild build = current;
        if (build == null) {
            return;
        }
        long deadline = System.nanoTime() + 30_000_000L;
        while (true) {
            Runnable task = build.tasks.poll();
            if (task == null) {
                break;
            }
            task.run();
            if (System.nanoTime() >= deadline) {
                break;
            }
        }
        if (build.tasks.isEmpty()) {
            current = null;
            CityMod.LOGGER.info("Slidy City is ready");
            server.getPlayerManager().broadcast(Text.translatable("message.citymod.city_ready"), false);
        }
    }

    private static boolean cityExists(ServerWorld world, int centerX, int centerZ) {
        int baseY = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, centerX, centerZ) - 1;

        // Marker under the fountain pedestal in the centre.
        if (hasMarker(world, centerX, centerZ, baseY - 12, baseY + 12)) {
            return true;
        }

        // Four markers in the plinth under the corner plots.
        int originX = centerX - CityBuild.SIZE / 2;
        int originZ = centerZ - CityBuild.SIZE / 2;
        int a = CityBuild.ROAD - 1;
        int b = CityBuild.GRID * CityBuild.CELL - 1;
        int[] lx = {a, b, a, b};
        int[] lz = {a, a, b, b};
        for (int i = 0; i < 4; i++) {
            if (hasMarker(world, originX + lx[i], originZ + lz[i], baseY - 25, baseY + 12)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasMarker(ServerWorld world, int x, int z, int minY, int maxY) {
        BlockPos.Mutable pos = new BlockPos.Mutable(x, minY, z);
        for (int y = minY; y <= maxY; y++) {
            pos.setY(y);
            if (world.getBlockState(pos).isOf(CityMod.CODE_LOCK)) {
                return true;
            }
        }
        return false;
    }
}
