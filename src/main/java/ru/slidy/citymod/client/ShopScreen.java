package ru.slidy.citymod.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import ru.slidy.citymod.CityMod;
import ru.slidy.citymod.CityNetworking;
import ru.slidy.citymod.SellPrices;
import ru.slidy.citymod.ShopOffers;
import ru.slidy.citymod.ShopType;

import java.util.ArrayList;
import java.util.List;

/**
 * Trading screen of a city shopkeeper.
 *
 * <p>Left column: "Покупка" — the offers of the NPC (click to buy one).
 * Right column: "Продажа" — stacks from the player's inventory; click to sell one item.
 * The list refreshes automatically when the inventory or the coin count changes.</p>
 */
public class ShopScreen extends Screen {
    private static final int ROWS = 6;
    private static final int ROW_H = 22;
    private static final int ROW_W = 190;

    private final int entityId;
    private final ShopType type;
    private int buyPage;
    private int sellPage;
    private int signature = Integer.MIN_VALUE;
    private final List<SellEntry> sellEntries = new ArrayList<>();

    private record SellEntry(int slot, ItemStack stack, int price) {
    }

    public ShopScreen(int entityId, ShopType type) {
        super(Text.literal(type.npcName()));
        this.entityId = entityId;
        this.type = type;
    }

    @Override
    protected void init() {
        if (this.client == null || this.client.player == null) {
            return;
        }
        int cx = this.width / 2;
        int cy = this.height / 2;
        int top = cy - 104;
        int left = cx - 200;
        int right = cx + 10;
        int rowsTop = top + 24;
        int pagerY = rowsTop + ROWS * ROW_H + 2;

        // ---- buy column ----
        List<ShopOffers.Offer> offers = ShopOffers.offersFor(type);
        int buyPages = Math.max(1, (offers.size() + ROWS - 1) / ROWS);
        if (buyPage >= buyPages) {
            buyPage = buyPages - 1;
        }
        if (buyPage < 0) {
            buyPage = 0;
        }
        int coins = coins();
        for (int row = 0; row < ROWS; row++) {
            int index = buyPage * ROWS + row;
            if (index >= offers.size()) {
                break;
            }
            ShopOffers.Offer offer = offers.get(index);
            String label = offer.stack().getName().getString();
            if (offer.stack().getCount() > 1) {
                label = label + " x" + offer.stack().getCount();
            }
            ButtonWidget button = ButtonWidget.builder(
                            Text.literal(label + " — " + offer.price() + " мон."),
                            b -> this.buy(index))
                    .dimensions(left, rowsTop + row * ROW_H, ROW_W, 20)
                    .build();
            button.active = coins >= offer.price();
            this.addDrawableChild(button);
        }
        if (buyPages > 1) {
            this.addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> {
                buyPage--;
                this.rebuild();
            }).dimensions(left, pagerY, 30, 20).build());
            this.addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> {
                buyPage++;
                this.rebuild();
            }).dimensions(left + ROW_W - 30, pagerY, 30, 20).build());
        }

        // ---- sell column ----
        this.sellEntries.clear();
        PlayerInventory inventory = this.client.player.getInventory();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getStack(slot);
            if (stack.isEmpty()) {
                continue;
            }
            int price = SellPrices.sellPrice(stack, type);
            if (price <= 0) {
                continue;
            }
            this.sellEntries.add(new SellEntry(slot, stack.copy(), price));
        }
        int sellPages = Math.max(1, (this.sellEntries.size() + ROWS - 1) / ROWS);
        if (sellPage >= sellPages) {
            sellPage = sellPages - 1;
        }
        if (sellPage < 0) {
            sellPage = 0;
        }
        for (int row = 0; row < ROWS; row++) {
            int index = sellPage * ROWS + row;
            if (index >= this.sellEntries.size()) {
                break;
            }
            SellEntry entry = this.sellEntries.get(index);
            String label = entry.stack().getName().getString() + " x" + entry.stack().getCount() + " → " + entry.price() + " мон.";
            this.addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> this.sell(entry.slot()))
                    .dimensions(right, rowsTop + row * ROW_H, ROW_W, 20)
                    .build());
        }
        if (sellPages > 1) {
            this.addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> {
                sellPage--;
                this.rebuild();
            }).dimensions(right, pagerY, 30, 20).build());
            this.addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> {
                sellPage++;
                this.rebuild();
            }).dimensions(right + ROW_W - 30, pagerY, 30, 20).build());
        }

        this.addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> this.close())
                .dimensions(cx - 50, cy + 82, 100, 20).build());

        this.signature = signature();
    }

    private void rebuild() {
        this.clearChildren();
        this.init();
    }

    private void buy(int index) {
        ClientPlayNetworking.send(new CityNetworking.BuyItemPayload(this.entityId, index));
    }

    private void sell(int slot) {
        ClientPlayNetworking.send(new CityNetworking.SellItemPayload(this.entityId, slot));
    }

    private int coins() {
        if (this.client == null || this.client.player == null) {
            return 0;
        }
        PlayerInventory inventory = this.client.player.getInventory();
        int total = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isOf(CityMod.COIN)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private int signature() {
        if (this.client == null || this.client.player == null) {
            return 0;
        }
        int sig = 17;
        PlayerInventory inventory = this.client.player.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getStack(i);
            sig = sig * 31 + (stack.isEmpty() ? 1 : Registries.ITEM.getRawId(stack.getItem()));
            sig = sig * 31 + stack.getCount();
        }
        return sig;
    }

    @Override
    public void tick() {
        if (this.client == null || this.client.player == null) {
            return;
        }
        int sig = signature();
        if (sig != this.signature) {
            this.rebuild();
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int cx = this.width / 2;
        int cy = this.height / 2;
        int top = cy - 104;
        int left = cx - 200;
        int right = cx + 10;
        int pagerY = top + 24 + ROWS * ROW_H + 2;

        context.drawCenteredTextWithShadow(this.textRenderer, this.title, cx, top - 12, 0xFFD966);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("screen.citymod.shop.buy"), left + ROW_W / 2, top + 6, 0xFFFFFF);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("screen.citymod.shop.sell"), right + ROW_W / 2, top + 6, 0xFFFFFF);

        List<ShopOffers.Offer> offers = ShopOffers.offersFor(type);
        int buyPages = Math.max(1, (offers.size() + ROWS - 1) / ROWS);
        if (buyPages > 1) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal((buyPage + 1) + "/" + buyPages), left + ROW_W / 2, pagerY + 5, 0xCCCCCC);
        }
        int sellPages = Math.max(1, (this.sellEntries.size() + ROWS - 1) / ROWS);
        if (sellPages > 1) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.literal((sellPage + 1) + "/" + sellPages), right + ROW_W / 2, pagerY + 5, 0xCCCCCC);
        }
        if (this.sellEntries.isEmpty()) {
            context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("screen.citymod.shop.nothing_to_sell"), right + ROW_W / 2, top + 70, 0xAAAAAA);
        }

        context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("screen.citymod.shop.coins", coins()), cx, cy + 72, 0xFFD966);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
