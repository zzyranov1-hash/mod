package ru.slidy.citymod;

import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.WallSignBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.DoorHinge;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.util.DyeColor;

/**
 * Builds ready-made prefabs for the apartment/house keys.
 *
 * <p>The prefab is placed in front of the player and rotated so that its entrance always
 * faces the player. Local coordinates are centred on the building; local +Z is the front
 * (the entrance side) and local north is the back of the building.</p>
 */
final class PrefabSpawner {
    private PrefabSpawner() {
    }

    static boolean spawn(ServerWorld world, PlayerEntity user, boolean apartment) {
        Direction facing = user.getHorizontalFacing();
        Direction front = facing.getOpposite();
        int half = apartment ? 3 : 4;
        int distance = apartment ? 10 : 13;
        BlockPos center = user.getBlockPos().offset(facing, distance);
        int cx = center.getX();
        int cz = center.getZ();
        int baseY = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, cx, cz) - 1;
        if (baseY < world.getBottomY() + 8 || baseY > world.getTopY() - 22) {
            return false;
        }

        Frame frame = new Frame(world, cx, cz, baseY, front.getOffsetX(), front.getOffsetZ());

        // Prepare the site: clear the volume above and add a small foundation below.
        int clear = apartment ? 11 : 16;
        BlockState air = Blocks.AIR.getDefaultState();
        BlockState foundation = Blocks.STONE_BRICKS.getDefaultState();
        for (int ax = -half - 1; ax <= half + 1; ax++) {
            for (int az = -half - 1; az <= half + 1; az++) {
                for (int y = baseY + 1; y <= baseY + clear; y++) {
                    frame.set(ax, y, az, air);
                }
                for (int y = baseY - 4; y < baseY; y++) {
                    frame.set(ax, y, az, foundation);
                }
            }
        }

