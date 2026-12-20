package ru.slidy.citymod;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;

import java.util.HashMap;
import java.util.Map;

/**
 * Universal buy-back system: any item can be sold to any shopkeeper for coins.
 * Items from the price table use their fixed price, everything else is bought for 1 coin.
 * Coins and keys cannot be sold back.
 */
public final class SellPrices {
    private SellPrices() {
    }

    private static final Map<Item, Integer> PRICES = new HashMap<>();

    private static void put(Item item, int price) {
        PRICES.put(item, price);
    }

    static {
        // materials
        put(Items.IRON_INGOT, 6);
        put(Items.GOLD_INGOT, 12);
        put(Items.COPPER_INGOT, 3);
        put(Items.DIAMOND, 45);
        put(Items.EMERALD, 30);
        put(Items.LAPIS_LAZULI, 4);
        put(Items.REDSTONE, 3);
        put(Items.COAL, 2);
        put(Items.CHARCOAL, 2);
        put(Items.QUARTZ, 3);
        put(Items.AMETHYST_SHARD, 5);
        put(Items.NETHERITE_SCRAP, 60);
        put(Items.NETHERITE_INGOT, 180);
        put(Items.IRON_NUGGET, 1);
        put(Items.GOLD_NUGGET, 2);
        put(Items.RAW_IRON, 4);
        put(Items.RAW_GOLD, 8);
        put(Items.RAW_COPPER, 2);
        put(Items.NETHER_STAR, 500);
        put(Items.BLAZE_ROD, 15);
        put(Items.BLAZE_POWDER, 6);
        put(Items.ENDER_PEARL, 20);
        put(Items.ENDER_EYE, 25);
        put(Items.GHAST_TEAR, 20);
        put(Items.GUNPOWDER, 4);
        put(Items.SLIME_BALL, 3);
        put(Items.MAGMA_CREAM, 8);
        put(Items.GLOWSTONE_DUST, 2);
        put(Items.ANCIENT_DEBRIS, 40);
        put(Items.OBSIDIAN, 6);
        put(Items.CRYING_OBSIDIAN, 10);
        put(Items.END_CRYSTAL, 40);
        put(Items.TOTEM_OF_UNDYING, 200);
        put(Items.ELYTRA, 250);
        put(Items.DRAGON_EGG, 500);
        put(Items.ENCHANTED_GOLDEN_APPLE, 300);
        put(Items.GOLDEN_APPLE, 40);
        put(Items.EXPERIENCE_BOTTLE, 15);
        put(Items.ENCHANTED_BOOK, 30);
        // building & crafting
        put(Items.OAK_LOG, 1);
        put(Items.OAK_PLANKS, 1);
        put(Items.COBBLESTONE, 1);
        put(Items.STONE, 1);
        put(Items.STONE_BRICKS, 2);
        put(Items.DEEPSLATE, 1);
        put(Items.GLASS, 1);
        put(Items.SAND, 1);
        put(Items.GRAVEL, 1);
        put(Items.DIRT, 1);
        put(Items.CLAY_BALL, 1);
        put(Items.BRICK, 2);
        put(Items.LEATHER, 2);
        put(Items.STRING, 1);
        put(Items.FEATHER, 1);
        put(Items.FLINT, 1);
        put(Items.PAPER, 1);
        put(Items.BOOK, 2);
        put(Items.BONE, 2);
        put(Items.BONE_MEAL, 1);
        put(Items.WHITE_WOOL, 2);
        put(Items.ROTTEN_FLESH, 1);
        put(Items.SPIDER_EYE, 2);
        put(Items.FERMENTED_SPIDER_EYE, 4);
        // food
        put(Items.WHEAT, 2);
        put(Items.BREAD, 3);
        put(Items.APPLE, 3);
        put(Items.CARROT, 2);
        put(Items.POTATO, 2);
        put(Items.BEETROOT, 2);
        put(Items.MELON_SLICE, 1);
        put(Items.SWEET_BERRIES, 1);
        put(Items.EGG, 1);
        put(Items.SUGAR, 1);
        put(Items.BEEF, 3);
        put(Items.PORKCHOP, 3);
        put(Items.CHICKEN, 3);
        put(Items.MUTTON, 3);
        put(Items.RABBIT, 3);
        put(Items.COD, 2);
        put(Items.SALMON, 3);
        put(Items.TROPICAL_FISH, 2);
        put(Items.PUFFERFISH, 4);
        put(Items.COOKED_BEEF, 5);
        put(Items.COOKED_PORKCHOP, 5);
        put(Items.COOKED_CHICKEN, 4);
        put(Items.COOKED_MUTTON, 5);
        put(Items.COOKED_RABBIT, 4);
        put(Items.COOKED_COD, 4);
        put(Items.COOKED_SALMON, 5);
        // weapons, tools, armour
        put(Items.IRON_SWORD, 12);
        put(Items.IRON_AXE, 10);
        put(Items.IRON_PICKAXE, 10);
        put(Items.IRON_SHOVEL, 6);
        put(Items.IRON_HOE, 5);
        put(Items.DIAMOND_SWORD, 45);
        put(Items.DIAMOND_AXE, 40);
        put(Items.DIAMOND_PICKAXE, 40);
        put(Items.DIAMOND_SHOVEL, 30);
        put(Items.DIAMOND_HOE, 25);
        put(Items.IRON_HELMET, 12);
        put(Items.IRON_CHESTPLATE, 20);
        put(Items.IRON_LEGGINGS, 16);
        put(Items.IRON_BOOTS, 12);
        put(Items.DIAMOND_HELMET, 35);
        put(Items.DIAMOND_CHESTPLATE, 60);
        put(Items.DIAMOND_LEGGINGS, 50);
        put(Items.DIAMOND_BOOTS, 35);
        put(Items.TURTLE_HELMET, 10);
        put(Items.BOW, 8);
        put(Items.CROSSBOW, 12);
        put(Items.SHIELD, 6);
        put(Items.ARROW, 1);
        put(Items.SPECTRAL_ARROW, 2);
        put(Items.TRIDENT, 60);
        put(Items.SHEARS, 4);
        put(Items.FLINT_AND_STEEL, 5);
        put(Items.FISHING_ROD, 4);
        put(Items.BUCKET, 5);
        put(Items.WATER_BUCKET, 6);
        put(Items.LAVA_BUCKET, 20);
        put(Items.COMPASS, 8);
        put(Items.CLOCK, 12);
        put(Items.SPYGLASS, 10);
        put(Items.NAME_TAG, 25);
        put(Items.SADDLE, 30);
        put(Items.FILLED_MAP, 3);
    }

    public static int sellPrice(ItemStack stack, ShopType type) {
        if (stack.isEmpty()) {
            return 0;
        }
        Item item = stack.getItem();
        if (item == CityMod.COIN || item == CityMod.APARTMENT_KEY || item == CityMod.HOUSE_KEY) {
            return 0;
        }
        int base = PRICES.getOrDefault(item, 1);
        int percent = type.sellPercent();
        if (type == ShopType.WEAPONSMITH && isWeaponOrArmor(item)) {
            percent = 125;
        }
        return Math.max(1, base * percent / 100);
    }

    private static boolean isWeaponOrArmor(Item item) {
        String path = Registries.ITEM.getId(item).getPath();
        return path.contains("sword") || path.endsWith("_axe") || path.contains("bow")
                || path.contains("arrow") || path.contains("shield") || path.contains("trident")
                || path.endsWith("_helmet") || path.endsWith("_chestplate")
                || path.endsWith("_leggings") || path.endsWith("_boots");
    }
}
