package io.github.sirschrolli.kingdomsatwar.client.army;

import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.client.town.Parchment;
import io.github.sirschrolli.kingdomsatwar.client.town.WoodButton;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.network.OpenTourneyPayload;
import io.github.sirschrolli.kingdomsatwar.network.TourneyActionPayload;
import io.github.sirschrolli.kingdomsatwar.registry.Tourneys;
import io.github.sirschrolli.kingdomsatwar.tourney.Tournament;
import io.github.sirschrolli.kingdomsatwar.war.Realm;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Das Fenster der Turniertafel (seit 3.0.5, Pergament wie beim Gesandten): links die Schranken (oder das laufende Turnier), wie die
 * Tjost geht, Startgeld und Preis, der eigene Rang und der Knopf zum Melden (oder Aufgeben); rechts die Rangliste der Ritter mit
 * ihrem Wappenschild, Ruhm und Turniersiegen – die eigene Zeile hervorgehoben. Unten die eigene Börse.
 */
public class TourneyScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final int WIDTH = ArmyWidgets.WIDTH;
    private static final int HEIGHT = ArmyWidgets.HEIGHT;
    private static final int LEFT_X = 12;
    private static final int LEFT_W = 124;
    private static final int LIST_X = 146;
    private static final int LIST_W = WIDTH - LIST_X - 12;
    private static final int TOP = 36;
    private static final int ROW_H = 13;
    private static final int ROWS_Y = TOP + 13;
    private static final int VISIBLE = 11;
    private static final int BUTTON_Y = 172;
    private static final int BAR_Y = 197;

    private long openedAt;
    private OpenTourneyPayload view;
    private int left;
    private int top;
    private int scroll;
    private int feedbackTicks;
    private final Map<String, ItemStack> shields = new HashMap<>();

    public TourneyScreen(OpenTourneyPayload view) {
        super(Component.translatable("gui.kingdomsatwar.tourney.title"));
        this.view = view;
        this.feedbackTicks = view.feedback().getString().isEmpty() ? 0 : 90;
        this.scroll = this.ownScroll(view);
    }

    /** Der Server hat das Fenster aufgefrischt (nach einer Meldung). */
    public void update(OpenTourneyPayload view) {
        this.view = view;
        this.feedbackTicks = view.feedback().getString().isEmpty() ? 0 : 90;
        this.scroll = Math.max(0, Math.min(this.scroll, view.rows().size() - VISIBLE));
        this.rebuildWidgets();
    }

    /** So weit gerollt, dass die eigene Zeile zu sehen ist. */
    private int ownScroll(OpenTourneyPayload view) {
        if (view.own() < VISIBLE) {
            return 0;
        }
        return Math.max(0, Math.min(view.own() - VISIBLE / 2, view.rows().size() - VISIBLE));
    }

    public BlockPos board() {
        return this.view.board();
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
        boolean riding = this.view.mode() == 2;
        WoodButton button = new WoodButton(this.left + LEFT_X, this.top + BUTTON_Y, LEFT_W, 18,
                Component.translatable(riding ? "gui.kingdomsatwar.tourney.leave" : "gui.kingdomsatwar.tourney.join"),
                b -> this.act(riding ? "leave" : "join"));
        if (!riding) {
            button.price(Tournament.FEE);
            button.icon(new ItemStack(io.github.sirschrolli.kingdomsatwar.registry.Knights.KNIGHT_LANCE.get()));
        } else {
            button.icon(new ItemStack(Items.BANNER.pick(net.minecraft.world.item.DyeColor.WHITE)));
        }
        button.active = this.view.mode() != 1;
        if (this.view.mode() == 1 && !this.view.note().getString().isEmpty()) {
            button.setTooltip(Tooltip.create(this.view.note().copy().withStyle(ChatFormatting.RED)));
        } else if (!riding) {
            button.setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.tourney.join.desc")));
        }
        this.addRenderableWidget(button);
    }

    private void act(String action) {
        ClientPacketDistributor.sendToServer(new TourneyActionPayload(this.view.board(), action));
    }

    /** Für Vorführungen: melden, als hätte man den Knopf gedrückt. */
    public boolean press(String action) {
        if (action.equals("join") && this.view.mode() == 0 || action.equals("leave") && this.view.mode() == 2) {
            this.act(action);
            return true;
        }
        return false;
    }

    @Override
    public void tick() {
        if (this.feedbackTicks > 0) {
            this.feedbackTicks--;
        }
        BlockPos pos = this.view.board();
        if (this.minecraft.player == null || this.minecraft.level == null
                || !this.minecraft.level.getBlockState(pos).is(Tourneys.TOURNEY_BOARD.get())
                || this.minecraft.player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
                > TourneyActionPayload.RANGE * TourneyActionPayload.RANGE) {
            this.onClose();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = Math.max(0, this.view.rows().size() - VISIBLE);
        int next = Math.max(0, Math.min(max, this.scroll - (int) Math.signum(scrollY)));
        if (next != this.scroll) {
            this.scroll = next;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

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
            this.extractWindow(g, mouseX, mouseY, a);
        } finally {
            UiMotion.end(g);
        }
    }

    private void extractWindow(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractRenderState(g, mouseX, mouseY, a);
        int x0 = this.left;
        int y0 = this.top;
        Component title = Component.translatable("gui.kingdomsatwar.tourney.title").withStyle(ChatFormatting.BOLD);
        Component right = Component.translatable(this.view.mode() == 2 || this.view.status().getString().isEmpty() ? "gui.kingdomsatwar.tourney.riding"
                : "gui.kingdomsatwar.tourney.subtitle");
        Component answer = null;
        if (this.feedbackTicks > 0) {
            String text = this.view.feedback().getString();
            int room = WIDTH - 31 - 12 - 8 - Math.min(this.font.width(title), 110);
            answer = this.font.width(text) <= room ? this.view.feedback()
                    : Component.literal(Parchment.ellipsize(this.font, text, room)).withStyle(this.view.feedback().getStyle());
        }
        ArmyWidgets.header(g, this.font, x0, y0, new ItemStack(Tourneys.TOURNEY_BOARD.get()), title, right, answer, this.view.good());

        this.drawLeft(g, x0 + LEFT_X, y0, mouseX, mouseY);
        Parchment.vLine(g, x0 + LIST_X - 6, y0 + TOP, BAR_Y - TOP - 6);
        this.drawRanking(g, x0 + LIST_X, y0, mouseX, mouseY);

        // unten: die eigene Börse
        Parchment.hLine(g, x0 + 12, y0 + BAR_Y - 4, WIDTH - 24);
        Component purse = Component.translatable("gui.kingdomsatwar.town.purse");
        g.text(this.font, purse, x0 + 14, y0 + BAR_Y + 3, ArmyWidgets.MUTED, false);
        if (this.minecraft.player != null) {
            Parchment.price(g, this.font, x0 + 18 + this.font.width(purse), y0 + BAR_Y + 1, Coins.total(this.minecraft.player), ArmyWidgets.LABEL);
        }
        Component hint = Component.translatable("gui.kingdomsatwar.tourney.daily");
        Parchment.fitted(g, this.font, hint, x0 + WIDTH - 14 - Math.min(150, this.font.width(hint)), y0 + BAR_Y + 3, 150, ArmyWidgets.MUTED);
    }

    /** Links: die Schranken, die Regeln, Startgeld und Preis, der eigene Rang. */
    private void drawLeft(GuiGraphicsExtractor g, int x, int y0, int mouseX, int mouseY) {
        int y = y0 + TOP;
        // die Schranken oder das laufende Turnier (bis zu zwei Zeilen)
        List<FormattedCharSequence> status = this.font.split(this.view.status(), LEFT_W);
        for (int i = 0; i < Math.min(2, status.size()); i++) {
            g.text(this.font, status.get(i), x, y + i * 10, this.view.statusGood() ? ArmyWidgets.GOOD : ArmyWidgets.BAD, false);
        }
        y += 24;
        Parchment.hLine(g, x, y - 3, LEFT_W);
        // wie die Tjost geht
        g.text(this.font, Component.translatable("gui.kingdomsatwar.tourney.rules").withStyle(ChatFormatting.BOLD), x, y + 1, ArmyWidgets.LABEL, false);
        y += 12;
        for (int i = 0; i < 4; i++) {
            Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.tourney.rule." + i), x + 2, y, LEFT_W - 2, ArmyWidgets.MUTED);
            y += 10;
        }
        y += 3;
        Parchment.hLine(g, x, y - 2, LEFT_W);
        // Startgeld und Preis
        Component fee = Component.translatable("gui.kingdomsatwar.tourney.fee");
        g.text(this.font, fee, x, y + 3, ArmyWidgets.LABEL, false);
        Parchment.price(g, this.font, x + LEFT_W - Parchment.priceWidth(this.font, Tournament.FEE), y + 1, Tournament.FEE, ArmyWidgets.LABEL);
        y += 12;
        Component prize = Component.translatable("gui.kingdomsatwar.tourney.prize");
        g.text(this.font, prize, x, y + 3, ArmyWidgets.LABEL, false);
        Parchment.price(g, this.font, x + LEFT_W - Parchment.priceWidth(this.font, Tournament.PRIZE), y + 1, Tournament.PRIZE, ArmyWidgets.GOLD);
        y += 12;
        Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.tourney.runner_up"), x, y + 2, LEFT_W, ArmyWidgets.MUTED);
        // der eigene Rang (über dem Knopf) – oder warum man sich nicht melden kann (bis zu zwei Zeilen)
        int ry = y0 + BUTTON_Y - 12;
        if (this.view.mode() == 1 && !this.view.note().getString().isEmpty()) {
            this.note(g, this.view.note(), x, ry, ArmyWidgets.BAD);
        } else if (this.view.own() >= 0) {
            OpenTourneyPayload.Row row = this.view.rows().get(this.view.own());
            Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.tourney.own_rank", this.view.own() + 1, this.view.rows().size(),
                    row.rating()), x, ry, LEFT_W, ArmyWidgets.LABEL);
        } else {
            Parchment.fitted(g, this.font, Component.translatable("gui.kingdomsatwar.tourney.unranked"), x, ry, LEFT_W, ArmyWidgets.MUTED);
        }
    }

    /**
     * Warum man sich nicht melden kann: eine Zeile bei {@code y} – oder zwei, die erste darüber (passt es auch so nicht, endet die
     * zweite mit Auslassungspunkten; ganz steht es am Knopf).
     */
    private void note(GuiGraphicsExtractor g, Component note, int x, int y, int color) {
        List<FormattedText> lines = this.font.getSplitter().splitLines(note, LEFT_W, Style.EMPTY);
        if (lines.size() <= 1) {
            Parchment.fitted(g, this.font, note, x, y, LEFT_W, color);
            return;
        }
        StringBuilder rest = new StringBuilder();
        for (int i = 1; i < lines.size(); i++) {
            if (!rest.isEmpty()) {
                rest.append(' ');
            }
            rest.append(lines.get(i).getString().strip());
        }
        g.text(this.font, lines.get(0).getString().strip(), x, y - 10, color, false);
        g.text(this.font, Parchment.ellipsize(this.font, rest.toString(), LEFT_W), x, y, color, false);
    }

    /** Eine kleine goldene Krone (7 × 6 Punkte) für die Turniersiege. */
    private static void crown(GuiGraphicsExtractor g, int x, int y) {
        int gold = 0xFFE7B437;
        int light = 0xFFFFE08A;
        int band = 0xFF9A6614;
        int jewel = 0xFFC0392B;
        // drei Zacken
        g.fill(x, y, x + 1, y + 2, gold);
        g.fill(x + 3, y, x + 4, y + 2, light);
        g.fill(x + 6, y, x + 7, y + 2, gold);
        g.fill(x + 1, y + 1, x + 2, y + 2, gold);
        g.fill(x + 5, y + 1, x + 6, y + 2, gold);
        // der Leib mit einem roten Stein, darunter der Reif
        g.fill(x, y + 2, x + 7, y + 4, gold);
        g.fill(x + 3, y + 2, x + 4, y + 3, jewel);
        g.fill(x, y + 4, x + 7, y + 6, band);
    }

    /** Rechts: die Rangliste. */
    private void drawRanking(GuiGraphicsExtractor g, int x, int y0, int mouseX, int mouseY) {
        g.text(this.font, Component.translatable("gui.kingdomsatwar.tourney.ranking").withStyle(ChatFormatting.BOLD), x, y0 + TOP + 1,
                ArmyWidgets.LABEL, false);
        Component fame = Component.translatable("gui.kingdomsatwar.tourney.fame");
        g.text(this.font, fame, x + LIST_W - this.font.width(fame), y0 + TOP + 1, ArmyWidgets.MUTED, false);
        List<OpenTourneyPayload.Row> rows = this.view.rows();
        OpenTourneyPayload.Row hovered = null;
        for (int i = 0; i < Math.min(VISIBLE, rows.size() - this.scroll); i++) {
            int index = this.scroll + i;
            OpenTourneyPayload.Row row = rows.get(index);
            int ry = y0 + ROWS_Y + i * ROW_H;
            boolean own = index == this.view.own();
            boolean hover = mouseX >= x - 2 && mouseX < x + LIST_W + 2 && mouseY >= ry && mouseY < ry + ROW_H;
            if (own) {
                Parchment.card(g, x - 2, ry, LIST_W + 4, ROW_H, false, true);
            } else if (hover) {
                g.fill(x - 2, ry, x + LIST_W + 2, ry + ROW_H, 0x22FFF6DC);
            }
            if (hover) {
                hovered = row;
            }
            String rank = (index + 1) + ".";
            int color = index == 0 ? ArmyWidgets.GOLD : own ? ArmyWidgets.LABEL : ArmyWidgets.MUTED;
            g.text(this.font, rank, x + 14 - this.font.width(rank), ry + 3, color, false);
            Parchment.item(g, this.shield(row.realm()), x + 16, ry + 1, 0.6875f);
            int right = x + LIST_W;
            String rating = String.valueOf(row.rating());
            g.text(this.font, rating, right - this.font.width(rating), ry + 3, own ? ArmyWidgets.LABEL : ArmyWidgets.MUTED, false);
            right -= this.font.width(rating) + 4;
            if (row.titles() > 0) {
                // die Turniersiege: eine Krone, bei mehreren die Zahl davor
                crown(g, right - 7, ry + 4);
                right -= 7;
                if (row.titles() > 1) {
                    String count = String.valueOf(row.titles());
                    g.text(this.font, count, right - 1 - this.font.width(count), ry + 3, ArmyWidgets.GOLD, false);
                    right -= this.font.width(count) + 1;
                }
                right -= 3;
            }
            Parchment.fitted(g, this.font, this.name(row), x + 30, ry + 3, right - x - 31, own ? ArmyWidgets.LABEL : ArmyWidgets.LABEL);
        }
        if (rows.size() > VISIBLE) {
            String more = (this.scroll > 0 ? "▲ " : "") + (this.scroll + VISIBLE < rows.size() ? "▼" : "");
            g.text(this.font, more, x + LIST_W - this.font.width(more), y0 + ROWS_Y + VISIBLE * ROW_H + 1, ArmyWidgets.MUTED, false);
        }
        if (hovered != null) {
            g.setTooltipForNextFrame(this.font, List.of(this.name(hovered).getVisualOrderText(),
                    Component.translatable("gui.kingdomsatwar.tourney.row", hovered.rating(), hovered.titles())
                            .withStyle(ChatFormatting.GRAY).getVisualOrderText(),
                    Component.translatable("gui.kingdomsatwar.tourney.row.bouts", hovered.bouts(), hovered.wins())
                            .withStyle(ChatFormatting.GRAY).getVisualOrderText()), mouseX, mouseY);
        }
    }

    /** „Konrad von Eisenmark“ (das Reich in seiner Farbe, helle Farben abgedunkelt) – bei Spielern der Name. */
    private Component name(OpenTourneyPayload.Row row) {
        if (row.realm().isEmpty()) {
            return Component.literal(row.name()).withStyle(ChatFormatting.BOLD);
        }
        Realm realm = Realm.byId(row.realm());
        return Component.translatable("tourney.kingdomsatwar.knight_name", row.name(), darkened(realm));
    }

    private static MutableComponent darkened(Realm realm) {
        int c = realm.color() & 0xFFFFFF;
        int r = c >> 16 & 0xFF;
        int gr = c >> 8 & 0xFF;
        int b = c & 0xFF;
        float luma = (0.299f * r + 0.587f * gr + 0.114f * b) / 255.0f;
        if (luma > 0.45f) {
            float k = 0.32f / luma;
            c = (Math.round(r * k) << 16) | (Math.round(gr * k) << 8) | Math.round(b * k);
        }
        return realm.shortName().copy().withColor(c);
    }

    /** Der Wappenschild des Reichs (bei Spielern ein Helm). */
    private ItemStack shield(String realmId) {
        return this.shields.computeIfAbsent(realmId, id -> {
            if (id.isEmpty() || this.minecraft.level == null) {
                return new ItemStack(Items.IRON_HELMET);
            }
            Realm realm = Realm.byId(id);
            ItemStack shield = new ItemStack(Items.SHIELD);
            shield.set(DataComponents.BASE_COLOR, realm.field());
            shield.set(DataComponents.BANNER_PATTERNS, realm.heraldry(this.minecraft.level.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN)));
            return shield;
        });
    }

    /** Für das Spiel: das Fenster der Turniertafel öffnen oder (wenn es schon offen ist) auffrischen. */
    public static void open(OpenTourneyPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() instanceof TourneyScreen screen && screen.board().equals(payload.board())) {
            screen.update(payload);
        } else {
            minecraft.gui.setScreen(new TourneyScreen(payload));
        }
    }

    static @Nullable TourneyScreen current() {
        return Minecraft.getInstance().gui.screen() instanceof TourneyScreen screen ? screen : null;
    }
}
