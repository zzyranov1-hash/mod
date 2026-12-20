package ru.slidy.citymod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public final class CityNetworking {
    private CityNetworking() {
    }

    /** Server -> client: open the code entry screen for the keypad at {@code pos}. */
    public record OpenLockScreenPayload(BlockPos pos) implements CustomPayload {
        public static final CustomPayload.Id<OpenLockScreenPayload> ID =
                new CustomPayload.Id<>(Identifier.of(CityMod.MOD_ID, "open_lock_screen"));

        public static final PacketCodec<RegistryByteBuf, OpenLockScreenPayload> CODEC = PacketCodec.tuple(
                BlockPos.PACKET_CODEC, OpenLockScreenPayload::pos,
                OpenLockScreenPayload::new);

        @Override
        public CustomPayload.Id<OpenLockScreenPayload> getId() {
            return ID;
        }
    }

    /** Client -> server: the player entered {@code code} for the keypad at {@code pos}. */
    public record SubmitCodePayload(BlockPos pos, String code) implements CustomPayload {
        public static final CustomPayload.Id<SubmitCodePayload> ID =
                new CustomPayload.Id<>(Identifier.of(CityMod.MOD_ID, "submit_code"));

        public static final PacketCodec<RegistryByteBuf, SubmitCodePayload> CODEC = PacketCodec.tuple(
                BlockPos.PACKET_CODEC, SubmitCodePayload::pos,
                PacketCodecs.STRING, SubmitCodePayload::code,
                SubmitCodePayload::new);

        @Override
        public CustomPayload.Id<SubmitCodePayload> getId() {
            return ID;
        }
    }

    /** Server -> client: open the trading screen for the shopkeeper entity. */
    public record OpenShopPayload(int entityId, int shopId) implements CustomPayload {
        public static final CustomPayload.Id<OpenShopPayload> ID =
                new CustomPayload.Id<>(Identifier.of(CityMod.MOD_ID, "open_shop"));

        public static final PacketCodec<RegistryByteBuf, OpenShopPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, OpenShopPayload::entityId,
                PacketCodecs.VAR_INT, OpenShopPayload::shopId,
                OpenShopPayload::new);

        @Override
        public CustomPayload.Id<OpenShopPayload> getId() {
            return ID;
        }
    }

    /** Client -> server: buy offer number {@code offerIndex} from the shopkeeper. */
    public record BuyItemPayload(int entityId, int offerIndex) implements CustomPayload {
        public static final CustomPayload.Id<BuyItemPayload> ID =
                new CustomPayload.Id<>(Identifier.of(CityMod.MOD_ID, "buy_item"));

        public static final PacketCodec<RegistryByteBuf, BuyItemPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, BuyItemPayload::entityId,
                PacketCodecs.VAR_INT, BuyItemPayload::offerIndex,
                BuyItemPayload::new);

        @Override
        public CustomPayload.Id<BuyItemPayload> getId() {
            return ID;
        }
    }

    /** Client -> server: sell one item from inventory slot {@code slot} to the shopkeeper. */
    public record SellItemPayload(int entityId, int slot) implements CustomPayload {
        public static final CustomPayload.Id<SellItemPayload> ID =
                new CustomPayload.Id<>(Identifier.of(CityMod.MOD_ID, "sell_item"));

        public static final PacketCodec<RegistryByteBuf, SellItemPayload> CODEC = PacketCodec.tuple(
                PacketCodecs.VAR_INT, SellItemPayload::entityId,
                PacketCodecs.VAR_INT, SellItemPayload::slot,
                SellItemPayload::new);

        @Override
        public CustomPayload.Id<SellItemPayload> getId() {
            return ID;
        }
    }

    public static void registerCommon() {
        PayloadTypeRegistry.playS2C().register(OpenLockScreenPayload.ID, OpenLockScreenPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SubmitCodePayload.ID, SubmitCodePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(OpenShopPayload.ID, OpenShopPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BuyItemPayload.ID, BuyItemPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SellItemPayload.ID, SellItemPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SubmitCodePayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            context.server().execute(() -> CityMod.handleCodeSubmission(player, payload.pos(), payload.code()));
        });
        ServerPlayNetworking.registerGlobalReceiver(BuyItemPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            context.server().execute(() -> ShopManager.handleBuy(player, payload.entityId(), payload.offerIndex()));
        });
        ServerPlayNetworking.registerGlobalReceiver(SellItemPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            context.server().execute(() -> ShopManager.handleSell(player, payload.entityId(), payload.slot()));
        });
    }

    public static void openLock(ServerPlayerEntity player, BlockPos pos) {
        ServerPlayNetworking.send(player, new OpenLockScreenPayload(pos));
    }
}
