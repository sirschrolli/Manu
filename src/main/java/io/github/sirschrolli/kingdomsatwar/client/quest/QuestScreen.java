package io.github.sirschrolli.kingdomsatwar.client.quest;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.economy.Coin;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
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
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Die Auftragstafel eines Gildenherolds (seit 2.0), auf Pergament wie Handel und Stadt: oben sein Gesicht und Name, links die
 * drei Angebote des Tages (Titel, was verlangt ist, Schwierigkeit als Sterne, Belohnung, „Annehmen“), rechts die eigenen
 * Aufträge mit Fortschrittsbalken (beim Bringen zählt, was man bei sich hat), „Abgeben“ und „Aufgeben“ (zweimal klicken).
 */
public class QuestScreen extends Screen implements UiTheme.ParchmentStyle {
    private static final Identifier BACKGROUND = KingdomsAtWar.id("textures/gui/quests.png");
    private static final int WIDTH = 380;
    private static final int HEIGHT = 232;
    private static final int COLUMN_W = 175;
    private static final int LEFT_X = 12;
    private static final int RIGHT_X = 193;
    private static final int CARDS_Y = 48;
    private static final int CARD_H = 54;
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
    /** Bild der Heldenerfahrung in der Belohnungszeile. */
    private static final ItemStack XP_ICON = new ItemStack(Items.EXPERIENCE_BOTTLE);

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

        // Spalten: links die Angebote, rechts die eigenen Aufträge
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
        g.fill(x0 + 189, y0 + 36, x0 + 190, y0 + HEIGHT - 12, 0x40765A34);

