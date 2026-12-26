package io.github.sirschrolli.kingdomsatwar.client.group;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Ein goldgefasstes Kästchen mit Häkchen und Text daneben (seit 1.0 Beta 17, für die Fenster beim Start der Welt). */
final class LobbyCheck extends AbstractButton {
    private static final Identifier BOX = KingdomsAtWar.id("lobby/check");
    private static final Identifier BOX_ON = KingdomsAtWar.id("lobby/check_on");
    private static final float SCALE = 0.85f;

    private final Consumer<Boolean> changed;
    private boolean on;

    LobbyCheck(int x, int y, Component label, boolean on, Consumer<Boolean> changed) {
        super(x, y, width(label), 11, label);
        this.on = on;
        this.changed = changed;
    }

    /** So breit ist ein Kästchen mit diesem Text. */
    static int width(Component label) {
        return 15 + (int) Math.ceil(Minecraft.getInstance().font.width(label) * SCALE);
    }

    boolean on() {
        return this.on;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        this.on = !this.on;
        this.changed.accept(this.on);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        boolean hover = this.isHovered() || this.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
        float glow = UiMotion.hover(this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.active && hover);
        if (glow > 0.01f) {
            HeroGui.light(g, HeroGui.GLOW, this.getX() + 5.5f, this.getY() + 5.5f, 26.0f, 0.0f, HeroGui.GOLD, 0.4f * glow);
        }
        g.blitSprite(RenderPipelines.GUI_TEXTURED, this.on ? BOX_ON : BOX, this.getX(), this.getY(), 11, 11, this.active ? 0xFFFFFFFF : 0xFFB0A8BC);
        Font font = Minecraft.getInstance().font;
        int color = this.active ? UiMotion.mix(HeroGui.TEXT, 0xFFFFE7A0, glow) : HeroGui.MUTED;
        GroupHud.small(g, font, this.getMessage(), this.getX() + 15, this.getY() + 2.5f, SCALE, color);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
