package ru.slidy.citymod.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import ru.slidy.citymod.CityNetworking;

/**
 * Simple screen: 4-digit code field + "Открыть" button.
 */
public class CodeEntryScreen extends Screen {
    private final BlockPos pos;
    private TextFieldWidget codeField;

    public CodeEntryScreen(BlockPos pos) {
        super(Text.translatable("screen.citymod.code_lock"));
        this.pos = pos;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;
        this.codeField = new TextFieldWidget(this.textRenderer, cx - 50, cy - 10, 100, 20,
                Text.translatable("screen.citymod.code_hint"));
        this.codeField.setMaxLength(4);
        this.addDrawableChild(this.codeField);
        this.addDrawableChild(ButtonWidget.builder(Text.translatable("screen.citymod.open"), button -> this.submit())
                .dimensions(cx - 50, cy + 18, 100, 20)
                .build());
        this.setInitialFocus(this.codeField);
    }

    private void submit() {
        String code = this.codeField.getText().trim();
        ClientPlayNetworking.send(new CityNetworking.SubmitCodePayload(this.pos, code));
        this.close();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        int cx = this.width / 2;
        int cy = this.height / 2;
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, cx, cy - 48, 0xFFFFFF);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.translatable("screen.citymod.hint"), cx, cy + 48, 0xA0A0A0);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
