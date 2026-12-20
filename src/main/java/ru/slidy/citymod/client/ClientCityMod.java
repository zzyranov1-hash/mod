package ru.slidy.citymod.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import ru.slidy.citymod.CityNetworking;
import ru.slidy.citymod.ShopType;

public class ClientCityMod implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(CityNetworking.OpenLockScreenPayload.ID, (payload, context) -> {
            MinecraftClient client = context.client();
            client.execute(() -> client.setScreen(new CodeEntryScreen(payload.pos())));
        });

        ClientPlayNetworking.registerGlobalReceiver(CityNetworking.OpenShopPayload.ID, (payload, context) -> {
            int id = payload.shopId();
            if (id < 0 || id >= ShopType.values().length) {
                return;
            }
            ShopType type = ShopType.values()[id];
            MinecraftClient client = context.client();
            client.execute(() -> client.setScreen(new ShopScreen(payload.entityId(), type)));
        });
    }
}
