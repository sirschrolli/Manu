package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.client.town.WoodButton;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.network.HoldingOrderPayload;
import io.github.sirschrolli.kingdomsatwar.network.HoldingViewPayload;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import io.github.sirschrolli.kingdomsatwar.war.holding.Holdings;
import io.github.sirschrolli.kingdomsatwar.war.holding.StewardKind;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * Das Burgfenster (Teil 10): Ohne Statthalter stehen hier die Bewerber zur Wahl, jeder mit Stärke, Schwäche und Lohn. Sonst links der Statthalter, rechts Stimmung, Steuern, Burgkasse,
 * Burgmannen und das Burgbuch. Im Aufstand: wie viele es sind, wie lange die Burg noch hält und was sie verlangen.
 */
public class HoldingScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int X = 90;
    private static final int W = WIDTH - X - 13;
    private static final int PIC_X = 11;
    private static final int PIC_Y = 34;
    private static final int RED = 0xFFA83224;

    private final HoldingViewPayload view;
    private final Realm realm;
    private long openedAt;
    private int left;
    private int top;
    private int refresh;

    public HoldingScreen(HoldingViewPayload view) {
        this(view, 0L);
    }

    private HoldingScreen(HoldingViewPayload view, long openedAt) {
        super(Component.translatable("gui.kingdomsatwar.holding.title"));
        this.view = view;
        this.realm = Realm.byId(view.realm());
        this.openedAt = openedAt;
    }

    static void open(HoldingViewPayload view) {
        Minecraft minecraft = Minecraft.getInstance();
        // dieselbe Burg noch einmal: ohne dass sich das Fenster neu entfaltet
        minecraft.gui.setScreen(new HoldingScreen(view, minecraft.gui.screen() instanceof HoldingScreen old && old.view.realm().equals(view.realm()) ? old.openedAt : 0L));
    }

    private boolean vacant() {
        return this.view.steward() < 0 && !this.view.revolt();
    }

    private void send(int order, int value) {
        ClientPacketDistributor.sendToServer(new HoldingOrderPayload(this.view.realm(), order, value));
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        if (this.view.revolt()) {
            if (!this.view.led()) {
                this.addRenderableWidget(new WoodButton(this.left + X, this.top + 186, W, 18, Component.translatable("gui.kingdomsatwar.holding.yield"), b -> this.send(Holdings.YIELD, 0))
                        .icon(new ItemStack(Items.BANNER.pick(net.minecraft.world.item.DyeColor.WHITE))).price(this.view.price()));
            }
            return;
        }
        if (this.vacant()) {
            List<HoldingViewPayload.Candidate> all = this.view.candidates();
            int h = all.size() > 4 ? 31 : 38;
            for (int i = 0; i < all.size(); i++) {
                this.addRenderableWidget(new Card(this.left + 12, this.top + 46 + i * (h + 1), WIDTH - 24, h, all.get(i)));
            }
            return;
        }
        int x = this.left + X;
        // die Steuern
        ReignState.Tax[] taxes = ReignState.Tax.values();
        int words = 0;
        for (ReignState.Tax tax : taxes) {
            words += this.font.width(Component.translatable("reign.kingdomsatwar.tax." + tax.id()));
        }
        // (so breit, wie das Wort es braucht: „Erdrückend“ passt sonst nicht hinein)
        float stretch = Math.min(1.0f, (W - 8 - 5 * 6) / (float) Math.max(1, words));
        int spare = Math.max(0, W - 8 - Math.round(words * stretch));
        int at = x;
        for (int i = 0; i < taxes.length; i++) {
            int tax = i;
            int w = i == taxes.length - 1 ? x + W - at : Math.round(this.font.width(Component.translatable("reign.kingdomsatwar.tax." + taxes[i].id())) * stretch) + spare / taxes.length;
            TaxButton one = this.addRenderableWidget(new TaxButton(at, this.top + 70, w, 15, taxes[i], i == this.view.tax(), b -> this.send(Holdings.TAX, tax)));
            one.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.holding.tax.tip", Component.translatable("reign.kingdomsatwar.tax." + taxes[i].id()), signed(taxes[i].mood()))));
            at += w + 2;
        }
        // die Burgkasse
        WoodButton take = this.addRenderableWidget(new WoodButton(x + W - 62, this.top + 91, 62, 16, Component.translatable("gui.kingdomsatwar.holding.take"), b -> this.send(Holdings.TAKE, 0)));
        take.active = this.view.near() && this.view.coffers() > 0;
        if (!this.view.near()) {
            take.setTooltip(Tooltip.create(Component.translatable("holding.kingdomsatwar.order.far")));
        }
        // die Burgmannen
        WoodButton less = this.addRenderableWidget(new WoodButton(x + W - 62, this.top + 112, 30, 16, Component.literal("−"), b -> this.send(Holdings.GUARDS, this.view.guards() - 1)));
        less.active = this.view.guards() > 0;
        WoodButton more = this.addRenderableWidget(new WoodButton(x + W - 30, this.top + 112, 30, 16, Component.literal("+"), b -> this.send(Holdings.GUARDS, this.view.guards() + 1)));
        more.active = this.view.guards() < this.view.maxGuards();
        more.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.holding.guards.tip")));
        // Gutes tun
        int third = (W - 6) / 3;
        WoodButton feast = this.addRenderableWidget(new WoodButton(x, this.top + 134, third, 18, Component.translatable("gui.kingdomsatwar.holding.feast"), b -> this.send(Holdings.FEAST, 0))
                .icon(new ItemStack(Items.CAKE)));
        feast.active = this.view.feastIn() <= 0;
        feast.setTooltip(Tooltip.create(this.view.feastIn() > 0 ? Component.translatable("gui.kingdomsatwar.holding.feast.wait", this.view.feastIn())
                : Component.translatable("gui.kingdomsatwar.holding.feast.tip", Coins.format(27))));
        WoodButton bread = this.addRenderableWidget(new WoodButton(x + third + 3, this.top + 134, third, 18, Component.translatable("gui.kingdomsatwar.holding.bread"), b -> this.send(Holdings.BREAD, 0))
                .icon(new ItemStack(Items.BREAD)));
        bread.active = !this.view.breadGiven() && this.view.near();
        bread.setTooltip(Tooltip.create(Component.translatable(this.view.breadGiven() ? "gui.kingdomsatwar.holding.bread.done" : "gui.kingdomsatwar.holding.bread.tip")));
        WoodButton mend = this.addRenderableWidget(new WoodButton(x + 2 * (third + 3), this.top + 134, third, 18, Component.translatable("gui.kingdomsatwar.holding.mend"), b -> this.send(Holdings.MEND, 0))
                .icon(new ItemStack(Items.BRICKS)));
        mend.active = this.view.mendPrice() > 0;
        mend.setTooltip(Tooltip.create(this.view.mendPrice() > 0 ? Component.translatable("gui.kingdomsatwar.holding.mend.tip", this.view.broken(), Coins.format(this.view.mendPrice()))
                : Component.translatable("gui.kingdomsatwar.holding.mend.whole")));
        this.addRenderableWidget(new WoodButton(this.left + PIC_X, this.top + 188, 68, 16, Component.translatable("gui.kingdomsatwar.holding.dismiss"), b -> this.send(Holdings.DISMISS, 0)));
    }

    @Override
    public void tick() {
        if (++this.refresh >= 60) {                                                          // (die Zahlen bleiben frisch)
            this.refresh = 0;
            this.send(Holdings.VIEW, 0);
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

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    private static String signed(int value) {
        return value > 0 ? "+" + value : value < 0 ? "−" + -value : "±0";
    }

    private static Identifier face(int kind, boolean female) {
        return KingdomsAtWar.id("textures/gui/portrait/steward_" + StewardKind.byNumber(kind).id() + (female ? "_f" : "_m") + ".png");
    }

    /** Das Bildnis eines Statthalters; der alte Herrscher hängt als Wappen im Rahmen. */
    private void face(GuiGraphicsExtractor g, int kind, boolean female, int x, int y, int size) {
        if (StewardKind.byNumber(kind) == StewardKind.LORD) {
            Parchment.item(g, CaptainsScreen.banner(this.realm), x + size / 8, y + size / 10, size / 21.0f);
        } else {
            g.blit(RenderPipelines.GUI_TEXTURED, face(kind, female), x, y, 0.0f, 0.0f, size, size, size, size);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            super.extractRenderState(g, mouseX, mouseY, a);
            ArmyWidgets.header(g, this.font, this.left, this.top, CaptainsScreen.banner(this.realm), Component.translatable("gui.kingdomsatwar.holding.of", this.realm.shortName()).withStyle(ChatFormatting.BOLD),
                    Component.translatable(this.view.revolt() ? "gui.kingdomsatwar.holding.state.revolt" : this.vacant() ? "gui.kingdomsatwar.holding.state.vacant" : "gui.kingdomsatwar.holding.state.held"), null, true);
            if (this.vacant()) {
                g.text(this.font, Component.translatable("gui.kingdomsatwar.holding.choose").withStyle(ChatFormatting.BOLD), this.left + 14, this.top + 34, ArmyWidgets.LABEL, false);
                return;
            }
            this.steward(g);
            if (this.view.revolt()) {
                this.revolt(g);
            } else {
                this.numbers(g);
            }
        } finally {
            UiMotion.end(g);
        }
    }

    /** Links: wer die Burg verwaltet, was er kann und was nicht. */
    private void steward(GuiGraphicsExtractor g) {
        int x = this.left + PIC_X;
        int y = this.top + PIC_Y;
        ArmyWidgets.portrait(g, x, y);
        int under = y + 100;
        if (this.view.steward() < 0) {
            Parchment.item(g, CaptainsScreen.banner(this.realm), x + 12, y + 22, 2.8f);
            for (FormattedCharSequence line : this.font.split(this.view.name().copy().withStyle(ChatFormatting.BOLD), 76)) {
                g.text(this.font, line, x - 1, under, ArmyWidgets.LABEL, false);
                under += 10;
            }
            for (FormattedCharSequence line : this.font.split(Component.translatable("gui.kingdomsatwar.holding.led").withStyle(ChatFormatting.ITALIC), 74)) {
                g.text(this.font, line, x, under, ArmyWidgets.MUTED, false);
                under += 10;
            }
            return;
        }
        this.face(g, this.view.steward(), this.view.female(), x + 3, y + 17, 62);
        g.fill(x + 3, y + 3, x + 65, y + 17, 0xFF5C5440);
        g.fill(x + 3, y + 79, x + 65, y + 93, 0xFF9E8C64);
        String id = StewardKind.byNumber(this.view.steward()).id();
        for (FormattedCharSequence line : this.font.split(this.view.name().copy().withStyle(ChatFormatting.BOLD), 76)) {
            g.text(this.font, line, x - 1, under, ArmyWidgets.LABEL, false);
            under += 10;
        }
        under += 1;
        for (String part : new String[] {".short_pro", ".short_con"}) {
            for (FormattedCharSequence line : this.font.split(Component.translatable("steward.kingdomsatwar." + id + part), 78)) {
                if (under < this.top + 184) {
                    g.text(this.font, line, x - 1, under, part.endsWith("pro") ? ArmyWidgets.GOOD : ArmyWidgets.BAD, false);
                }
                under += 9;
            }
        }
    }

    private void numbers(GuiGraphicsExtractor g) {
        int x = this.left + X;
        int y = this.top + 34;
        // die Stimmung
        int mood = this.view.mood();
        g.text(this.font, Component.translatable("gui.kingdomsatwar.holding.mood").withStyle(ChatFormatting.BOLD), x, y, ArmyWidgets.LABEL, false);
        Component day = Component.translatable("gui.kingdomsatwar.holding.mood.day", mood, signed(this.view.trend()));
        g.text(this.font, day, x + W - this.font.width(day), y, this.view.trend() < 0 ? ArmyWidgets.BAD : this.view.trend() > 0 ? ArmyWidgets.GOOD : ArmyWidgets.MUTED, false);
        Parchment.bar(g, x, y + 11, W, 7, mood / 100.0f, mood >= 60 ? 0xFF6E9A3A : mood >= Holdings.UNREST ? 0xFFC99A2E : 0xFFB03A2A);
        int mark = x + 1 + Math.round((W - 2) * Holdings.UNREST / 100.0f);
        g.fill(mark, y + 10, mark + 1, y + 19, 0xC03A2413);
        // die Steuern
        g.text(this.font, Component.translatable("gui.kingdomsatwar.holding.tax").withStyle(ChatFormatting.BOLD), x, y + 24, ArmyWidgets.LABEL, false);
        if (this.view.danger() > 0) {
            Component danger = Component.translatable("gui.kingdomsatwar.holding.danger", this.view.danger());
            g.text(this.font, danger, x + W - this.font.width(danger), y + 24, RED, false);
        }
        // die Burgkasse
        y = this.top + 91;
        Parchment.item(g, new ItemStack(Items.CHEST), x, y, 1.0f);
        Parchment.price(g, this.font, x + 20, y - 2, this.view.coffers(), ArmyWidgets.LABEL);
        Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.holding.coffers", this.view.income(), this.view.costs()), x + 20, y + 10, W - 86, ArmyWidgets.MUTED);
        // die Burgmannen
        y = this.top + 112;
        Parchment.item(g, new ItemStack(Items.IRON_HELMET), x, y, 1.0f);
        Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.holding.guards", this.view.guards(), this.view.maxGuards()).withStyle(ChatFormatting.BOLD), x + 20, y, W - 86, ArmyWidgets.LABEL);
        Parchment.fitted(g, this.font, this.view.men() < this.view.guards() ? Component.translatable("gui.kingdomsatwar.holding.guards.coming", this.view.guards() - this.view.men())
                : Component.translatable("gui.kingdomsatwar.holding.guards.pay"), x + 20, y + 10, W - 86, ArmyWidgets.MUTED);
        // das Burgbuch
        y = this.top + 157;
        Parchment.hLine(g, x, y, W);
        y += 5;
        for (Component note : this.view.notes()) {
            if (y > this.top + 198) {
                break;
            }
            Parchment.fitted(g, this.font, note, x, y, W, ArmyWidgets.MUTED);
            y += 10;
        }
    }

    private void revolt(GuiGraphicsExtractor g) {
        int x = this.left + X;
        int y = this.top + 34;
        g.text(this.font, Component.translatable(this.view.led() ? "gui.kingdomsatwar.holding.betrayed" : "gui.kingdomsatwar.holding.revolt").withStyle(ChatFormatting.BOLD), x, y, RED, false);
        y += 13;
        for (FormattedCharSequence line : this.font.split(Component.translatable(this.view.led() ? "gui.kingdomsatwar.holding.betrayed.desc" : "gui.kingdomsatwar.holding.revolt.desc"), W)) {
            g.text(this.font, line, x, y, ArmyWidgets.LABEL, false);
            y += 10;
        }
        y += 5;
        Component count = Component.translatable("gui.kingdomsatwar.holding.rebels", this.view.standing(), this.view.strength());
        g.text(this.font, count, x, y, ArmyWidgets.LABEL, false);
        Parchment.bar(g, x, y + 11, W, 7, Mth.clamp(this.view.standing() / (float) Math.max(1, this.view.strength()), 0.0f, 1.0f), 0xFFB03A2A);
        y += 24;
        int minutes = Math.max(1, Mth.ceil(this.view.left() / 1200.0f));
        Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.holding.left", minutes), x, y, W, minutes < 15 ? RED : ArmyWidgets.LABEL);
        Parchment.bar(g, x, y + 11, W, 7, Mth.clamp(this.view.left() / 48_000.0f, 0.0f, 1.0f), 0xFFC99A2E);
        y += 24;
        Parchment.hLine(g, x, y, W);
        y += 5;
        if (this.view.led()) {
            for (FormattedCharSequence line : this.font.split(Component.translatable("gui.kingdomsatwar.holding.betrayed.fate"), W)) {
                g.text(this.font, line, x, y, ArmyWidgets.LABEL, false);
                y += 10;
            }
            return;
        }
        g.text(this.font, Component.translatable("gui.kingdomsatwar.holding.demands").withStyle(ChatFormatting.BOLD), x, y, ArmyWidgets.LABEL, false);
        y += 11;
        Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.holding.demand.tax"), x + 4, y, W - 4, ArmyWidgets.LABEL);
        if (this.view.out()) {
            Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.holding.demand.steward"), x + 4, y + 10, W - 4, ArmyWidgets.LABEL);
        }
    }

    // =====================================================================================
    // Knöpfe
    // =====================================================================================

    /** Eine Steuerstufe; die geltende ist ausgefüllt. */
    private final class TaxButton extends Button {
        private final ReignState.Tax tax;
        private final boolean now;

        TaxButton(int x, int y, int w, int h, ReignState.Tax tax, boolean now, OnPress press) {
            super(x, y, w, h, Component.translatable("reign.kingdomsatwar.tax." + tax.id()), press, DEFAULT_NARRATION);
            this.tax = tax;
            this.now = now;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            Parchment.card(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.isHovered(), this.now);
            Component text = Component.translatable("reign.kingdomsatwar.tax." + this.tax.id());
            int w = Math.min(this.getWidth() - 4, HoldingScreen.this.font.width(text));
            Parchment.fitted(g, HoldingScreen.this.font, this.now ? text.copy().withStyle(ChatFormatting.BOLD) : text, this.getX() + (this.getWidth() - w) / 2, this.getY() + 4, this.getWidth() - 4,
                    this.now ? 0xFF5A3608 : ArmyWidgets.LABEL);
        }
    }

    /** Ein Bewerber. */
    private final class Card extends Button {
        private final HoldingViewPayload.Candidate who;

        Card(int x, int y, int w, int h, HoldingViewPayload.Candidate who) {
            super(x, y, w, h, who.name(), b -> HoldingScreen.this.send(Holdings.APPOINT, who.kind()), DEFAULT_NARRATION);
            this.who = who;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            boolean hover = this.isHovered() || this.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard();
            Parchment.card(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), hover, false);
            int size = this.getHeight() - 6;
            g.fill(this.getX() + 2, this.getY() + 2, this.getX() + size + 4, this.getY() + size + 4, 0xFF5A4126);
            g.fill(this.getX() + 3, this.getY() + 3, this.getX() + size + 3, this.getY() + size + 3, 0xFF9E8C64);
            HoldingScreen.this.face(g, this.who.kind(), this.who.female(), this.getX() + 3, this.getY() + 3, size);
            StewardKind kind = StewardKind.byNumber(this.who.kind());
            int x = this.getX() + size + 10;
            int w = this.getWidth() - size - 16;
            int gap = this.getHeight() > 34 ? 11 : 9;
            int y = this.getY() + (this.getHeight() > 34 ? 4 : 3);
            g.text(HoldingScreen.this.font, this.who.name().copy().withStyle(ChatFormatting.BOLD), x, y, hover ? 0xFF7A3E08 : ArmyWidgets.LABEL, false);
            if (kind.wage() > 0) {
                int pay = Parchment.priceWidth(HoldingScreen.this.font, kind.wage());
                Parchment.price(g, HoldingScreen.this.font, this.getX() + this.getWidth() - pay - 6, y - 1, kind.wage(), ArmyWidgets.LABEL);
            }
            Parchment.fitted(g, HoldingScreen.this.font, Component.translatable("steward.kingdomsatwar." + kind.id() + ".pro"), x, y + gap, w, ArmyWidgets.GOOD);
            Parchment.fitted(g, HoldingScreen.this.font, Component.translatable("steward.kingdomsatwar." + kind.id() + ".con"), x, y + 2 * gap, w, ArmyWidgets.BAD);
        }
    }
}
