package io.github.sirschrolli.kingdomsatwar.client.quest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.TradeFace;
import io.github.sirschrolli.kingdomsatwar.entity.villager.GuildHerald;
import io.github.sirschrolli.kingdomsatwar.network.QuestActionPayload;
import io.github.sirschrolli.kingdomsatwar.network.QuestBoardPayload;
import io.github.sirschrolli.kingdomsatwar.quest.Quest;
import io.github.sirschrolli.kingdomsatwar.quest.QuestTemplate;
import io.github.sirschrolli.kingdomsatwar.quest.Quests;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Die Auftragstafel eines Gildenherolds (seit 2.0), auf Pergament wie Handel und Stadt: oben sein Gesicht und Name, links die
 * drei Angebote des Tages (Titel, was verlangt ist, Schwierigkeit als Sterne, Belohnung, „Annehmen“), rechts die eigenen
 * Aufträge mit Fortschrittsbalken (beim Bringen zählt, was man bei sich hat), „Abgeben“ und „Aufgeben“ (zweimal klicken).
 */
public class QuestScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final Identifier BACKGROUND = KingdomsAtWar.id("textures/gui/quests.png");
    private static final int WIDTH = 340;
    private static final int HEIGHT = 214;
    private static final int COLUMN_W = 154;
    private static final int LEFT_X = 12;
    private static final int RIGHT_X = 174;
    private static final int CARDS_Y = 48;
    private static final int CARD_H = 48;
    private static final int CARD_GAP = 4;

    // Farben auf dem Pergament (wie im Stadtfenster)
    private static final int TEXT = 0xFF3B2611;
    private static final int MUTED = 0xFF7A6448;
    private static final int GOOD = 0xFF2E6B2E;
    private static final int GOLD_TEXT = 0xFFF2CE6B;
    private static final int RIBBON_TEXT = 0xFFE9DDBF;
    private static final int LINE = 0xFFB89C69;
    private static final int CARD = 0x26FFF6DC;
    private static final int CARD_BORDER = 0xFFC2A472;
    private static final int STAR = 0xFFC8902A;

    private QuestBoardPayload data;
    private long receivedAt;
    private long openedAt;
    private int left;
    private int top;
    /** Aufgeben verlangt einen zweiten Klick (welcher Auftrag, bis wann). */
    private int confirmAbandon = -1;
    private long confirmUntil;

    /** Knöpfe des letzten Bildes (Lage und was sie tun). */
    private record Hotspot(int x, int y, int w, int h, boolean active, Runnable action) {}

    private final List<Hotspot> hotspots = new ArrayList<>();

    public QuestScreen(QuestBoardPayload data) {
        super(Component.translatable("gui.kingdomsatwar.quests.title"));
        this.update(data);
    }

    public int entityId() {
        return this.data.entity();
    }

    public void update(QuestBoardPayload data) {
        this.data = data;
        this.receivedAt = Util.getMillis();
        this.confirmAbandon = -1;
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
    }

    @Override
    public void tick() {
        Entity e = this.minecraft.level == null ? null : this.minecraft.level.getEntity(this.data.entity());
        if (!(e instanceof GuildHerald) || !e.isAlive() || this.minecraft.player == null
                || this.minecraft.player.distanceToSqr(e) > Quests.REACH * Quests.REACH) {
            this.onClose();
        }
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
    public boolean keyPressed(KeyEvent event) {
        if (this.minecraft.options.keyInventory.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (Hotspot spot : this.hotspots) {
            if (event.x() >= spot.x() && event.x() < spot.x() + spot.w() && event.y() >= spot.y() && event.y() < spot.y() + spot.h()) {
                this.minecraft.getSoundManager().play(spot.active() ? SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f)
                        : SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1.0f));
                if (spot.active()) {
                    spot.action().run();
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void send(int action, int index) {
        ClientPacketDistributor.sendToServer(new QuestActionPayload(this.data.entity(), action, index));
    }

    // =====================================================================================
    // Zeichnen
    // =====================================================================================

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        g.blit(RenderPipelines.GUI_TEXTURED, BACKGROUND, this.left, this.top, 0.0f, 0.0f, WIDTH, HEIGHT, WIDTH, HEIGHT);
        UiMotion.end(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            this.hotspots.clear();
            this.extractWindow(g, mouseX, mouseY);
            super.extractRenderState(g, mouseX, mouseY, a);
        } finally {
            UiMotion.end(g);
        }
    }

    private void extractWindow(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x0 = this.left;
        int y0 = this.top;
        // Kopfzeile: Gesicht und Name des Herolds, rechts wie viele Aufträge schon erfüllt sind
        Identifier skin = Identifier.tryParse(this.data.skin());
        TradeFace face = TradeFace.HUMAN;
        g.fill(x0 + 10, y0 + 9, x0 + 28, y0 + 27, 0xFF0D1533);
        if (skin != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, skin, x0 + 11, y0 + 10, face.u(), face.v(), 16, 16, face.size(), face.size(), face.texWidth(),
                    face.texHeight());
            g.blit(RenderPipelines.GUI_TEXTURED, skin, x0 + 11, y0 + 10, face.hatU(), face.hatV(), 16, 16, face.size(), face.size(),
                    face.texWidth(), face.texHeight());
        }
        g.text(this.font, this.data.name().copy().withStyle(ChatFormatting.BOLD), x0 + 33, y0 + 14, GOLD_TEXT, true);
        Component done = Component.translatable("gui.kingdomsatwar.quests.done", this.data.done());
        g.text(this.font, done, x0 + WIDTH - 12 - this.font.width(done), y0 + 14, RIBBON_TEXT, true);

        // Spalten
        int lx = x0 + LEFT_X;
        int rx = x0 + RIGHT_X;
        int hy = y0 + 35;
        g.text(this.font, Component.translatable("gui.kingdomsatwar.quests.offers").withStyle(ChatFormatting.BOLD), lx, hy, TEXT, false);
        long left = Math.max(0L, this.data.refreshMillis() - (Util.getMillis() - this.receivedAt));
        Component fresh = Component.translatable("gui.kingdomsatwar.quests.fresh", time(left));
        g.text(this.font, fresh, lx + COLUMN_W - this.font.width(fresh), hy, MUTED, false);
        g.text(this.font, Component.translatable("gui.kingdomsatwar.quests.active", this.data.active().size(), Quests.MAX_ACTIVE)
                .withStyle(ChatFormatting.BOLD), rx, hy, TEXT, false);
        g.fill(lx, hy + 10, lx + COLUMN_W, hy + 11, LINE);
        g.fill(rx, hy + 10, rx + COLUMN_W, hy + 11, LINE);
        g.fill(x0 + 168, y0 + 36, x0 + 169, y0 + HEIGHT - 12, 0x40765A34);

        boolean full = this.data.active().size() >= Quests.MAX_ACTIVE;
        List<Quest> offered = this.data.offered();
        if (offered.isEmpty()) {
            this.wrapped(g, Component.translatable("gui.kingdomsatwar.quests.no_offers"), lx + 4, y0 + CARDS_Y + 4, COLUMN_W - 8, MUTED);
        }
        for (int i = 0; i < offered.size(); i++) {
            int cy = y0 + CARDS_Y + i * (CARD_H + CARD_GAP);
            int index = i;
            this.card(g, lx, cy, offered.get(i), false, mouseX, mouseY);
            Component label = Component.translatable("gui.kingdomsatwar.quests.accept");
            this.button(g, lx + COLUMN_W - 50, cy + CARD_H - 17, 46, 14, label, !full, mouseX, mouseY,
                    () -> this.send(Quests.ACCEPT, index), full ? Component.translatable("gui.kingdomsatwar.quests.full") : null);
        }
        List<Quest> active = this.data.active();
        if (active.isEmpty()) {
            this.wrapped(g, Component.translatable("gui.kingdomsatwar.quests.none"), rx + 4, y0 + CARDS_Y + 4, COLUMN_W - 8, MUTED);
        }
        for (int i = 0; i < active.size(); i++) {
            int cy = y0 + CARDS_Y + i * (CARD_H + CARD_GAP);
            int index = i;
            Quest quest = active.get(i);
            boolean ready = this.progress(quest) >= quest.amount();
            this.card(g, rx, cy, quest, true, mouseX, mouseY);
            this.button(g, rx + COLUMN_W - 68, cy + CARD_H - 17, 46, 14, Component.translatable("gui.kingdomsatwar.quests.turn_in"), ready, mouseX,
                    mouseY, () -> this.send(Quests.TURN_IN, index), ready ? null : Component.translatable("gui.kingdomsatwar.quests.not_ready"));
            boolean armed = this.confirmAbandon == i && Util.getMillis() < this.confirmUntil;
            this.button(g, rx + COLUMN_W - 20, cy + CARD_H - 17, 16, 14, Component.literal(armed ? "!" : "✘"), true, mouseX, mouseY, () -> {
                if (armed) {
                    this.send(Quests.ABANDON, index);
                    this.confirmAbandon = -1;
                } else {
                    this.confirmAbandon = index;
                    this.confirmUntil = Util.getMillis() + 3000L;
                }
            }, Component.translatable(armed ? "gui.kingdomsatwar.quests.abandon_confirm" : "gui.kingdomsatwar.quests.abandon"));
        }
    }

    /** Wie weit ein eigener Auftrag ist: bei der Jagd der Zähler, beim Bringen, was der Spieler bei sich hat. */
    private int progress(Quest quest) {
        QuestTemplate template = quest.kind();
        if (template == null || this.minecraft.player == null) {
            return 0;
        }
        return template.kind() == QuestTemplate.Kind.HUNT ? quest.progress() : Math.min(quest.amount(), Quests.count(this.minecraft.player, template));
    }

    /** Eine Karte: Bild, Titel, Sterne, was verlangt ist – und darunter die Belohnung (Angebot) oder der Fortschritt (eigener Auftrag). */
    private void card(GuiGraphicsExtractor g, int x, int y, Quest quest, boolean own, int mouseX, int mouseY) {
        QuestTemplate template = quest.kind();
        g.fill(x, y, x + COLUMN_W, y + CARD_H, CARD);
        g.outline(x, y, COLUMN_W, CARD_H, CARD_BORDER);
        if (template == null) {
            return;
        }
        // Bild in einem kleinen Rahmen
        g.fill(x + 3, y + 3, x + 21, y + 21, 0x33765A34);
        g.outline(x + 3, y + 3, 18, 18, 0x80A48654);
        ItemStack icon = template.icon();
        g.item(icon, x + 4, y + 4);
        // Titel und Sterne
        int stars = template.tier();
        int starsW = stars * 7;
        Component title = Component.translatable(template.titleKey()).withStyle(ChatFormatting.BOLD);
        this.fitted(g, title, x + 25, y + 4, COLUMN_W - 29 - starsW, TEXT);
        for (int s = 0; s < stars; s++) {
            g.text(this.font, "★", x + COLUMN_W - 4 - starsW + s * 7, y + 4, STAR, false);
        }
        // was verlangt ist
        this.fitted(g, objective(quest, template), x + 25, y + 14, COLUMN_W - 29, MUTED);
        if (own) {
            // Fortschritt: Balken mit Zahl
            int done = this.progress(quest);
            int bx = x + 4;
            int by = y + 26;
            int bw = COLUMN_W - 8;
            g.fill(bx, by, bx + bw, by + 5, 0xFF8C7650);
            g.fill(bx + 1, by + 1, bx + bw - 1, by + 4, 0xFFC9B48A);
            int fw = Math.round((bw - 2) * Mth.clamp(done / (float) Math.max(1, quest.amount()), 0.0f, 1.0f));
            if (fw > 0) {
                g.fill(bx + 1, by + 1, bx + 1 + fw, by + 4, done >= quest.amount() ? 0xFF4E9A3A : 0xFFB0802A);
            }
            Component count = Component.translatable("gui.kingdomsatwar.quests.count", done, quest.amount());
            g.text(this.font, count, x + 4, y + CARD_H - 13, done >= quest.amount() ? GOOD : TEXT, false);
        } else {
            this.reward(g, x + 4, y + 28, quest, mouseX, mouseY);
        }
        if (mouseX >= x + 4 && mouseX < x + 20 && mouseY >= y + 4 && mouseY < y + 20 && template.kind() == QuestTemplate.Kind.COLLECT) {
            g.setTooltipForNextFrame(this.font, icon, mouseX, mouseY);
        }
    }

    /** Was verlangt ist: „Bringe 32 × Weizen“ oder „Erlege 12 Monster im Nether“. */
    static MutableComponent objective(Quest quest, QuestTemplate template) {
        if (template.kind() == QuestTemplate.Kind.HUNT && template.target() != null) {
            return Component.translatable("gui.kingdomsatwar.quests.hunt", quest.amount(), Component.translatable(template.target().translationKey()));
        }
        String group = template.groupKey();
        Component what = group != null ? Component.translatable(group) : template.item().getHoverName();
        return Component.translatable("gui.kingdomsatwar.quests.collect", quest.amount(), what);
    }

    /** Die Belohnung in einer Zeile: Münzen, Heldenerfahrung, Ansehen und (manchmal) ein Gegenstand. */
    private void reward(GuiGraphicsExtractor g, int x, int y, Quest quest, int mouseX, int mouseY) {
        int cx = x;
        int rest = quest.coins();
        for (int i = Coin.values().length - 1; i >= 0; i--) {
            Coin coin = Coin.values()[i];
            int n = rest / coin.value();
            rest -= n * coin.value();
            if (n > 0) {
                g.pose().pushMatrix();
                g.pose().translate(cx, y - 1);
                g.pose().scale(0.625f, 0.625f);
                g.item(new ItemStack(coin.item()), 0, 0);
                g.pose().popMatrix();
                String s = String.valueOf(n);
                g.text(this.font, s, cx + 11, y, TEXT, false);
                cx += 11 + this.font.width(s) + 3;
            }
        }
        Component xp = Component.translatable("gui.kingdomsatwar.quests.xp", quest.experience());
        g.text(this.font, xp, cx, y, GOOD, false);
        cx += this.font.width(xp) + 4;
        if (!quest.bonus().isEmpty()) {
            g.pose().pushMatrix();
            g.pose().translate(cx, y - 2);
            g.pose().scale(0.75f, 0.75f);
            g.item(quest.bonus(), 0, 0);
            g.pose().popMatrix();
            if (mouseX >= cx && mouseX < cx + 12 && mouseY >= y - 2 && mouseY < y + 10) {
                g.setTooltipForNextFrame(this.font, quest.bonus(), mouseX, mouseY);
            }
            cx += 14;
        }
        if (mouseX >= x && mouseX < cx && mouseY >= y - 2 && mouseY < y + 10 && (quest.bonus().isEmpty() || mouseX < cx - 14)) {
            List<Component> lines = List.of(Component.translatable("gui.kingdomsatwar.quests.reward").withStyle(ChatFormatting.GOLD),
                    io.github.sirschrolli.kingdomsatwar.economy.Coins.format(quest.coins()),
                    Component.translatable("gui.kingdomsatwar.quests.reward_xp", quest.experience()),
                    Component.translatable("gui.kingdomsatwar.quests.reward_reputation", quest.reputation()));
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }

    /** Ein hölzerner Knopf wie im Stadtfenster (unter der Maus mit Goldrand); ausgegraut, wenn er nichts tun kann. */
    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, Component label, boolean active, int mouseX, int mouseY,
                        Runnable action, @Nullable Component tooltip) {
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        float glow = UiMotion.hover(x, y, w, h, active && hover);
        g.fill(x, y, x + w, y + h, UiMotion.mix(0xFF2E1D10, 0xFFE0B04A, glow));
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, !active ? 0xFF8C826E : UiMotion.mix(0xFF74492A, 0xFF8E6038, glow));
        g.fill(x + 1, y + 1, x + w - 1, y + 2, !active ? 0xFFA49A86 : UiMotion.mix(0xFFA4744A, 0xFFC09060, glow));
        g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, !active ? 0xFF6E6656 : 0xFF4A2E18);
        int color = active ? UiMotion.mix(0xFFF3E6C4, 0xFFFFF4D6, glow) : 0xFFD5CCB6;
        int tw = this.font.width(label);
        g.text(this.font, label, x + (w - tw) / 2, y + (h - 8) / 2, color, active);
        this.hotspots.add(new Hotspot(x, y, w, h, active, action));
        if (hover && tooltip != null) {
            g.setTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
        }
    }

    /** Text in eine Breite: passt er nicht, wird er mit „…“ gekürzt (der ganze Text steht dann im Tooltip). */
    private void fitted(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        if (this.font.width(text) <= width) {
            g.text(this.font, text, x, y, color, false);
            return;
        }
        String plain = this.font.plainSubstrByWidth(text.getString(), width - this.font.width("…")) + "…";
        g.text(this.font, Component.literal(plain).withStyle(text.getStyle()), x, y, color, false);
    }

    private void wrapped(GuiGraphicsExtractor g, Component text, int x, int y, int width, int color) {
        for (var line : this.font.split(text, width)) {
            g.text(this.font, line, x, y, color, false);
            y += 10;
        }
    }

    static String time(long millis) {
        long s = Math.max(0, millis / 1000);
        return String.format("%d:%02d", s / 60, s % 60);
    }
}
