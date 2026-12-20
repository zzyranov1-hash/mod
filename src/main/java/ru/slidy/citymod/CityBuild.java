package ru.slidy.citymod;

import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.WallSignBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.DoorHinge;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/**
 * Builds the whole city as a queue of small tasks, so the server does not freeze for long.
 *
 * <p>Layout: a 5x5 grid of 14x14 plots separated by 5 block wide streets (100x100 blocks total).
 * Districts are rings around the central plaza:</p>
 * <ul>
 *     <li>centre — plaza with fountain, trees and lamps;</li>
 *     <li>ring 1 — business class: 8 glass towers, 6 floors, one large apartment per floor;</li>
 *     <li>ring 2 (sides) — middle class: 7 brick buildings, 4 floors, two apartments per floor,
 *     plus 2 parks and 3 themed shops with NPCs (weaponsmith, key maker, buyer);</li>
 *     <li>ring 2 (corners) — economy class: 4 corner plots with two small 2-floor houses each
 *     (8 houses, one studio apartment per floor).</li>
 * </ul>
 */
final class CityBuild {
    static final int GRID = 5;
    static final int PLOT = 14;
    static final int ROAD = 5;
    static final int CELL = PLOT + ROAD;
    static final int SIZE = GRID * PLOT + (GRID + 1) * ROAD; // 100
    static final int FLOOR_H = 5;

    private static final int CLEAR_TOP = 42;
    private static final int GROUND_STEP = 8;

    private enum Tier {ECONOMY, MIDDLE, BUSINESS}

    private static final class Style {
        final BlockState wall;
        final BlockState frame;
        final BlockState floor;
        final BlockState inner;
        final BlockState roof;
        final BlockState window;
        final Block door;

        Style(BlockState wall, BlockState frame, BlockState floor, BlockState inner,
              BlockState roof, BlockState window, Block door) {
            this.wall = wall;
            this.frame = frame;
            this.floor = floor;
            this.inner = inner;
            this.roof = roof;
            this.window = window;
            this.door = door;
        }
    }

    private static final Style STYLE_ECONOMY = new Style(
            Blocks.OAK_PLANKS.getDefaultState(),
            Blocks.STRIPPED_OAK_LOG.getDefaultState(),
            Blocks.OAK_PLANKS.getDefaultState(),
            Blocks.SPRUCE_PLANKS.getDefaultState(),
            Blocks.OAK_PLANKS.getDefaultState(),
            Blocks.GLASS.getDefaultState(),
            Blocks.OAK_DOOR);

    private static final Style STYLE_MIDDLE = new Style(
            Blocks.BRICKS.getDefaultState(),
            Blocks.STONE_BRICKS.getDefaultState(),
            Blocks.SPRUCE_PLANKS.getDefaultState(),
            Blocks.LIGHT_GRAY_CONCRETE.getDefaultState(),
            Blocks.STONE_BRICKS.getDefaultState(),
            Blocks.GLASS.getDefaultState(),
            Blocks.SPRUCE_DOOR);

    private static final Style STYLE_BUSINESS = new Style(
            Blocks.WHITE_CONCRETE.getDefaultState(),
            Blocks.SMOOTH_QUARTZ.getDefaultState(),
            Blocks.SMOOTH_QUARTZ.getDefaultState(),
            Blocks.WHITE_CONCRETE.getDefaultState(),
            Blocks.SMOOTH_STONE.getDefaultState(),
            Blocks.LIGHT_BLUE_STAINED_GLASS.getDefaultState(),
            Blocks.DARK_OAK_DOOR);

    private static final Style STYLE_FORGE = new Style(
            Blocks.DEEPSLATE_BRICKS.getDefaultState(),
            Blocks.DARK_OAK_LOG.getDefaultState(),
            Blocks.POLISHED_ANDESITE.getDefaultState(),
            Blocks.STONE_BRICKS.getDefaultState(),
            Blocks.DEEPSLATE_TILES.getDefaultState(),
            Blocks.GRAY_STAINED_GLASS.getDefaultState(),
            Blocks.OAK_DOOR);

    private static final Style STYLE_KEYSHOP = new Style(
            Blocks.SPRUCE_PLANKS.getDefaultState(),
            Blocks.STRIPPED_SPRUCE_LOG.getDefaultState(),
            Blocks.SPRUCE_PLANKS.getDefaultState(),
            Blocks.OAK_PLANKS.getDefaultState(),
            Blocks.CUT_COPPER.getDefaultState(),
            Blocks.GLASS.getDefaultState(),
            Blocks.OAK_DOOR);

    private static final Style STYLE_BUYER = new Style(
            Blocks.OAK_PLANKS.getDefaultState(),
            Blocks.STRIPPED_OAK_LOG.getDefaultState(),
            Blocks.OAK_PLANKS.getDefaultState(),
            Blocks.OAK_PLANKS.getDefaultState(),
            Blocks.SPRUCE_PLANKS.getDefaultState(),
            Blocks.GLASS.getDefaultState(),
            Blocks.OAK_DOOR);

    private static final BlockState AIR = Blocks.AIR.getDefaultState();
    private static final BlockState STONE = Blocks.STONE.getDefaultState();
    private static final BlockState ASPHALT = Blocks.GRAY_CONCRETE.getDefaultState();
    private static final BlockState MARKING = Blocks.WHITE_CONCRETE.getDefaultState();
    private static final BlockState SIDEWALK = Blocks.SMOOTH_STONE.getDefaultState();
    private static final BlockState GRASS = Blocks.GRASS_BLOCK.getDefaultState();
    private static final BlockState PLAZA_A = Blocks.POLISHED_ANDESITE.getDefaultState();
    private static final BlockState PLAZA_B = Blocks.STONE_BRICKS.getDefaultState();
    private static final BlockState SEA_LANTERN = Blocks.SEA_LANTERN.getDefaultState();
    private static final BlockState LANTERN = Blocks.LANTERN.getDefaultState();
    private static final BlockState WATER = Blocks.WATER.getDefaultState();
    private static final BlockState LEAVES = Blocks.OAK_LEAVES.getDefaultState().with(LeavesBlock.PERSISTENT, true);
    private static final BlockState OAK_LOG = Blocks.OAK_LOG.getDefaultState();

