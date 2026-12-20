package ru.slidy.citymod;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

import java.util.List;

/**
 * Server-side trading logic: buy offers and selling any item from the player's inventory.
 */
public final class ShopManager {
    private ShopManager() {
    }

    public static void openShop(ServerPlayerEntity player, VillagerEntity villager, ShopType type) {
        ServerPlayNetworking.send(player, new CityNetworking.OpenShopPayload(villager.getId(), type.ordinal()));
    }

    private static ShopType validate(ServerPlayerEntity player, int entityId) {
        ServerWorld world = player.getServerWorld();
        Entity entity = world.getEntityById(entityId);
        if (!(entity instanceof VillagerEntity villager)) {
            return null;
        }
        if (player.squaredDistanceTo(villager) > 64.0) {
            return null;
        }
        return ShopType.fromVillager(villager);
    }

    public static void handleBuy(ServerPlayerEntity player, int entityId, int offerIndex) {
        ShopType type = validate(player, entityId);
        if (type == null) {
            return;
        }
        List<ShopOffers.Offer> offers = ShopOffers.offersFor(type);
        if (offerIndex < 0 || offerIndex >= offers.size()) {
            return;
        }
        ShopOffers.Offer offer = offers.get(offerIndex);
        if (countCoins(player) < offer.price()) {
            player.sendMessage(Text.translatable("message.citymod.not_enough_coins"), true);
            return;
        }
        if (!removeCoins(player, offer.price())) {
            return;
        }
        ItemStack bought = offer.stack().copy();
        give(player, bought);
        player.sendMessage(Text.translatable("message.citymod.bought", bought.getName()), true);
    }

    public static void handleSell(ServerPlayerEntity player, int entityId, int slot) {
        ShopType type = validate(player, entityId);
        if (type == null) {
            return;
        }
        if (slot < 0 || slot >= 36) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        ItemStack stack = inventory.getStack(slot);
        if (stack.isEmpty()) {
            return;
        }
        int price = SellPrices.sellPrice(stack, type);
        if (price <= 0) {
            player.sendMessage(Text.translatable("message.citymod.cant_sell"), true);
            return;
        }
        ItemStack sold = stack.copy();
        sold.setCount(1);
        inventory.removeStack(slot, 1);
        pay(player, price);
        player.sendMessage(Text.translatable("message.citymod.sold", sold.getName(), price), true);
    }

    private static void give(PlayerEntity player, ItemStack stack) {
        if (!player.getInventory().insertStack(stack)) {
            player.dropItem(stack, false);
        }
    }

    private static void pay(PlayerEntity player, int amount) {
        int left = amount;
        while (left > 0) {
            int part = Math.min(64, left);
            give(player, new ItemStack(CityMod.COIN, part));
            left -= part;
        }
    }

    private static int countCoins(PlayerEntity player) {
        PlayerInventory inventory = player.getInventory();
        int total = 0;
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isOf(CityMod.COIN)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static boolean removeCoins(PlayerEntity player, int amount) {
        if (countCoins(player) < amount) {
            return false;
        }
        PlayerInventory inventory = player.getInventory();
        int left = amount;
        for (int i = 0; i < inventory.size() && left > 0; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isOf(CityMod.COIN)) {
                int take = Math.min(left, stack.getCount());
                inventory.removeStack(i, take);
                left -= take;
            }
        }
        return left == 0;
    }
}
