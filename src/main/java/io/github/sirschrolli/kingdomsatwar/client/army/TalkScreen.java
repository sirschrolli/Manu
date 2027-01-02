package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.network.TalkAnswerPayload;
import io.github.sirschrolli.kingdomsatwar.network.TalkPayload;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Ein Gespräch (seit 2.0): Links steht, mit wem man spricht, rechts, was sie sagt, darunter, was man antworten kann – mit dem Preis, wenn es etwas kostet. Antwortet die Figur, geht es im
 * selben Fenster weiter.
 */
public class TalkScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int TOP = 34;
    private static final int TEXT_X = 90;
    private static final int TEXT_W = WIDTH - TEXT_X - 12;
    private static final int CARD_H = 21;

    private final TalkPayload view;
    private long openedAt;
    /** Seit wann dieser Text dasteht: Er erscheint Zeichen für Zeichen. */
    private final long saidAt = Util.getMillis();
    private int left;
    private int top;

    public TalkScreen(TalkPayload view) {
        super(view.title());
        this.view = view;
    }

    static void open(TalkPayload view) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof TalkScreen old && old.view.entity() == view.entity()) {
            TalkScreen next = new TalkScreen(view);
            next.openedAt = old.openedAt;
            minecraft.gui.setScreen(next);
        } else if (minecraft.gui.screen() == null) {
            minecraft.gui.setScreen(new TalkScreen(view));
        }
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        int count = this.view.choices().size();
        int y = this.top + HEIGHT - 10 - count * (CARD_H + 3);
        for (int i = 0; i < count; i++) {
            this.addRenderableWidget(new Choice(this.left + TEXT_X, y + i * (CARD_H + 3), i, this.view.choices().get(i)));
        }
    }

    private @Nullable LivingEntity who() {
        return this.minecraft.level != null && this.minecraft.level.getEntity(this.view.entity()) instanceof LivingEntity who ? who : null;
    }

    /** Eine Antwort, und rechts, was sie kostet. */
    private final class Choice extends Button {
        private final int price;

        Choice(int x, int y, int option, TalkPayload.Choice choice) {
            super(x, y, TEXT_W, CARD_H, choice.text(), b -> ClientPacketDistributor.sendToServer(new TalkAnswerPayload(TalkScreen.this.view.entity(), option)), DEFAULT_NARRATION);
            this.price = choice.price();
            this.active = choice.open();
            if (!this.active && this.price > TalkScreen.this.view.purse()) {
                this.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.court.poor")));
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            boolean hover = this.active && (this.isHovered() || this.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard());
            Parchment.card(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), hover, false);
            int cost = this.price > 0 ? Parchment.priceWidth(TalkScreen.this.font, this.price) + 10 : 0;
            int ink = !this.active ? 0xFF9A8A70 : hover ? 0xFF7A3E08 : ArmyWidgets.LABEL;
            // (ohne die Farben im Text: Silber und Gold könnte auf dem Pergament niemand lesen)
            List<FormattedCharSequence> lines = TalkScreen.this.font.split(Component.literal(this.getMessage().getString()), this.getWidth() - 14 - cost);
            int count = Math.min(2, lines.size());
            int y = this.getY() + (this.getHeight() - count * 9) / 2 + 1;
            for (int i = 0; i < count; i++) {
                g.text(TalkScreen.this.font, lines.get(i), this.getX() + 7, y + i * 9, ink, false);
            }
            if (this.price > 0) {
                Parchment.price(g, TalkScreen.this.font, this.getX() + this.getWidth() - 5 - Parchment.priceWidth(TalkScreen.this.font, this.price), this.getY() + 6, this.price,
                        this.active ? ArmyWidgets.LABEL : ArmyWidgets.BAD);
            }
        }
    }

    // =====================================================================================
    // Das Fenster
    // =====================================================================================

    @Override
    public void tick() {
        LivingEntity who = this.who();
        double reach = who instanceof TalkPayload.Partner partner ? partner.reach() : 8.0;
        if (who == null || this.minecraft.player == null || who.distanceToSqr(this.minecraft.player) > reach * reach) {
            this.onClose();
        }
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
            ArmyWidgets.header(g, this.font, this.left, this.top, this.view.icon(), this.title.copy().withStyle(ChatFormatting.BOLD), this.view.role(), null, true);
            int x = this.left + 12;
            int y = this.top + TOP;
            ArmyWidgets.portrait(g, x, y);
            LivingEntity who = this.who();
            if (who != null) {
                InventoryScreen.extractEntityInInventoryFollowsMouse(g, x + 4, y + 4, x + 64, y + 92, 35, 0.05f, mouseX, mouseY, who);
            }
            this.centred(g, Component.literal(this.view.name().getString()).withStyle(ChatFormatting.BOLD), x + 34, y + 99, 72);
            this.said(g);
        } finally {
            UiMotion.end(g);
        }
    }

    private void centred(GuiGraphicsExtractor g, Component text, int x, int y, int width) {
        int w = Math.min(width, this.font.width(text));
        Parchment.fitted(g, this.font, text, x - w / 2, y, width, ArmyWidgets.LABEL);
    }

    /** Was sie sagt, erscheint nach und nach, als spräche sie es gerade. */
    private void said(GuiGraphicsExtractor g) {
        List<FormattedCharSequence> lines = this.font.split(Component.literal(this.view.text().getString()).withStyle(ChatFormatting.ITALIC), TEXT_W);
        int room = Math.max(1, (HEIGHT - 10 - this.view.choices().size() * (CARD_H + 3) - 40) / 10);
        int left = (int) ((Util.getMillis() - this.saidAt) / 14L);
        for (int i = 0; i < Math.min(room, lines.size()) && left > 0; i++) {
            FormattedCharSequence line = lines.get(i);
            int[] length = {0};
            line.accept((index, style, code) -> {
                length[0]++;
                return true;
            });
            int keep = left;
            FormattedCharSequence shown = keep >= length[0] ? line : sink -> {
                int[] n = {0};
                return line.accept((index, style, code) -> n[0]++ < keep && sink.accept(index, style, code));
            };
            g.text(this.font, shown, this.left + TEXT_X, this.top + 38 + i * 10, ArmyWidgets.LABEL, false);
            left -= length[0];
        }
    }
}
