package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.client.town.WoodButton;
import io.github.sirschrolli.kingdomsatwar.court.Court;
import io.github.sirschrolli.kingdomsatwar.court.CourtierEntity;
import io.github.sirschrolli.kingdomsatwar.court.Nobles;
import io.github.sirschrolli.kingdomsatwar.court.Trials;
import io.github.sirschrolli.kingdomsatwar.network.CourtAnswerPayload;
import io.github.sirschrolli.kingdomsatwar.network.CourtViewPayload;
import io.github.sirschrolli.kingdomsatwar.registry.ModBlocks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import org.jspecify.annotations.Nullable;

/**
 * Audienz und Gericht (seit 2.0): Links steht, wer vor dem Thron steht, rechts seine Bitte und darunter die Antworten; nach der Antwort, was daraus wird. Vor Gericht stehen Kläger und
 * Angeklagter einander gegenüber, dazwischen das, was gerade gesagt wird; darunter drei Zeugen und die vier Urteile. Wer das Fenster schließt, kann den Gast wieder ansprechen.
 */
public class CourtScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int TOP = 34;
    private static final int TEXT_X = 90;
    private static final int TEXT_W = WIDTH - TEXT_X - 12;
    private static final int CARD_H = 25;
    private static final int TALK_X = 86;
    private static final int TALK_W = WIDTH - 2 * TALK_X;

    private final CourtViewPayload view;
    private long openedAt;
    private int left;
    private int top;
    /** Vor Gericht: wessen Worte in der Mitte stehen (−1: Klage und Verteidigung, sonst der Zeuge). */
    private int speaker = -1;

    public CourtScreen(CourtViewPayload view) {
        super(Component.translatable("gui.kingdomsatwar.court.title"));
        this.view = view;
    }

    private CourtScreen(CourtViewPayload view, long openedAt, int speaker) {
        this(view);
        this.openedAt = openedAt;
        this.speaker = speaker;
    }

    static void open(CourtViewPayload view) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof CourtScreen old && old.view.id().equals(view.id()) && old.view.trial() == view.trial()) {
            int heard = view.asked() & ~old.view.asked();
            minecraft.gui.setScreen(new CourtScreen(view, old.openedAt, heard != 0 ? Integer.numberOfTrailingZeros(heard) : old.speaker));
            return;
        }
        if (view.answer() >= 0 && !(minecraft.gui.screen() instanceof CourtScreen)) {
            minecraft.gui.setScreen(new CourtScreen(view));
            return;
        }
        if (minecraft.gui.screen() == null || minecraft.gui.screen() instanceof CourtScreen) {
            minecraft.gui.setScreen(new CourtScreen(view));
        }
    }

    private static void send(int kind, int value) {
        ClientPacketDistributor.sendToServer(new CourtAnswerPayload(kind, value));
    }

    private String key() {
        return "court.kingdomsatwar." + (this.view.trial() ? "trial." : "plea.") + this.view.id();
    }

    private Component text(String suffix) {
        return Component.translatable(this.key() + suffix, this.view.args().toArray());
    }

    private boolean answered() {
        return this.view.answer() >= 0;
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        if (this.answered()) {
            int x = this.view.trial() ? this.left + WIDTH / 2 - 80 : this.left + TEXT_X;
            int w = this.view.trial() ? 160 : TEXT_W;
            this.addRenderableWidget(new WoodButton(x, this.top + 190, w, 18, Component.translatable(this.view.waiting() > 0 ? "gui.kingdomsatwar.court.next" : "gui.kingdomsatwar.court.close"), b -> {
                send(Court.NEXT, 0);
                this.onClose();
            }));
            return;
        }
        if (this.view.trial()) {
            this.initTrial();
            return;
        }
        int options = Court.options(this.view.id());
        int y = this.top + 184 - options * (CARD_H + 3) + 3 + 22;
        for (int i = 0; i < options; i++) {
            this.addRenderableWidget(new Choice(this.left + TEXT_X, y + i * (CARD_H + 3), i));
        }
    }

    private void initTrial() {
        Trials.Trial trial = Trials.of(this.view.id());
        int open = Trials.QUESTIONS - Integer.bitCount(this.view.asked());
        int w = (WIDTH - 24 - 8) / 3;
        for (int i = 0; trial != null && i < trial.witnesses().size(); i++) {
            this.addRenderableWidget(new Witness(this.left + 12 + i * (w + 4), this.top + 152, w, i, trial.witnesses().get(i), open > 0));
        }
        int v = (WIDTH - 24 - 12) / 4;
        for (int i = Trials.FINE; i <= Trials.ACQUIT; i++) {
            int verdict = i;
            WoodButton button = this.addRenderableWidget(new WoodButton(this.left + 12 + i * (v + 4), this.top + 191, v, 18, Component.translatable("gui.kingdomsatwar.court.verdict." + i),
                    b -> send(Court.JUDGE, verdict)));
            button.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.court.verdict." + i + ".tip")));
        }
    }

    // =====================================================================================
    // Die Karten
    // =====================================================================================

    /** Eine Antwort: was der Graf sagt, und rechts, was es kostet. */
    private final class Choice extends Button {
        private final int option;
        private final int price;

        Choice(int x, int y, int option) {
            super(x, y, TEXT_W, CARD_H, CourtScreen.this.text("." + (option + 1)), b -> send(Court.CHOOSE, option), DEFAULT_NARRATION);
            this.option = option;
            this.price = option == 0 && CourtScreen.this.view.price() > 0 ? CourtScreen.this.view.price() : Math.max(0, -Court.coins(CourtScreen.this.view.id(), option));
            if (this.price > CourtScreen.this.view.purse()) {
                this.active = false;
                this.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.court.poor")));
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            boolean hover = this.active && (this.isHovered() || this.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard());
            Parchment.card(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), hover, false);
            int room = this.price > 0 ? Parchment.priceWidth(CourtScreen.this.font, this.price) + 10 : 0;
            int ink = !this.active ? 0xFF9A8A70 : hover ? 0xFF7A3E08 : ArmyWidgets.LABEL;
            say(g, CourtScreen.this, this.getMessage(), this.getX() + 7, this.getY(), this.getWidth() - 14 - room, this.getHeight(), ink);
            if (this.price > 0) {
                Parchment.price(g, CourtScreen.this.font, this.getX() + this.getWidth() - 5 - Parchment.priceWidth(CourtScreen.this.font, this.price), this.getY() + 8, this.price,
                        this.active ? ArmyWidgets.LABEL : ArmyWidgets.BAD);
            }
        }
    }

    /** Ein Zeuge: sein Gesicht und wer er ist; wer schon gesprochen hat, lässt sich noch einmal nachlesen. */
    private final class Witness extends Button {
        private final int number;
        private final Identifier picture;
        private final boolean heard;

        Witness(int x, int y, int w, int number, Trials.Who who, boolean free) {
            super(x, y, w, 26, Component.translatable(CourtScreen.this.key() + ".w" + (number + 1) + ".who"), b -> {}, DEFAULT_NARRATION);
            this.number = number;
            this.picture = KingdomsAtWar.id("textures/gui/portrait/" + who.trade() + (who.female() ? "_f" : "_m") + ".png");
            this.heard = (CourtScreen.this.view.asked() >> number & 1) != 0;
            this.active = this.heard || free;
        }

        @Override
        public void onPress(net.minecraft.client.input.InputWithModifiers input) {
            if (this.heard) {
                CourtScreen.this.speaker = CourtScreen.this.speaker == this.number ? -1 : this.number;
            } else {
                send(Court.ASK, this.number);
            }
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
            boolean hover = this.active && (this.isHovered() || this.isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard());
            boolean talks = CourtScreen.this.speaker == this.number;
            Parchment.card(g, this.getX(), this.getY(), this.getWidth(), this.getHeight(), hover, talks);
            g.fill(this.getX() + 3, this.getY() + 3, this.getX() + 23, this.getY() + 23, 0xFF5A4126);
            g.blit(RenderPipelines.GUI_TEXTURED, this.picture, this.getX() + 4, this.getY() + 4, 8.0f, 2.0f, 18, 18, 48, 48, 64, 64);
            if (!this.active) {
                g.fill(this.getX() + 4, this.getY() + 4, this.getX() + 22, this.getY() + 22, 0x90E9D9B0);
            }
            say(g, CourtScreen.this, this.getMessage(), this.getX() + 27, this.getY(), this.getWidth() - 31, this.getHeight(),
                    !this.active ? 0xFF9A8A70 : talks ? 0xFF5A3608 : hover ? 0xFF7A3E08 : ArmyWidgets.LABEL);
        }
    }

    /** Ein oder zwei Zeilen, in der Mitte der Höhe. */
    private static void say(GuiGraphicsExtractor g, CourtScreen screen, Component text, int x, int y, int width, int height, int color) {
        List<FormattedCharSequence> lines = screen.font.split(text, width);
        int count = Math.min(2, lines.size());
        int at = y + (height - count * 10) / 2 + 1;
        for (int i = 0; i < count; i++) {
            g.text(screen.font, lines.get(i), x, at + i * 10, color, false);
        }
    }

    // =====================================================================================
    // Das Fenster
    // =====================================================================================

    @Override
    public void tick() {
        if (this.minecraft.player == null || this.minecraft.level == null || this.view.first() > 0 && !(this.minecraft.level.getEntity(this.view.first()) instanceof CourtierEntity)) {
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
            int waiting = this.view.waiting();
            Component side = waiting == 0 ? Component.translatable("gui.kingdomsatwar.court.last") : waiting == 1 ? Component.translatable("gui.kingdomsatwar.court.waiting.one")
                    : Component.translatable("gui.kingdomsatwar.court.waiting", waiting);
            Component title = this.view.trial() ? Component.translatable("gui.kingdomsatwar.court.trial", this.text("")) : this.title;
            ArmyWidgets.header(g, this.font, this.left, this.top, this.view.trial() ? new ItemStack(Items.WRITABLE_BOOK) : new ItemStack(ModBlocks.THRONE.get()),
                    title.copy().withStyle(ChatFormatting.BOLD), side, null, true);
            if (this.view.trial()) {
                this.trial(g, mouseX, mouseY);
            } else {
                this.plea(g, mouseX, mouseY);
            }
        } finally {
            UiMotion.end(g);
        }
    }

    /** Wer da steht, im Rahmen; darunter sein Name und was er ist. */
    private void portrait(GuiGraphicsExtractor g, int x, int id, String name, Component what, int mouseX, int mouseY) {
        int y = this.top + TOP;
        ArmyWidgets.portrait(g, x, y);
        if (this.minecraft.level != null && this.minecraft.level.getEntity(id) instanceof CourtierEntity who) {
            boolean small = who.trade().equals("child");
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, x + 4, y + 4, x + 64, y + 92, small ? 29 : 35, small ? 0.16f : 0.05f, mouseX, mouseY, who);
        }
        this.centred(g, Component.literal(name).withStyle(ChatFormatting.BOLD), x + 34, y + 98, 72, ArmyWidgets.LABEL);
        this.centred(g, what, x + 34, y + 108, 72, ArmyWidgets.MUTED);
    }

    private void centred(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        int w = Math.min(width, this.font.width(text));
        Parchment.fitted(g, this.font, text, x - w / 2, y, width, color);
    }

    private int lines(GuiGraphicsExtractor g, Component text, int x, int y, int width, int most, int color) {
        List<FormattedCharSequence> lines = this.font.split(text, width);
        for (int i = 0; i < Math.min(most, lines.size()); i++) {
            g.text(this.font, lines.get(i), x, y + i * 10, color, false);
        }
        return y + Math.min(most, lines.size()) * 10;
    }

    private Component trade() {
        if (!this.view.house().isEmpty()) {
            return Component.translatable("noble.kingdomsatwar.full", Nobles.house(this.view.house()).title());
        }
        return Component.translatable("court.kingdomsatwar.trade." + this.view.trade() + (this.view.female() ? ".female" : ""));
    }

    private void plea(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = this.left + TEXT_X;
        this.portrait(g, this.left + 12, this.view.first(), this.view.name(), this.trade(), mouseX, mouseY);
        if (!this.view.house().isEmpty() && this.minecraft.level != null) {
            NobleScreen.crest(g, this.minecraft.level.registryAccess(), this.view.house(), this.left + 15, this.top + TOP + 118, 2.6f);
        }
        int y = this.lines(g, this.text("").copy().withStyle(ChatFormatting.ITALIC), x, this.top + 37, TEXT_W, 7, ArmyWidgets.LABEL);
        if (!this.answered()) {
            return;
        }
        // die Antwort, und was daraus wird
        y += 5;
        Parchment.hLine(g, x, y, TEXT_W);
        y += 6;
        String key = "." + (this.view.answer() + 1);
        y = this.lines(g, Component.literal("„").append(this.text(key)).append("“").withStyle(ChatFormatting.BOLD), x, y, TEXT_W, 2, 0xFF7A3E08) + 4;
        this.lines(g, this.text(key + ".then"), x, y, TEXT_W, 5, ArmyWidgets.LABEL);
        this.gains(g, x, this.top + 176, TEXT_W, false);
    }

    private void trial(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x0 = this.left;
        int y0 = this.top;
        this.portrait(g, x0 + 12, this.view.first(), this.view.name(), Component.translatable("gui.kingdomsatwar.court.accuser"), mouseX, mouseY);
        this.portrait(g, x0 + WIDTH - 12 - 68, this.view.second(), this.view.other(), Component.translatable("gui.kingdomsatwar.court.accused"), mouseX, mouseY);
        int x = x0 + TALK_X;
        int y = y0 + 36;
        if (this.answered()) {
            this.centred(g, Component.translatable("gui.kingdomsatwar.court.truth").withStyle(ChatFormatting.BOLD), x0 + WIDTH / 2, y + 2, TALK_W, 0xFF7A3E08);
            this.lines(g, this.text(".truth"), x, y + 16, TALK_W, 9, ArmyWidgets.LABEL);
            Trials.Trial trial = Trials.of(this.view.id());
            String kind = trial == null || !trial.guilty() ? "innocent." : trial.need() ? "need." : "guilty.";
            Parchment.hLine(g, x0 + 12, y0 + 152, WIDTH - 24);
            int at = y0 + 156;
            List<FormattedCharSequence> result = this.font.split(Component.translatable("court.kingdomsatwar.verdict." + kind + this.view.answer()), WIDTH - 28);
            for (int i = 0; i < Math.min(2, result.size()); i++) {
                g.text(this.font, result.get(i), x0 + WIDTH / 2 - this.font.width(result.get(i)) / 2, at + i * 10, this.view.right() ? ArmyWidgets.GOOD : ArmyWidgets.BAD, false);
            }
            this.gains(g, x0 + 12, y0 + 178, WIDTH - 24, true);
            return;
        }
        if (this.speaker < 0) {
            y = this.lines(g, this.text(".accuse").copy().withStyle(ChatFormatting.ITALIC), x, y, TALK_W, 5, ArmyWidgets.LABEL);
            y += 5;
            Parchment.hLine(g, x + 20, y, TALK_W - 40);
            this.lines(g, this.text(".defend").copy().withStyle(ChatFormatting.ITALIC), x, y + 7, TALK_W, 5, 0xFF4A3E6A);
        } else {
            String key = ".w" + (this.speaker + 1);
            this.centred(g, this.text(key + ".who").copy().withStyle(ChatFormatting.BOLD), x0 + WIDTH / 2, y + 2, TALK_W, 0xFF7A3E08);
            this.lines(g, this.text(key).copy().withStyle(ChatFormatting.ITALIC), x, y + 16, TALK_W, 8, ArmyWidgets.LABEL);
        }
        int open = Math.max(0, Trials.QUESTIONS - Integer.bitCount(this.view.asked()));
        this.centred(g, Component.translatable("gui.kingdomsatwar.court.questions." + open), x0 + WIDTH / 2, y0 + 181, WIDTH - 24, ArmyWidgets.MUTED);
    }

    /** Was es gebracht und gekostet hat: Münzen, Stimmung, Ansehen. */
    private void gains(GuiGraphicsExtractor g, int x, int y, int width, boolean middle) {
        MutableComponent mood = this.view.mood() == 0 ? null : Component.translatable("gui.kingdomsatwar.court.mood", signed(this.view.mood()));
        MutableComponent fame = this.view.fame() == 0 ? null : Component.translatable("gui.kingdomsatwar.court.fame", signed(this.view.fame()));
        MutableComponent loyal = this.view.house().isEmpty() || this.view.loyalty() == 0 || this.view.price() > 0 ? null : Component.translatable("gui.kingdomsatwar.court.loyalty", signed(this.view.loyalty()));
        int coins = this.view.coins();
        int w = (coins == 0 ? 0 : 8 + Parchment.priceWidth(this.font, Math.abs(coins)) + 12) + (mood == null ? 0 : this.font.width(mood) + 12) + (fame == null ? 0 : this.font.width(fame) + 12)
                + (loyal == null ? 0 : this.font.width(loyal) + 12) - 12;
        int at = middle ? x + (width - w) / 2 : x;
        if (coins != 0) {
            int ink = coins > 0 ? ArmyWidgets.GOOD : ArmyWidgets.BAD;
            g.text(this.font, coins > 0 ? "+" : "–", at, y, ink, false);
            Parchment.price(g, this.font, at + 8, y, Math.abs(coins), ink);
            at += 8 + Parchment.priceWidth(this.font, Math.abs(coins)) + 12;
        }
        if (loyal != null) {
            g.text(this.font, loyal, at, y, this.view.loyalty() > 0 ? ArmyWidgets.GOOD : ArmyWidgets.BAD, false);
            at += this.font.width(loyal) + 12;
        }
        if (mood != null) {
            g.text(this.font, mood, at, y, this.view.mood() > 0 ? ArmyWidgets.GOOD : ArmyWidgets.BAD, false);
            at += this.font.width(mood) + 12;
        }
        if (fame != null) {
            g.text(this.font, fame, at, y, this.view.fame() > 0 ? ArmyWidgets.GOOD : ArmyWidgets.BAD, false);
        }
    }

    private static String signed(int amount) {
        return amount > 0 ? "+" + amount : "–" + -amount;
    }

    /** Für Vorführungen: wessen Worte in der Mitte stehen. */
    public void listen(int witness) {
        this.speaker = witness;
    }

    public @Nullable String shown() {
        return this.view.id();
    }
}