        boolean full = this.data.active().size() >= Quests.MAX_ACTIVE;
        List<Quest> offered = this.data.offered();
        if (offered.isEmpty()) {
            this.wrapped(g, Component.translatable("gui.kingdomsatwar.quests.no_offers"), lx + 4, y0 + CARDS_Y + 4, COLUMN_W - 8, MUTED);
        }
        for (int i = 0; i < offered.size(); i++) {
            int cy = y0 + CARDS_Y + i * (CARD_H + CARD_GAP);
            int index = i;
            Quest quest = offered.get(i);
            this.card(g, lx, cy, quest, mouseX, mouseY);
            // unten: die Belohnung, rechts „Annehmen“
            int by = cy + CARD_H - 17;
            Component label = Component.translatable("gui.kingdomsatwar.quests.accept");
            int bw = this.font.width(label) + 12;
            this.reward(g, lx + 4, by + 3, quest, mouseX, mouseY);
            this.button(g, lx + COLUMN_W - 4 - bw, by, bw, 14, label, !full, mouseX, mouseY, () -> this.send(Quests.ACCEPT, index),
                    full ? Component.translatable("gui.kingdomsatwar.quests.full") : null);
        }
        List<Quest> active = this.data.active();
        if (active.isEmpty()) {
            this.wrapped(g, Component.translatable("gui.kingdomsatwar.quests.none"), rx + 4, y0 + CARDS_Y + 4, COLUMN_W - 8, MUTED);
        }
        for (int i = 0; i < active.size(); i++) {
            int cy = y0 + CARDS_Y + i * (CARD_H + CARD_GAP);
            int index = i;
            Quest quest = active.get(i);
            int progress = this.progress(quest);
            boolean ready = progress >= quest.amount();
            this.card(g, rx, cy, quest, mouseX, mouseY);
            int by = cy + CARD_H - 17;
            // rechts: Aufgeben (zweimal klicken) und davor Abgeben
            boolean armed = this.confirmAbandon == i && Util.getMillis() < this.confirmUntil;
            int ax = rx + COLUMN_W - 4 - 16;
            this.button(g, ax, by, 16, 14, Component.literal(armed ? "!" : "✘"), true, mouseX, mouseY, () -> {
                if (armed) {
                    this.send(Quests.ABANDON, index);
                    this.confirmAbandon = -1;
                } else {
                    this.confirmAbandon = index;
                    this.confirmUntil = Util.getMillis() + 3000L;
                }
            }, Component.translatable(armed ? "gui.kingdomsatwar.quests.abandon_confirm" : "gui.kingdomsatwar.quests.abandon"));
            Component label = Component.translatable("gui.kingdomsatwar.quests.turn_in");
            int bw = this.font.width(label) + 12;
            int tx = ax - 3 - bw;
            this.button(g, tx, by, bw, 14, label, ready, mouseX, mouseY, () -> this.send(Quests.TURN_IN, index),
                    ready ? null : Component.translatable("gui.kingdomsatwar.quests.not_ready"));
            // links: wie weit (Zahl und Balken)
            Component count = Component.translatable("gui.kingdomsatwar.quests.count", progress, quest.amount());
            int cw = this.font.width(count);
            g.text(this.font, count, rx + 5, by + 3, ready ? GOOD : TEXT, false);
            int barX = rx + 5 + cw + 5;
            int barW = tx - 6 - barX;
            if (barW > 8) {
                g.fill(barX, by + 3, barX + barW, by + 10, 0xFF8C7650);
                g.fill(barX + 1, by + 4, barX + barW - 1, by + 9, 0xFFC9B48A);
                int fw = Math.round((barW - 2) * Mth.clamp(progress / (float) Math.max(1, quest.amount()), 0.0f, 1.0f));
                if (fw > 0) {
                    g.fill(barX + 1, by + 4, barX + 1 + fw, by + 9, ready ? 0xFF4E9A3A : 0xFFB0802A);
                    g.fill(barX + 1, by + 4, barX + 1 + fw, by + 5, ready ? 0xFF7CC464 : 0xFFD8A848);
                }
            }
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

    /** Eine Karte: Bild im Rahmen, Titel, Schwierigkeit als drei Sterne und was verlangt ist (bis zu zwei Zeilen). */
    private void card(GuiGraphicsExtractor g, int x, int y, Quest quest, int mouseX, int mouseY) {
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
        // Titel und Sterne (immer drei: die erreichten in Gold)
        int stars = template.tier();
        int sx = x + COLUMN_W - 4 - 21;
        Component title = Component.translatable(template.titleKey()).withStyle(ChatFormatting.BOLD);
        int titleW = sx - 3 - (x + 25);
        boolean cut = this.font.width(title) > titleW;
        this.fitted(g, title, x + 25, y + 4, titleW, TEXT);
        for (int s = 0; s < 3; s++) {
            g.text(this.font, "★", sx + s * 7, y + 4, s < stars ? STAR : 0x50765A34, false);
        }
        // was verlangt ist: bis zu zwei Zeilen
        MutableComponent goal = objective(quest, template);
        List<net.minecraft.util.FormattedCharSequence> lines = this.font.split(goal, COLUMN_W - 29);
        for (int l = 0; l < Math.min(2, lines.size()); l++) {
            g.text(this.font, lines.get(l), x + 25, y + 14 + l * 9, MUTED, false);
        }
        cut |= lines.size() > 2;
        if (mouseY >= y + 3 && mouseY < y + 12 && mouseX >= sx && mouseX < sx + 21) {
            g.setTooltipForNextFrame(this.font, Component.translatable("gui.kingdomsatwar.quests.tier", stars), mouseX, mouseY);
        } else if (mouseX >= x + 4 && mouseX < x + 20 && mouseY >= y + 4 && mouseY < y + 20 && template.kind() == QuestTemplate.Kind.COLLECT) {
            g.setTooltipForNextFrame(this.font, icon, mouseX, mouseY);
        } else if (cut && mouseX >= x + 25 && mouseX < x + COLUMN_W - 4 && mouseY >= y + 3 && mouseY < y + 32) {
            // gekürzte Texte stehen ganz im Tooltip
            g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable(template.titleKey()).withStyle(ChatFormatting.GOLD), goal),
                    mouseX, mouseY);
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

    /** Die Belohnung in einer Zeile: Münzen, Heldenerfahrung (Fläschchen) und manchmal ein Schmuckstück. */
    private void reward(GuiGraphicsExtractor g, int x, int y, Quest quest, int mouseX, int mouseY) {
        int cx = x;
        int rest = quest.coins();
        for (int i = Coin.values().length - 1; i >= 0; i--) {
            Coin coin = Coin.values()[i];
            int n = rest / coin.value();
            rest -= n * coin.value();
            if (n > 0) {
                this.small(g, new ItemStack(coin.item()), cx, y);
                String s = String.valueOf(n);
                g.text(this.font, s, cx + 11, y + 1, TEXT, false);
                cx += 11 + this.font.width(s) + 3;
            }
        }
        boolean overCoins = mouseX >= x && mouseX < cx && mouseY >= y - 1 && mouseY < y + 10;
        int ex = cx + 2;
        this.small(g, XP_ICON, ex, y);
        String xp = String.valueOf(quest.experience());
        g.text(this.font, xp, ex + 11, y + 1, GOOD, false);
        int xpEnd = ex + 11 + this.font.width(xp);
        boolean overXp = mouseX >= ex && mouseX < xpEnd && mouseY >= y - 1 && mouseY < y + 10;
        if (!quest.bonus().isEmpty()) {
            int bx = xpEnd + 6;
            g.fill(bx - 1, y - 2, bx + 13, y + 12, 0x30FFE9A8);
            g.outline(bx - 1, y - 2, 14, 14, 0x80C8902A);
            g.pose().pushMatrix();
            g.pose().translate(bx, y - 1);
            g.pose().scale(0.75f, 0.75f);
            g.item(quest.bonus(), 0, 0);
            g.pose().popMatrix();
            if (mouseX >= bx - 1 && mouseX < bx + 13 && mouseY >= y - 2 && mouseY < y + 12) {
                g.setTooltipForNextFrame(this.font, quest.bonus(), mouseX, mouseY);
            }
        }
        if (overCoins || overXp) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.kingdomsatwar.quests.reward").withStyle(ChatFormatting.GOLD));
            lines.add(Coins.format(quest.coins()));
            lines.add(Component.translatable("gui.kingdomsatwar.quests.reward_xp", quest.experience()).withStyle(ChatFormatting.GREEN));
            lines.add(Component.translatable("gui.kingdomsatwar.quests.reward_reputation", quest.reputation()).withStyle(ChatFormatting.AQUA));
            if (!quest.bonus().isEmpty()) {
                lines.add(Component.translatable("gui.kingdomsatwar.quests.reward_bonus", quest.bonus().getHoverName())
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }

    /** Ein Gegenstand in klein (10 Pixel) für die Belohnungszeile. */
    private void small(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.625f, 0.625f);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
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