    final ServerWorld world;
    final int ox;
    final int oz;
    final int baseY;
    final Deque<Runnable> tasks = new ArrayDeque<>();

    private final Random rng = new Random(0x5C17E5EEDL);
    private int apartmentCounter = 1;

    CityBuild(ServerWorld world, int ox, int oz, int baseY) {
        this.world = world;
        this.ox = ox;
        this.oz = oz;
        this.baseY = baseY;
    }

    // ------------------------------------------------------------------
    // Task queue
    // ------------------------------------------------------------------

    void queue() {
        // 1. Level the ground, lay the plinth, roads, sidewalks and plot surfaces.
        for (int sx = 0; sx < SIZE; sx += GROUND_STEP) {
            for (int sz = 0; sz < SIZE; sz += GROUND_STEP) {
                final int fx = sx;
                final int fz = sz;
                tasks.add(() -> buildGroundSlice(fx, fz));
            }
        }

        // 2. Central plaza.
        tasks.add(this::buildPlaza);

        // 3. Buildings: ring by ring, starting from the centre.
        for (int ring = 1; ring <= 2; ring++) {
            for (int i = 0; i < GRID; i++) {
                for (int j = 0; j < GRID; j++) {
                    if (ringOf(i, j) != ring) {
                        continue;
                    }
                    final int fi = i;
                    final int fj = j;
                    boolean corner = (i == 0 || i == GRID - 1) && (j == 0 || j == GRID - 1);
                    if (isPark(i, j)) {
                        tasks.add(() -> buildPark(fi, fj));
                    } else if (ring == 1) {
                        tasks.add(() -> buildBusinessTower(fi, fj));
                    } else if (corner) {
                        tasks.add(() -> buildEconomyBlock(fi, fj));
                    } else {
                        ShopType shop = shopAt(i, j);
                        if (shop != null) {
                            tasks.add(() -> buildShop(fi, fj, shop));
                        } else {
                            tasks.add(() -> buildMiddleTower(fi, fj));
                        }
                    }
                }
            }
        }

        // 4. Street lamps at the intersection corners.
        tasks.add(this::buildStreetLamps);

        // 5. Final markers (code_lock blocks hidden in the fountain pedestal and in the plinth).
        tasks.add(this::placeCityMarker);
    }

    private static int ringOf(int i, int j) {
        return Math.max(Math.abs(i - GRID / 2), Math.abs(j - GRID / 2));
    }

    private static boolean isPark(int i, int j) {
        return i == GRID / 2 && (j == 0 || j == GRID - 1);
    }

    private int plotX(int i) {
        return ox + ROAD + i * CELL;
    }

    private int plotZ(int j) {
        return oz + ROAD + j * CELL;
    }

    // ------------------------------------------------------------------
    // Ground, roads, surfaces
    // ------------------------------------------------------------------

    private void buildGroundSlice(int sx, int sz) {
        int maxX = Math.min(sx + GROUND_STEP, SIZE);
        int maxZ = Math.min(sz + GROUND_STEP, SIZE);
        for (int lx = sx; lx < maxX; lx++) {
            int ax = ox + lx;
            for (int lz = sz; lz < maxZ; lz++) {
                int az = oz + lz;
                for (int y = baseY + 1; y <= baseY + CLEAR_TOP; y++) {
                    set(ax, y, az, AIR);
                }
                for (int y = baseY - 6; y < baseY; y++) {
                    set(ax, y, az, STONE);
                }
                set(ax, baseY, az, surfaceAt(lx, lz));
            }
        }
    }

    private BlockState surfaceAt(int lx, int lz) {
        int rx = lx % CELL;
        int rz = lz % CELL;
        boolean xRoad = rx < ROAD;
        boolean zRoad = rz < ROAD;
        if (xRoad && zRoad) {
            boolean xEdge = rx == 0 || rx == ROAD - 1;
            boolean zEdge = rz == 0 || rz == ROAD - 1;
            return xEdge && zEdge ? SIDEWALK : ASPHALT;
        }
        if (xRoad) {
            return roadSurface(rx, lz);
        }
        if (zRoad) {
            return roadSurface(rz, lx);
        }
        int pi = lx / CELL;
        int pj = lz / CELL;
        if (pi == GRID / 2 && pj == GRID / 2) {
            return (((lx / 2) + (lz / 2)) & 1) == 0 ? PLAZA_A : PLAZA_B;
        }
        return GRASS;
    }

    private BlockState roadSurface(int t, int u) {
        if (t == 0 || t == ROAD - 1) {
            return SIDEWALK;
        }
        // Zebra crossing in front of the middle of every plot.
        if (u % CELL == 11) {
            return MARKING;
        }
        // Dashed centre line.
        if (t == ROAD / 2 && u % 6 < 3) {
            return MARKING;
        }
        return ASPHALT;
    }

    // ------------------------------------------------------------------
    // Building shell
    // ------------------------------------------------------------------

