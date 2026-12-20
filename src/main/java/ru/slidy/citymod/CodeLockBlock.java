package ru.slidy.citymod;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Keypad block. Right-click opens the code entry screen; a correct code opens
 * the iron door placed next to the keypad.
 */
public class CodeLockBlock extends Block {
    public CodeLockBlock(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
        if (!world.isClient() && player instanceof ServerPlayerEntity serverPlayer) {
            CityNetworking.openLock(serverPlayer, pos);
        }
        return ActionResult.SUCCESS;
    }
}
