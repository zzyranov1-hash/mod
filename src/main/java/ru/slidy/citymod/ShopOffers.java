package ru.slidy.citymod;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Buy offers of every shopkeeper (what the player can buy from the NPC).
 * The list is shared by the client screen and the server validation.
 */
public final class ShopOffers {
    private ShopOffers() {
    }

    public record Offer(ItemStack stack, int price) {
    }

    private static final Map<ShopType, List<Offer>> CACHE = new EnumMap<>(ShopType.class);

    public static List<Offer> offersFor(ShopType type) {
        return CACHE.computeIfAbsent(type, ShopOffers::build);
    }

    private static List<Offer> build(ShopType type) {
        List<Offer> offers = new ArrayList<>();
        switch (type) {
            case WEAPONSMITH -> {
                offers.add(new Offer(new ItemStack(Items.IRON_SWORD), 20));
                offers.add(new Offer(new ItemStack(Items.IRON_AXE), 22));
                offers.add(new Offer(new ItemStack(Items.BOW), 14));
                offers.add(new Offer(new ItemStack(Items.ARROW, 16), 8));
                offers.add(new Offer(new ItemStack(Items.CROSSBOW), 26));
                offers.add(new Offer(new ItemStack(Items.SHIELD), 12));
                offers.add(new Offer(new ItemStack(Items.IRON_HELMET), 24));
                offers.add(new Offer(new ItemStack(Items.IRON_CHESTPLATE), 40));
                offers.add(new Offer(new ItemStack(Items.IRON_LEGGINGS), 34));
                offers.add(new Offer(new ItemStack(Items.IRON_BOOTS), 22));
                offers.add(new Offer(new ItemStack(Items.DIAMOND_SWORD), 90));
            }
            case KEYMAKER -> {
                offers.add(new Offer(new ItemStack(CityMod.APARTMENT_KEY), 120));
                offers.add(new Offer(new ItemStack(CityMod.HOUSE_KEY), 240));
            }
            case BUYER -> {
                offers.add(new Offer(new ItemStack(Items.BREAD), 4));
                offers.add(new Offer(new ItemStack(Items.APPLE), 3));
                offers.add(new Offer(new ItemStack(Items.TORCH, 8), 4));
            }
        }
        return List.copyOf(offers);
    }
}