    private void buildShell(int x0, int z0, int w, int d, Style st, int floors, int[][] shafts, boolean modern) {
        int x1 = x0 + w - 1;
        int z1 = z0 + d - 1;
        for (int k = 0; k < floors; k++) {
            int fy = baseY + k * FLOOR_H;
            // Floor slab (for upper floors leave holes for the ladder shaft).
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    if (k > 0 && isShaft(shafts, x - x0, z - z0)) {
                        continue;
                    }
                    set(x, fy, z, st.floor);
                }
            }
            // Perimeter walls with windows and corner pillars.
            for (int y = fy + 1; y < fy + FLOOR_H; y++) {
                int ly = y - fy;
                for (int x = x0; x <= x1; x++) {
                    wallBlock(x, y, z0, x - x0, 0, w, d, ly, st, modern);
                    wallBlock(x, y, z1, x - x0, d - 1, w, d, ly, st, modern);
                }
                for (int z = z0 + 1; z < z1; z++) {
                    wallBlock(x0, y, z, 0, z - z0, w, d, ly, st, modern);
                    wallBlock(x1, y, z, w - 1, z - z0, w, d, ly, st, modern);
                }
            }
        }
        // Roof and parapet.
        int topY = baseY + floors * FLOOR_H;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                set(x, topY, z, st.roof);
            }
        }
        for (int x = x0; x <= x1; x++) {
            set(x, topY + 1, z0, st.frame);
            set(x, topY + 1, z1, st.frame);
        }
        for (int z = z0 + 1; z < z1; z++) {
            set(x0, topY + 1, z, st.frame);
            set(x1, topY + 1, z, st.frame);
        }
    }

    private static boolean isShaft(int[][] shafts, int lx, int lz) {
        for (int[] shaft : shafts) {
            if (shaft[0] == lx && shaft[1] == lz) {
                return true;
            }
        }
        return false;
    }

    private void wallBlock(int x, int y, int z, int lx, int lz, int w, int d, int ly, Style st, boolean modern) {
        boolean corner = (lx == 0 || lx == w - 1) && (lz == 0 || lz == d - 1);
        if (corner) {
            set(x, y, z, st.frame);
            return;
        }
        boolean alongX = lz == 0 || lz == d - 1;
        int idx = alongX ? lx : lz;
        boolean windowRow = ly == 2 || ly == 3 || (modern && ly == 1);
        boolean windowCol = modern ? idx % 3 != 0 : (idx % 4 == 1 || idx % 4 == 2);
        if (windowRow && windowCol) {
            set(x, y, z, st.window);
        } else {
            set(x, y, z, st.wall);
        }
    }

    // ------------------------------------------------------------------
    // Middle class building: 14x14, 4 floors, 2 apartments per floor
    // ------------------------------------------------------------------

    private void buildMiddleTower(int i, int j) {
        int x0 = plotX(i);
        int z0 = plotZ(j);
        int floors = 4;
        Style st = STYLE_MIDDLE;
        int[][] shafts = {{6, 1}, {7, 1}};
        buildShell(x0, z0, 14, 14, st, floors, shafts, false);
        int topY = baseY + floors * FLOOR_H;

        BlockState ladder = Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.SOUTH);
        for (int y = baseY + 1; y < topY; y++) {
            set(x0 + 6, y, z0 + 1, ladder);
            set(x0 + 7, y, z0 + 1, ladder);
        }
        placeVanillaDoor(x0 + 6, baseY + 1, z0 + 13, Direction.NORTH, st.door);

        for (int k = 0; k < floors; k++) {
            int fy = baseY + k * FLOOR_H;
            // Corridor walls at local x = 5 and x = 8 (corridor is x = 6..7).
            for (int z = z0 + 1; z <= z0 + 12; z++) {
                for (int y = fy + 1; y <= fy + 4; y++) {
                    set(x0 + 5, y, z, st.inner);
                    set(x0 + 8, y, z, st.inner);
                }
            }
            // Corridor light in the ceiling of this floor.
            set(x0 + 6, fy + FLOOR_H, z0 + 6, SEA_LANTERN);

            // West apartment (interior x0+1..x0+4), door in the wall x0+5.
            placeApartment(x0 + 5, fy, z0 + 11, Direction.WEST,
                    x0 + 6, z0 + 10, Direction.EAST,
                    x0 + 1, z0 + 1, 4, 12, false, Tier.MIDDLE, st);
            // East apartment (interior x0+9..x0+12), door in the wall x0+8.
            placeApartment(x0 + 8, fy, z0 + 11, Direction.EAST,
                    x0 + 7, z0 + 10, Direction.WEST,
                    x0 + 9, z0 + 1, 4, 12, true, Tier.MIDDLE, st);
        }
    }

    // ------------------------------------------------------------------
    // Business class tower: 14x14, 6 floors, one large apartment per floor
    // ------------------------------------------------------------------

    private void buildBusinessTower(int i, int j) {
        int x0 = plotX(i);
        int z0 = plotZ(j);
        int floors = 6;
        Style st = STYLE_BUSINESS;
        int[][] shafts = {{1, 1}, {2, 1}};
        buildShell(x0, z0, 14, 14, st, floors, shafts, true);
        int topY = baseY + floors * FLOOR_H;

        BlockState ladder = Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.SOUTH);
        for (int y = baseY + 1; y < topY; y++) {
            set(x0 + 1, y, z0 + 1, ladder);
            set(x0 + 2, y, z0 + 1, ladder);
        }
        placeVanillaDoor(x0 + 1, baseY + 1, z0 + 13, Direction.NORTH, st.door);

        // Roof spire.
        for (int y = topY + 1; y <= topY + 5; y++) {
            set(x0 + 7, y, z0 + 7, st.frame);
        }
        set(x0 + 7, topY + 6, z0 + 7, SEA_LANTERN);

        for (int k = 0; k < floors; k++) {
            int fy = baseY + k * FLOOR_H;
            // Corridor wall at local x = 3 (corridor is x = 1..2).
            for (int z = z0 + 1; z <= z0 + 12; z++) {
                for (int y = fy + 1; y <= fy + 4; y++) {
                    set(x0 + 3, y, z, st.inner);
                }
            }
            set(x0 + 1, fy + FLOOR_H, z0 + 6, SEA_LANTERN);

            // One large apartment: interior x0+4..x0+12, door in the wall x0+3.
            placeApartment(x0 + 3, fy, z0 + 11, Direction.EAST,
                    x0 + 2, z0 + 10, Direction.WEST,
                    x0 + 4, z0 + 1, 9, 12, true, Tier.BUSINESS, st);
        }
    }

    // ------------------------------------------------------------------
    // Economy class: corner plot with two small 7x14 houses
    // ------------------------------------------------------------------

    private void buildEconomyBlock(int i, int j) {
        int x0 = plotX(i);
        int z0 = plotZ(j);
        buildEconomyHouse(x0, z0);
        buildEconomyHouse(x0 + 7, z0);
    }

    private void buildEconomyHouse(int x0, int z0) {
        int floors = 2;
        Style st = STYLE_ECONOMY;
        int[][] shafts = {{1, 1}};
        buildShell(x0, z0, 7, 14, st, floors, shafts, false);
        int topY = baseY + floors * FLOOR_H;

        BlockState ladder = Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.SOUTH);
        for (int y = baseY + 1; y < topY; y++) {
            set(x0 + 1, y, z0 + 1, ladder);
        }
        placeVanillaDoor(x0 + 1, baseY + 1, z0 + 13, Direction.NORTH, st.door);

        for (int k = 0; k < floors; k++) {
            int fy = baseY + k * FLOOR_H;
            // Corridor wall at local x = 2 (corridor is x = 1).
            for (int z = z0 + 1; z <= z0 + 12; z++) {
                for (int y = fy + 1; y <= fy + 4; y++) {
                    set(x0 + 2, y, z, st.inner);
                }
            }
            set(x0 + 1, fy + FLOOR_H, z0 + 6, SEA_LANTERN);

            // Studio apartment: interior x0+3..x0+5, door in the wall x0+2.
            placeApartment(x0 + 2, fy, z0 + 11, Direction.EAST,
                    x0 + 1, z0 + 10, Direction.WEST,
                    x0 + 3, z0 + 1, 3, 12, true, Tier.ECONOMY, st);
        }
    }

    // ------------------------------------------------------------------
    // Shopkeepers: forge, key workshop, buyer's shop
    // ------------------------------------------------------------------

    private static ShopType shopAt(int i, int j) {
        if (i == 1 && j == GRID - 1) {
            return ShopType.WEAPONSMITH;
        }
        if (i == 3 && j == GRID - 1) {
            return ShopType.KEYMAKER;
        }
        if (i == GRID - 1 && j == 3) {
            return ShopType.BUYER;
        }
        return null;
    }

    private void buildShop(int i, int j, ShopType type) {
        int x0 = plotX(i);
        int z0 = plotZ(j);
        Style st = switch (type) {
            case WEAPONSMITH -> STYLE_FORGE;
            case KEYMAKER -> STYLE_KEYSHOP;
            case BUYER -> STYLE_BUYER;
        };
        buildShell(x0, z0, 14, 14, st, 1, new int[0][], false);
        int topY = baseY + FLOOR_H;

        // Wide open doorway in the south wall (local x = 6..7).
        for (int dx = 6; dx <= 7; dx++) {
            set(x0 + dx, baseY + 1, z0 + 13, AIR);
            set(x0 + dx, baseY + 2, z0 + 13, AIR);
        }
        // Sign above the entrance on the outside of the wall.
        set(x0 + 5, baseY + 3, z0 + 13, st.frame);
        placeSign(x0 + 5, baseY + 3, z0 + 14, Direction.SOUTH, Text.literal(type.signText()));

        // Ceiling lamps embedded into the roof slab.
        set(x0 + 4, topY, z0 + 4, SEA_LANTERN);
        set(x0 + 9, topY, z0 + 4, SEA_LANTERN);
        set(x0 + 4, topY, z0 + 9, SEA_LANTERN);
        set(x0 + 9, topY, z0 + 9, SEA_LANTERN);

        // Remove an old NPC of this shop in case an earlier generation was interrupted.
        Box npcBox = new Box(x0, baseY, z0, x0 + 14, baseY + 6, z0 + 14);
        for (VillagerEntity old : world.getEntitiesByClass(VillagerEntity.class, npcBox, v -> ShopType.fromVillager(v) == type)) {
            old.discard();
        }

        switch (type) {
            case WEAPONSMITH -> furnishForge(x0, z0, topY);
            case KEYMAKER -> furnishKeyShop(x0, z0, topY);
            case BUYER -> furnishBuyerShop(x0, z0, topY);
        }
        spawnShopNpc(type, x0 + 7, baseY + 1, z0 + 7);
    }

    private void furnishForge(int x0, int z0, int topY) {
        int f = baseY + 1;
        BlockState stone = Blocks.POLISHED_ANDESITE.getDefaultState();
        // Counter.
        for (int x = x0 + 3; x <= x0 + 10; x++) {
            set(x, f, z0 + 8, stone);
        }
        set(x0 + 4, f + 1, z0 + 8, LANTERN);
        set(x0 + 9, f + 1, z0 + 8, LANTERN);

        // Anvils along the west wall.
        set(x0 + 1, f, z0 + 4, Blocks.ANVIL.getDefaultState());
        set(x0 + 1, f, z0 + 5, Blocks.ANVIL.getDefaultState());

        // Forge at the north wall with a chimney through the roof.
        set(x0 + 2, f, z0 + 1, Blocks.BLAST_FURNACE.getDefaultState());
        set(x0 + 3, f, z0 + 1, Blocks.BLAST_FURNACE.getDefaultState());
        set(x0 + 4, f, z0 + 1, Blocks.SMITHING_TABLE.getDefaultState());
        set(x0 + 5, f, z0 + 1, Blocks.GRINDSTONE.getDefaultState());
        BlockState bricks = Blocks.STONE_BRICKS.getDefaultState();
        for (int y = f + 1; y <= topY + 3; y++) {
            set(x0 + 2, y, z0 + 1, bricks);
        }
        set(x0 + 2, topY + 4, z0 + 1, Blocks.MAGMA_BLOCK.getDefaultState());

        // Weapon racks: iron, smithing tables, chests.
        set(x0 + 8, f, z0 + 1, Blocks.IRON_BLOCK.getDefaultState());
        set(x0 + 9, f, z0 + 1, Blocks.IRON_BLOCK.getDefaultState());
        set(x0 + 10, f, z0 + 1, Blocks.SMITHING_TABLE.getDefaultState());
        set(x0 + 11, f, z0 + 1, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.NORTH));
        set(x0 + 11, f, z0 + 2, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.NORTH));
        // Quench tub in the NE corner.
        set(x0 + 12, f, z0 + 1, Blocks.CAULDRON.getDefaultState());
        // Shelves on the east wall.
        set(x0 + 12, f, z0 + 4, Blocks.BARREL.getDefaultState());
        set(x0 + 12, f, z0 + 5, Blocks.BARREL.getDefaultState());
        set(x0 + 12, f, z0 + 6, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.WEST));
        // Floor accents.
        set(x0 + 5, f, z0 + 11, Blocks.GRAY_CARPET.getDefaultState());
        set(x0 + 8, f, z0 + 11, Blocks.GRAY_CARPET.getDefaultState());
    }

    private void furnishKeyShop(int x0, int z0, int topY) {
        int f = baseY + 1;
        BlockState copper = Blocks.CUT_COPPER.getDefaultState();
        // Copper counter with a chest in the middle.
        for (int x = x0 + 4; x <= x0 + 10; x++) {
            set(x, f, z0 + 8, copper);
        }
        set(x0 + 7, f, z0 + 8, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.NORTH));
        set(x0 + 5, f + 1, z0 + 8, LANTERN);
        set(x0 + 9, f + 1, z0 + 8, LANTERN);

        // Back wall: chests, barrels and shelves.
        set(x0 + 1, f, z0 + 1, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.SOUTH));
        set(x0 + 2, f, z0 + 1, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.SOUTH));
        set(x0 + 3, f, z0 + 1, Blocks.BARREL.getDefaultState());
        set(x0 + 4, f, z0 + 1, Blocks.BARREL.getDefaultState());
        set(x0 + 5, f, z0 + 1, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.SOUTH));
        set(x0 + 6, f, z0 + 1, Blocks.BOOKSHELF.getDefaultState());
        set(x0 + 7, f, z0 + 1, Blocks.BOOKSHELF.getDefaultState());
        set(x0 + 8, f, z0 + 1, Blocks.BOOKSHELF.getDefaultState());
        set(x0 + 9, f, z0 + 1, Blocks.BOOKSHELF.getDefaultState());
        set(x0 + 10, f, z0 + 1, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.SOUTH));
        set(x0 + 11, f, z0 + 1, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.SOUTH));
        set(x0 + 12, f, z0 + 1, Blocks.BARREL.getDefaultState());
        // West wall: workshop.
        set(x0 + 1, f, z0 + 3, Blocks.CRAFTING_TABLE.getDefaultState());
        set(x0 + 1, f, z0 + 4, Blocks.SMITHING_TABLE.getDefaultState());
        set(x0 + 1, f, z0 + 5, Blocks.ANVIL.getDefaultState());
        set(x0 + 1, f, z0 + 6, Blocks.GRINDSTONE.getDefaultState());
        set(x0 + 1, f, z0 + 7, Blocks.COPPER_BLOCK.getDefaultState());
        // East wall: storage and copper decor.
        set(x0 + 12, f, z0 + 4, Blocks.COPPER_BLOCK.getDefaultState());
        set(x0 + 12, f, z0 + 5, Blocks.SMITHING_TABLE.getDefaultState());
        set(x0 + 12, f, z0 + 6, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.WEST));
        set(x0 + 12, f, z0 + 7, Blocks.BARREL.getDefaultState());
        // Floor.
        set(x0 + 5, f, z0 + 11, Blocks.RED_CARPET.getDefaultState());
        set(x0 + 8, f, z0 + 11, Blocks.RED_CARPET.getDefaultState());
        // Copper ridge on the roof.
        for (int x = x0 + 3; x <= x0 + 10; x += 3) {
            set(x, topY + 1, z0 + 12, copper);
        }
    }

    private void furnishBuyerShop(int x0, int z0, int topY) {
        int f = baseY + 1;
        BlockState counter = Blocks.SPRUCE_PLANKS.getDefaultState();
        // Counter.
        for (int x = x0 + 4; x <= x0 + 10; x++) {
            set(x, f, z0 + 8, counter);
        }
        set(x0 + 4, f, z0 + 8, Blocks.BARREL.getDefaultState());
        set(x0 + 10, f, z0 + 8, Blocks.BARREL.getDefaultState());
        set(x0 + 5, f + 1, z0 + 8, LANTERN);
        set(x0 + 9, f + 1, z0 + 8, LANTERN);
        set(x0 + 7, f + 1, z0 + 8, Blocks.CAKE.getDefaultState());

        // Stock along the north wall.
        set(x0 + 1, f, z0 + 1, Blocks.BARREL.getDefaultState());
        set(x0 + 2, f, z0 + 1, Blocks.BARREL.getDefaultState());
        set(x0 + 3, f, z0 + 1, Blocks.BARREL.getDefaultState());
        set(x0 + 4, f, z0 + 1, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.SOUTH));
        set(x0 + 5, f, z0 + 1, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.SOUTH));
        set(x0 + 8, f, z0 + 1, Blocks.HAY_BLOCK.getDefaultState());
        set(x0 + 9, f, z0 + 1, Blocks.HAY_BLOCK.getDefaultState());
        set(x0 + 10, f, z0 + 2, Blocks.HAY_BLOCK.getDefaultState());
        set(x0 + 11, f, z0 + 1, Blocks.BARREL.getDefaultState());
        set(x0 + 12, f, z0 + 1, Blocks.BARREL.getDefaultState());
        // West wall.
        set(x0 + 1, f, z0 + 3, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.EAST));
        set(x0 + 1, f, z0 + 4, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.EAST));
        set(x0 + 1, f, z0 + 5, Blocks.BARREL.getDefaultState());
        set(x0 + 1, f, z0 + 6, Blocks.WHITE_WOOL.getDefaultState());
        set(x0 + 1, f, z0 + 7, Blocks.WHITE_WOOL.getDefaultState());
        // East wall.
        set(x0 + 12, f, z0 + 4, Blocks.BARREL.getDefaultState());
        set(x0 + 12, f, z0 + 5, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, Direction.WEST));
        set(x0 + 12, f, z0 + 6, Blocks.RED_WOOL.getDefaultState());
        set(x0 + 12, f, z0 + 7, Blocks.RED_WOOL.getDefaultState());
        // Carpet near the entrance.
        set(x0 + 5, f, z0 + 11, Blocks.RED_CARPET.getDefaultState());
        set(x0 + 8, f, z0 + 11, Blocks.RED_CARPET.getDefaultState());

        // Striped wool awning over the entrance (above the sidewalk and the sign).
        for (int x = x0 + 5; x <= x0 + 8; x++) {
            Block wool = x % 2 == 0 ? Blocks.WHITE_WOOL : Blocks.RED_WOOL;
            set(x, baseY + 4, z0 + 14, wool.getDefaultState());
        }
    }

    private void spawnShopNpc(ShopType type, int x, int y, int z) {
        VillagerEntity villager = new VillagerEntity(EntityType.VILLAGER, world);
        villager.refreshPositionAndAngles(x + 0.5, y, z + 0.5, 0.0F, 0.0F);
        villager.setVillagerData(villager.getVillagerData().withProfession(type.profession()).withLevel(5));
        villager.setCustomName(Text.literal(type.npcName()));
        villager.setCustomNameVisible(true);
        villager.setAiDisabled(true);
        villager.setInvulnerable(true);
        villager.setPersistent();
        world.spawnEntity(villager);
    }

    // ------------------------------------------------------------------
    // Apartment: keypad + iron door + sign + furniture
    // ------------------------------------------------------------------

    private void placeApartment(int doorX, int fy, int doorZ, Direction doorFacing,
                                int signX, int signZ, Direction signFacing,
                                int ax, int az, int w, int d, boolean doorWest, Tier tier, Style st) {
        // Keypad is embedded into the wall right next to the door (same block level as the upper door half).
        int keypadZ = doorZ - 1;
        setSolid(doorX, fy + 2, keypadZ, CityMod.CODE_LOCK.getDefaultState());

        // The door itself (vanilla iron door: cannot be opened by hand, only by the keypad).
        placeVanillaDoor(doorX, fy + 1, doorZ, doorFacing, Blocks.IRON_DOOR);

        // Sign with the apartment number and its code, on the corridor side.
        int number = apartmentCounter++;
        String code = CityCodes.codeFor(new BlockPos(doorX, fy + 2, keypadZ));
        placeLockSign(signX, fy + 2, signZ, signFacing, number, code);

        furnishApartment(ax, az, w, d, fy, doorWest, tier, st);
    }

    private void placeVanillaDoor(int x, int y, int z, Direction facing, Block door) {
        BlockState lower = door.getDefaultState()
                .with(DoorBlock.FACING, facing)
                .with(DoorBlock.HALF, DoubleBlockHalf.LOWER)
                .with(DoorBlock.HINGE, DoorHinge.LEFT)
                .with(DoorBlock.OPEN, false)
                .with(DoorBlock.POWERED, false);
        BlockState upper = lower.with(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        set(x, y, z, lower);
        set(x, y + 1, z, upper);
    }

    private void placeLockSign(int x, int y, int z, Direction facing, int number, String code) {
        placeSign(x, y, z, facing, Text.literal("Кв. " + number), Text.literal("Код:"), Text.literal(code));
    }

    private void placeSign(int x, int y, int z, Direction facing, Text... lines) {
        BlockState signState = Blocks.OAK_WALL_SIGN.getDefaultState().with(WallSignBlock.FACING, facing);
        setSolid(x, y, z, signState);
        BlockPos pos = new BlockPos(x, y, z);
        if (world.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            Text[] all = new Text[4];
            for (int i = 0; i < 4; i++) {
                all[i] = i < lines.length ? lines[i] : Text.literal("");
            }
            sign.setText(new SignText(all, all, DyeColor.BLACK, false), true);
            sign.markDirty();
        }
    }

    // ------------------------------------------------------------------
    // Furniture
    // ------------------------------------------------------------------

    private void furnishApartment(int ax, int az, int w, int d, int fy, boolean doorWest, Tier tier, Style st) {
        int x0 = ax;
        int x1 = ax + w - 1;
        int z0 = az;
        int z1 = az + d - 1;
        int farX = doorWest ? x1 : x0;
        int nearX = doorWest ? x0 : x1;
        int midX = x0 + (w - 1) / 2;
        int floorY = fy + 1;
        int ceilingY = fy + FLOOR_H;

        // Bed along the far wall, head to the north.
        Block bed = switch (tier) {
            case ECONOMY -> Blocks.YELLOW_BED;
            case MIDDLE -> Blocks.WHITE_BED;
            case BUSINESS -> Blocks.RED_BED;
        };
        BlockState bedFoot = bed.getDefaultState()
                .with(BedBlock.FACING, Direction.NORTH)
                .with(BedBlock.PART, BedPart.FOOT)
                .with(BedBlock.OCCUPIED, false);
        set(farX, floorY, z0 + 1, bedFoot);
        set(farX, floorY, z0, bedFoot.with(BedBlock.PART, BedPart.HEAD));

        // Wardrobe chest with some loot.
        placeChest(farX, floorY, z0 + 2, Direction.SOUTH, tier);

        // Kitchen along the door-side wall.
        set(nearX, floorY, z0, Blocks.CRAFTING_TABLE.getDefaultState());
        set(nearX, floorY, z0 + 1, Blocks.FURNACE.getDefaultState());
        set(nearX, floorY, z0 + 2, Blocks.BARREL.getDefaultState());
        if (tier == Tier.MIDDLE) {
            set(nearX, floorY, z0 + 3, Blocks.CAULDRON.getDefaultState());
        } else if (tier == Tier.BUSINESS) {
            set(nearX, floorY, z0 + 3, Blocks.IRON_BLOCK.getDefaultState());
            set(nearX, floorY, z0 + 4, Blocks.SMOKER.getDefaultState());
        }

        // Shelves on the far wall.
        if (tier != Tier.ECONOMY) {
            set(farX, floorY, z0 + 3, Blocks.BOOKSHELF.getDefaultState());
        }
        if (tier == Tier.BUSINESS) {
            set(farX, floorY, z0 + 4, Blocks.BOOKSHELF.getDefaultState());
        }

        // Dining table with carpet around it.
        int tableZ = z0 + 5;
        set(midX, floorY, tableZ, Blocks.SMITHING_TABLE.getDefaultState());
        Block carpet = switch (tier) {
            case ECONOMY -> Blocks.RED_CARPET;
            case MIDDLE -> Blocks.WHITE_CARPET;
            case BUSINESS -> Blocks.CYAN_CARPET;
        };
        set(midX, floorY, tableZ - 1, carpet.getDefaultState());
        set(midX, floorY, tableZ + 1, carpet.getDefaultState());

        // Class specific extras.
        if (tier == Tier.BUSINESS) {
            set(midX - 1, floorY, tableZ - 1, Blocks.WHITE_WOOL.getDefaultState());
            set(midX + 1, floorY, tableZ - 1, Blocks.WHITE_WOOL.getDefaultState());
            set(nearX, floorY, z0 + 7, Blocks.CAKE.getDefaultState());
            set(farX, floorY, z0 + 8, Blocks.JUKEBOX.getDefaultState());
            set(farX, floorY, z0 + 9, Blocks.WHITE_WOOL.getDefaultState());
        } else if (tier == Tier.MIDDLE) {
            set(nearX, floorY, z0 + 7, Blocks.POTTED_POPPY.getDefaultState());
        }

        // Ceiling lights (embedded into the ceiling slab).
        set(midX, ceilingY, z0 + 4, SEA_LANTERN);
        set(midX, ceilingY, z0 + 8, SEA_LANTERN);
    }

    private void placeChest(int x, int y, int z, Direction facing, Tier tier) {
        BlockPos pos = new BlockPos(x, y, z);
        setSolid(x, y, z, Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, facing));
        if (world.getBlockEntity(pos) instanceof Inventory inventory) {
            int stacks = 2 + rng.nextInt(2) + (tier == Tier.BUSINESS ? 2 : tier == Tier.MIDDLE ? 1 : 0);
            for (int i = 0; i < stacks; i++) {
                int slot = rng.nextInt(inventory.size());
                inventory.setStack(slot, randomLoot(tier));
            }
            if (rng.nextInt(3) == 0) {
                int coins = 1 + rng.nextInt(tier == Tier.BUSINESS ? 12 : tier == Tier.MIDDLE ? 6 : 3);
                inventory.setStack(rng.nextInt(inventory.size()), new ItemStack(CityMod.COIN, coins));
            }
            inventory.markDirty();
        }
    }

    private ItemStack randomLoot(Tier tier) {
        int roll = rng.nextInt(tier == Tier.BUSINESS ? 10 : tier == Tier.MIDDLE ? 8 : 6);
        return switch (roll) {
            case 0 -> new ItemStack(Items.BREAD, 1 + rng.nextInt(4));
            case 1 -> new ItemStack(Items.APPLE, 1 + rng.nextInt(3));
            case 2 -> new ItemStack(Items.COAL, 1 + rng.nextInt(8));
            case 3 -> new ItemStack(Items.OAK_PLANKS, 2 + rng.nextInt(8));
            case 4 -> new ItemStack(Items.STRING, 1 + rng.nextInt(3));
            case 5 -> new ItemStack(Items.PAPER, 1 + rng.nextInt(5));
            case 6 -> new ItemStack(Items.IRON_INGOT, 1 + rng.nextInt(3));
            case 7 -> new ItemStack(Items.COOKED_BEEF, 1 + rng.nextInt(3));
            case 8 -> new ItemStack(Items.GOLD_INGOT, 1 + rng.nextInt(2));
            default -> new ItemStack(Items.EMERALD, 1);
        };
    }

    // ------------------------------------------------------------------
    // Plaza, parks, street lamps
    // ------------------------------------------------------------------

    private void buildPlaza() {
        int px = plotX(GRID / 2);
        int pz = plotZ(GRID / 2);
        int cx = px + 7;
        int cz = pz + 7;

        // Fountain: 5x5 stone basin with water and a central pedestal.
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                if (dx == 0 && dz == 0) {
                    set(x, baseY + 1, z, PLAZA_B);
                    set(x, baseY + 2, z, Blocks.CHISELED_STONE_BRICKS.getDefaultState());
                    set(x, baseY + 3, z, SEA_LANTERN);
                } else if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    set(x, baseY + 1, z, PLAZA_B);
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                        set(x, baseY + 2, z, LANTERN);
                    }
                } else {
                    set(x, baseY + 1, z, WATER);
                }
            }
        }

        // Trees in the four corners of the plaza.
        placeTree(px + 2, pz + 2, 4);
        placeTree(px + 11, pz + 2, 4);
        placeTree(px + 2, pz + 11, 4);
        placeTree(px + 11, pz + 11, 4);

        // Lamps at the middle of each side.
        placeLampPost(px + 6, pz + 1);
        placeLampPost(px + 6, pz + 12);
        placeLampPost(px + 1, pz + 6);
        placeLampPost(px + 12, pz + 6);
    }

    private void buildPark(int i, int j) {
        int px = plotX(i);
        int pz = plotZ(j);

        // Cross-shaped paths.
        for (int z = pz; z <= pz + 13; z++) {
            set(px + 6, baseY, z, PLAZA_B);
            set(px + 7, baseY, z, PLAZA_B);
        }
        for (int x = px; x <= px + 13; x++) {
            set(x, baseY, pz + 6, PLAZA_B);
            set(x, baseY, pz + 7, PLAZA_B);
        }

        placeTree(px + 2, pz + 2, 4);
        placeTree(px + 11, pz + 2, 4);
        placeTree(px + 2, pz + 11, 4);
        placeTree(px + 11, pz + 11, 4);

        placeLampPost(px + 5, pz + 1);
        placeLampPost(px + 8, pz + 1);
        placeLampPost(px + 5, pz + 12);
        placeLampPost(px + 8, pz + 12);

        placeBench(px + 4, pz + 3, Direction.Axis.X);
        placeBench(px + 9, pz + 10, Direction.Axis.X);

        BlockState[] flowers = {
                Blocks.POPPY.getDefaultState(),
                Blocks.DANDELION.getDefaultState(),
                Blocks.CORNFLOWER.getDefaultState(),
                Blocks.OXEYE_DAISY.getDefaultState()
        };
        for (int t = 0; t < 26; t++) {
            int fx = px + 1 + rng.nextInt(12);
            int fz = pz + 1 + rng.nextInt(12);
            BlockPos flowerPos = new BlockPos(fx, baseY + 1, fz);
            if (!world.getBlockState(flowerPos).isAir()) {
                continue;
            }
            if (!world.getBlockState(flowerPos.down()).isOf(Blocks.GRASS_BLOCK)) {
                continue;
            }
            set(fx, baseY + 1, fz, flowers[rng.nextInt(flowers.length)]);
        }
    }

    private void placeTree(int x, int z, int trunkHeight) {
        for (int i = 1; i <= trunkHeight; i++) {
            set(x, baseY + i, z, OAK_LOG);
        }
        int top = baseY + trunkHeight;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) {
                    continue;
                }
                set(x + dx, top + 1, z + dz, LEAVES);
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                set(x + dx, top + 2, z + dz, LEAVES);
            }
        }
        set(x, top + 3, z, LEAVES);
    }

    private void placeLampPost(int x, int z) {
        BlockState post = Blocks.POLISHED_ANDESITE.getDefaultState();
        set(x, baseY + 1, z, post);
        set(x, baseY + 2, z, post);
        set(x, baseY + 3, z, post);
        set(x, baseY + 4, z, LANTERN);
    }

    private void placeBench(int x, int z, Direction.Axis axis) {
        BlockState bench = Blocks.OAK_LOG.getDefaultState().with(PillarBlock.AXIS, axis);
        set(x, baseY + 1, z, bench);
        if (axis == Direction.Axis.X) {
            set(x + 1, baseY + 1, z, bench);
        } else {
            set(x, baseY + 1, z + 1, bench);
        }
    }

    private void buildStreetLamps() {
        for (int i = 0; i < GRID; i++) {
            for (int j = 0; j < GRID; j++) {
                placeLampPost(ox + i * CELL + ROAD - 1, oz + j * CELL + ROAD - 1);
            }
        }
    }

    private void placeCityMarker() {
        BlockState marker = CityMod.CODE_LOCK.getDefaultState();
        // One marker under the fountain pedestal in the city centre.
        setSolid(ox + SIZE / 2, baseY, oz + SIZE / 2, marker);
        // Four markers in the plinth under the corner plots.
        int a = ROAD - 1;
        int b = GRID * CELL - 1;
        int[] lx = {a, b, a, b};
        int[] lz = {a, a, b, b};
        for (int i = 0; i < 4; i++) {
            setSolid(ox + lx[i], baseY - 1, oz + lz[i], marker);
        }
    }

    // ------------------------------------------------------------------
    // Low level helpers
    // ------------------------------------------------------------------

    private void set(int x, int y, int z, BlockState state) {
        world.setBlockState(new BlockPos(x, y, z), state, Block.NOTIFY_LISTENERS);
    }

    private void setSolid(int x, int y, int z, BlockState state) {
        world.setBlockState(new BlockPos(x, y, z), state, Block.NOTIFY_ALL);
    }
}
