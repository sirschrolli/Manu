package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.network.FallenBookPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Honour;
import io.github.sirschrolli.kingdomsatwar.war.honour.Deed;
import io.github.sirschrolli.kingdomsatwar.war.honour.FallenBook;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

/** Das Buch der Gefallenen am Ehrenmal (seit 2.0, Teil 10): alle Namen, ihre Orden, der Tag und wie es geschah. */
public class FallenScreen extends Screen {
    private static final int ROW = 25;
    private static final int SEEN = 6;

    private final FallenBookPayload book;
    private long openedAt;
    private int left;
    private int top;
    private float scroll;
    private float shown;

    public FallenScreen(FallenBookPayload book) {
        super(Component.translatable("gui.kingdomsatwar.fallen.title"));
        this.book = book;
    }

    static void open(FallenBookPayload book) {
        Minecraft.getInstance().gui.setScreen(new FallenScreen(book));
    }

    static Identifier medal(Deed deed) {
        return KingdomsAtWar.id("textures/gui/medal/" + deed.id() + ".png");
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - ArmyWidgets.WIDTH) / 2;
        this.top = (this.height - ArmyWidgets.HEIGHT) / 2;
    }

    private int overflow() {
        return Math.max(0, this.book.men().size() * ROW - SEEN * ROW);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        this.scroll = Mth.clamp(this.scroll - (float) scrollY * ROW, 0.0f, this.overflow());
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.minecraft.options.keyInventory.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        ArmyWidgets.window(g, this.left, this.top);
        UiMotion.end(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            super.extractRenderState(g, mouseX, mouseY, a);
            ArmyWidgets.header(g, this.font, this.left, this.top, new ItemStack(Honour.MEMORIAL_TABLET.get()), this.title.copy().withStyle(ChatFormatting.BOLD),
                    Component.translatable(this.book.total() == 1 ? "gui.kingdomsatwar.fallen.one" : "gui.kingdomsatwar.fallen.count", this.book.total()), null, true);
            int x = this.left + 14;
            int w = ArmyWidgets.WIDTH - 28;
            if (this.book.men().isEmpty()) {
                int y = this.top + 84;
                for (FormattedCharSequence line : this.font.split(Component.translatable("gui.kingdomsatwar.fallen.none"), w - 40)) {
                    g.text(this.font, line, this.left + (ArmyWidgets.WIDTH - this.font.width(line)) / 2, y, ArmyWidgets.MUTED, false);
                    y += 11;
                }
                return;
            }
            this.shown += (this.scroll - this.shown) * Math.min(1.0f, 0.35f + 0.1f * a);
            int y0 = this.top + 34;
            int h = SEEN * ROW;
            g.enableScissor(this.left + 10, y0, this.left + ArmyWidgets.WIDTH - 10, y0 + h);
            List<FallenBook.Fallen> men = this.book.men();
            for (int i = 0; i < men.size(); i++) {
                int y = y0 + i * ROW - Math.round(this.shown);
                if (y > y0 - ROW && y < y0 + h) {
                    this.row(g, men.get(i), x, y, w);
                }
            }
            g.disableScissor();
            if (this.overflow() > 0) {
                int bar = Math.max(14, h * h / (men.size() * ROW));
                int at = y0 + Math.round((h - bar) * this.shown / this.overflow());
                g.fill(this.left + ArmyWidgets.WIDTH - 13, y0, this.left + ArmyWidgets.WIDTH - 11, y0 + h, 0x40381F0C);
                g.fill(this.left + ArmyWidgets.WIDTH - 13, at, this.left + ArmyWidgets.WIDTH - 11, at + bar, 0xFF8A5A2C);
            }
            Component foot = Component.translatable("gui.kingdomsatwar.fallen.flowers");
            Parchment.fitted(g, this.font, foot, this.left + 14, this.top + ArmyWidgets.HEIGHT - 21, w, ArmyWidgets.MUTED);
        } finally {
            UiMotion.end(g);
        }
    }

    private void row(GuiGraphicsExtractor g, FallenBook.Fallen man, int x, int y, int w) {
        Parchment.card(g, x, y, w - 4, ROW - 2, false, false);
        Component day = Component.translatable("gui.kingdomsatwar.fallen.day", man.day());
        int dw = this.font.width(day);
        g.text(this.font, day, x + w - dw - 10, y + 3, ArmyWidgets.MUTED, false);
        int right = x + w - dw - 13;
        for (Deed deed : Deed.of(man.medals()).reversed()) {
            right -= 13;
            g.blit(RenderPipelines.GUI_TEXTURED, medal(deed), right, y + 1, 0.0f, 0.0f, 12, 12, 12, 12);
        }
        Parchment.fitted(g, this.font, man.name().copy().withStyle(ChatFormatting.BOLD), x + 6, y + 3, right - x - 10, man.medals() != 0 ? 0xFF8A5A08 : ArmyWidgets.LABEL);
        Parchment.fitted(g, this.font, man.how(), x + 6, y + 13, w - 18, ArmyWidgets.MUTED);
    }
}