        if (apartment) {
            buildApartment(frame);
        } else {
            buildHouse(frame);
        }
        return true;
    }

    // ------------------------------------------------------------------
    // 7x7 one-room apartment
    // ------------------------------------------------------------------

    private static void buildApartment(Frame fr) {
        int fy = fr.baseY;
        int top = fy + 5;
        BlockState wall = Blocks.WHITE_CONCRETE.getDefaultState();
        BlockState frameBlock = Blocks.SMOOTH_QUARTZ.getDefaultState();
        BlockState floor = Blocks.SMOOTH_QUARTZ.getDefaultState();
        BlockState roof = Blocks.SMOOTH_STONE.getDefaultState();
        BlockState glass = Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState();

        for (int ax = -3; ax <= 3; ax++) {
            for (int az = -3; az <= 3; az++) {
                fr.set(ax, fy, az, floor);
                fr.set(ax, top, az, roof);
            }
        }
        for (int ax = -3; ax <= 3; ax++) {
            for (int az = -3; az <= 3; az++) {
                boolean border = Math.abs(ax) == 3 || Math.abs(az) == 3;
                if (!border) {
                    continue;
                }
                boolean corner = Math.abs(ax) == 3 && Math.abs(az) == 3;
                for (int ly = 1; ly <= 4; ly++) {
                    BlockState state = corner ? frameBlock : ((ly == 2 || ly == 3) ? glass : wall);
                    fr.set(ax, fy + ly, az, state);
                }
            }
        }
        // Parapet.
        for (int i = -3; i <= 3; i++) {
            fr.set(i, top + 1, -3, frameBlock);
            fr.set(i, top + 1, 3, frameBlock);
            fr.set(-3, top + 1, i, frameBlock);
            fr.set(3, top + 1, i, frameBlock);
        }
        // Above the door and behind the sign must be solid wall.
        fr.set(0, fy + 3, 3, frameBlock);
        fr.set(1, fy + 3, 3, frameBlock);

        // Door and sign.
        BlockState lower = lowerDoor(fr, Blocks.OAK_DOOR, Direction.NORTH);
        fr.set(0, fy + 1, 3, lower);
        fr.set(0, fy + 2, 3, lower.with(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        placeSign(fr, 1, fy + 3, 4, Direction.SOUTH, "КВАРТИРА");

        // Furniture.
        int f = fy + 1;
        BlockState bedFoot = Blocks.YELLOW_BED.getDefaultState()
                .with(BedBlock.FACING, fr.dir(Direction.NORTH))
                .with(BedBlock.PART, BedPart.FOOT)
                .with(BedBlock.OCCUPIED, false);
        fr.set(-2, f, -1, bedFoot);
        fr.set(-2, f, -2, bedFoot.with(BedBlock.PART, BedPart.HEAD));
        placeChest(fr, -1, f, -2, Direction.SOUTH, 10);
        fr.set(2, f, -2, Blocks.CRAFTING_TABLE.getDefaultState());
        fr.set(2, f, -1, Blocks.FURNACE.getDefaultState());
        fr.set(2, f, 0, Blocks.BARREL.getDefaultState());
        fr.set(0, f, 0, Blocks.SMITHING_TABLE.getDefaultState());
        fr.set(0, f, 1, Blocks.RED_CARPET.getDefaultState());
        fr.set(0, f, -1, Blocks.RED_CARPET.getDefaultState());
        fr.set(-2, f, 2, Blocks.POTTED_POPPY.getDefaultState());
        fr.set(0, top, 0, Blocks.SEA_LANTERN.getDefaultState());
        fr.set(0, top, 2, Blocks.SEA_LANTERN.getDefaultState());
    }

    // ------------------------------------------------------------------
    // 9x9 two-floor house
    // ------------------------------------------------------------------

    private static void buildHouse(Frame fr) {
        int fy0 = fr.baseY;
        int top = fy0 + 10;
        BlockState wall = Blocks.SPRUCE_PLANKS.getDefaultState();
        BlockState frameBlock = Blocks.STRIPPED_SPRUCE_LOG.getDefaultState();
        BlockState floor = Blocks.SPRUCE_PLANKS.getDefaultState();
        BlockState roof = Blocks.DARK_OAK_PLANKS.getDefaultState();
        BlockState glass = Blocks.GLASS.getDefaultState();

        for (int k = 0; k < 2; k++) {
            int fy = fy0 + k * 5;
            for (int ax = -4; ax <= 4; ax++) {
                for (int az = -4; az <= 4; az++) {
                    if (k == 1 && ax == -3 && az == -3) {
                        continue; // ladder shaft
                    }
                    fr.set(ax, fy, az, floor);
                }
            }
            for (int y = fy + 1; y <= fy + 4; y++) {
                int ly = y - fy;
                for (int ax = -4; ax <= 4; ax++) {
                    for (int az = -4; az <= 4; az++) {
                        boolean border = Math.abs(ax) == 4 || Math.abs(az) == 4;
                        if (!border) {
                            continue;
                        }
                        boolean corner = Math.abs(ax) == 4 && Math.abs(az) == 4;
                        BlockState state = corner ? frameBlock : ((ly == 2 || ly == 3) ? glass : wall);
                        fr.set(ax, y, az, state);
                    }
                }
            }
        }
        // Roof and parapet.
        for (int ax = -4; ax <= 4; ax++) {
            for (int az = -4; az <= 4; az++) {
                fr.set(ax, top, az, roof);
            }
        }
        for (int i = -4; i <= 4; i++) {
            fr.set(i, top + 1, -4, frameBlock);
            fr.set(i, top + 1, 4, frameBlock);
            fr.set(-4, top + 1, i, frameBlock);
            fr.set(4, top + 1, i, frameBlock);
        }
        // Brick chimney in the NE corner.
        for (int y = top + 1; y <= top + 3; y++) {
            fr.set(3, y, 3, Blocks.BRICKS.getDefaultState());
        }

        // Solid wall above the door and behind the sign.
        fr.set(0, fy0 + 3, 4, frameBlock);
        fr.set(1, fy0 + 3, 4, frameBlock);

        // Door and sign.
        BlockState lower = lowerDoor(fr, Blocks.OAK_DOOR, Direction.NORTH);
        fr.set(0, fy0 + 1, 4, lower);
        fr.set(0, fy0 + 2, 4, lower.with(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        placeSign(fr, 1, fy0 + 3, 5, Direction.SOUTH, "ДОМ");

        // Ladder from the first floor to the second.
        BlockState ladder = Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, fr.dir(Direction.SOUTH));
        for (int y = fy0 + 1; y <= fy0 + 9; y++) {
            fr.set(-3, y, -3, ladder);
        }

        // ---- ground floor ----
        int f0 = fy0 + 1;
        fr.set(3, f0, -3, Blocks.CRAFTING_TABLE.getDefaultState());
        fr.set(3, f0, -2, Blocks.FURNACE.getDefaultState());
        fr.set(3, f0, -1, Blocks.BARREL.getDefaultState());
        placeChest(fr, 2, f0, -3, Direction.SOUTH, 20);
        fr.set(0, f0, 0, Blocks.SMITHING_TABLE.getDefaultState());
        fr.set(0, f0, 1, Blocks.RED_CARPET.getDefaultState());
        fr.set(0, f0, -1, Blocks.RED_CARPET.getDefaultState());
        fr.set(-3, f0, 3, Blocks.POTTED_POPPY.getDefaultState());
        fr.set(0, fy0 + 5, 2, Blocks.SEA_LANTERN.getDefaultState());
        fr.set(0, fy0 + 5, -2, Blocks.SEA_LANTERN.getDefaultState());

        // ---- upper floor ----
        int f1 = fy0 + 6;
        BlockState bedFoot = Blocks.RED_BED.getDefaultState()
                .with(BedBlock.FACING, fr.dir(Direction.NORTH))
                .with(BedBlock.PART, BedPart.FOOT)
                .with(BedBlock.OCCUPIED, false);
        fr.set(3, f1, -2, bedFoot);
        fr.set(3, f1, -3, bedFoot.with(BedBlock.PART, BedPart.HEAD));
        fr.set(2, f1, -3, Blocks.BOOKSHELF.getDefaultState());
        fr.set(1, f1, -3, Blocks.BOOKSHELF.getDefaultState());
        placeChest(fr, 0, f1, -3, Direction.SOUTH, 35);
        fr.set(3, f1, 3, Blocks.JUKEBOX.getDefaultState());
        fr.set(0, f1, 0, Blocks.SMITHING_TABLE.getDefaultState());
        fr.set(0, f1, 1, Blocks.WHITE_CARPET.getDefaultState());
        fr.set(0, f1, -1, Blocks.WHITE_CARPET.getDefaultState());
        fr.set(-3, f1, 3, Blocks.POTTED_POPPY.getDefaultState());
        fr.set(0, top, 0, Blocks.SEA_LANTERN.getDefaultState());
        fr.set(0, top, -2, Blocks.SEA_LANTERN.getDefaultState());
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static BlockState lowerDoor(Frame fr, Block door, Direction localFacing) {
        return door.getDefaultState()
                .with(DoorBlock.FACING, fr.dir(localFacing))
                .with(DoorBlock.HALF, DoubleBlockHalf.LOWER)
                .with(DoorBlock.HINGE, DoorHinge.LEFT)
                .with(DoorBlock.OPEN, false)
                .with(DoorBlock.POWERED, false);
    }

    private static void placeChest(Frame fr, int ax, int y, int az, Direction localFacing, int coins) {
        fr.setSolid(ax, y, az, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, fr.dir(localFacing)));
        BlockPos pos = new BlockPos(fr.wx(ax, az), y, fr.wz(ax, az));
        if (fr.world.getBlockEntity(pos) instanceof Inventory inventory) {
            inventory.setStack(0, new ItemStack(Items.BREAD, 2));
            inventory.setStack(1, new ItemStack(Items.APPLE, 2));
            inventory.setStack(2, new ItemStack(CityMod.COIN, Math.min(64, coins)));
            inventory.markDirty();
        }
    }

    private static void placeSign(Frame fr, int ax, int y, int az, Direction localFacing, String text) {
        fr.setSolid(ax, y, az, Blocks.OAK_WALL_SIGN.getDefaultState().with(WallSignBlock.FACING, fr.dir(localFacing)));
        BlockPos pos = new BlockPos(fr.wx(ax, az), y, fr.wz(ax, az));
        if (fr.world.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            Text[] lines = new Text[]{Text.literal(text), Text.literal(""), Text.literal(""), Text.literal("")};
            sign.setText(new SignText(lines, lines, DyeColor.BLACK, false), true);
            sign.markDirty();
        }
    }

    /**
     * Local-to-world transform. Local +Z points toward the player (the front of the building),
     * local +X is the "east" side of the rotated building.
     */
    static final class Frame {
        final ServerWorld world;
        final int cx;
        final int cz;
        final int baseY;
        final int dx;
        final int dz;

        Frame(ServerWorld world, int cx, int cz, int baseY, int dx, int dz) {
            this.world = world;
            this.cx = cx;
            this.cz = cz;
            this.baseY = baseY;
            this.dx = dx;
            this.dz = dz;
        }

        int wx(int ax, int az) {
            return cx + ax * dz + az * dx;
        }

        int wz(int ax, int az) {
            return cz - ax * dx + az * dz;
        }

        Direction dir(Direction local) {
            int ex = local.getOffsetX();
            int ez = local.getOffsetZ();
            int worldX = ex * dz + ez * dx;
            int worldZ = -ex * dx + ez * dz;
            Direction result = Direction.fromVector(worldX, 0, worldZ);
            return result == null ? local : result;
        }

        void set(int ax, int y, int az, BlockState state) {
            world.setBlockState(new BlockPos(wx(ax, az), y, wz(ax, az)), state, Block.NOTIFY_LISTENERS);
        }

        void setSolid(int ax, int y, int az, BlockState state) {
            world.setBlockState(new BlockPos(wx(ax, az), y, wz(ax, az)), state, Block.NOTIFY_ALL);
        }
    }
}
