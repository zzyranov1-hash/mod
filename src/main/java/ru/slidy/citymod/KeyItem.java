package ru.slidy.citymod;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

/**
 * Key that spawns a ready-made apartment or house near the player.
 */
public class KeyItem extends Item {
    private final boolean apartment;

    public KeyItem(Settings settings, boolean apartment) {
        super(settings);
        this.apartment = apartment;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (world.isClient() || !(world instanceof ServerWorld serverWorld)) {
            return TypedActionResult.success(stack);
        }
        if (!PrefabSpawner.spawn(serverWorld, user, apartment)) {
            user.sendMessage(Text.translatable("message.citymod.key_failed"), true);
            return TypedActionResult.fail(stack);
        }
        if (!user.getAbilities().creativeMode) {
            stack.decrement(1);
        }
        user.sendMessage(Text.translatable(apartment ? "message.citymod.apartment_key_used" : "message.citymod.house_key_used"), true);
        return TypedActionResult.success(stack);
    }
}
