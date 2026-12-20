package ru.slidy.citymod;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class CityMod implements ModInitializer {
    public static final String MOD_ID = "citymod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final Block CODE_LOCK = new CodeLockBlock(
            AbstractBlock.Settings.create().strength(3.5F).sounds(BlockSoundGroup.METAL));

    public static final Item COIN = new Item(new Item.Settings());
    public static final Item APARTMENT_KEY = new KeyItem(new Item.Settings().maxCount(16), true);
    public static final Item HOUSE_KEY = new KeyItem(new Item.Settings().maxCount(16), false);

    @Override
    public void onInitialize() {
        Registry.register(Registries.BLOCK, Identifier.of(MOD_ID, "code_lock"), CODE_LOCK);
        Registry.register(Registries.ITEM, Identifier.of(MOD_ID, "code_lock"), new BlockItem(CODE_LOCK, new Item.Settings()));
        Registry.register(Registries.ITEM, Identifier.of(MOD_ID, "coin"), COIN);
        Registry.register(Registries.ITEM, Identifier.of(MOD_ID, "apartment_key"), APARTMENT_KEY);
        Registry.register(Registries.ITEM, Identifier.of(MOD_ID, "house_key"), HOUSE_KEY);

        CityNetworking.registerCommon();

        // Right-clicking a city shopkeeper opens our trading screen instead of vanilla trading.
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (hand != Hand.MAIN_HAND || world.isClient() || player.isSpectator()) {
                return ActionResult.PASS;
            }
            if (entity instanceof VillagerEntity villager && player instanceof ServerPlayerEntity serverPlayer) {
                ShopType type = ShopType.fromVillager(villager);
                if (type != null) {
                    ShopManager.openShop(serverPlayer, villager, type);
                    return ActionResult.SUCCESS;
                }
            }
            return ActionResult.PASS;
        });

        ServerLifecycleEvents.SERVER_STARTED.register(CityGenerator::onServerStarted);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            CityGenerator.tick(server);
            CityLocks.tick(server);
        });
    }

    /**
     * Called on the server thread when the player submits the code from the keypad screen.
     */
    public static void handleCodeSubmission(ServerPlayerEntity player, BlockPos keypadPos, String code) {
        ServerWorld world = player.getServerWorld();
        if (player.getBlockPos().getSquaredDistance(keypadPos) > 100.0) {
            return;
        }
        BlockState state = world.getBlockState(keypadPos);
        if (!state.isOf(CODE_LOCK)) {
            return;
        }
        if (!CityCodes.codeFor(keypadPos).equals(code)) {
            player.sendMessage(Text.translatable("message.citymod.wrong_code"), true);
            return;
        }
        BlockPos doorLower = CityLocks.findDoorNear(world, keypadPos);
        if (doorLower == null) {
            player.sendMessage(Text.translatable("message.citymod.no_door"), true);
            return;
        }
        CityLocks.open(world, doorLower, 100);
        player.sendMessage(Text.translatable("message.citymod.opened"), true);
    }
}
