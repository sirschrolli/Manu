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
import io.github.sirschrolli.kingdomsatwar.quest.ChainLog;
import io.github.sirschrolli.kingdomsatwar.quest.Quest;
import io.github.sirschrolli.kingdomsatwar.quest.QuestChain;
import io.github.sirschrolli.kingdomsatwar.quest.QuestChains;
import io.github.sirschrolli.kingdomsatwar.quest.QuestTemplate;
import io.github.sirschrolli.kingdomsatwar.quest.Quests;
import io.github.sirschrolli.kingdomsatwar.registry.ModSounds;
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
    /** Seit 3.1.0: die Questreihen statt der Aufträge – und welche Reihe rechts beschrieben ist. */
    private boolean chainsTab;
    private int selected = -1;
    private boolean confirmChainAbandon;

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
        this.confirmChainAbandon = false;
        // rechts beschrieben: die Reihe, die er verfolgt (sonst die erste, die er beginnen kann)
        QuestChain active = data.chains().log().chain();
        if (active != null) {
            this.selected = active.ordinal();
        } else if (this.selected < 0) {
            this.selected = 0;
            for (QuestChain chain : QuestChain.values()) {
                if (this.state(chain) == QuestChains.State.OPEN) {
                    this.selected = chain.ordinal();
                    break;
                }
            }
        }
    }

    /** Gleich die Questreihen zeigen, rechts die Reihe {@code chain}. */
    public void chains(QuestChain chain) {
        this.chainsTab = true;
        this.selected = chain.ordinal();
        this.confirmChainAbandon = false;
    }

    private QuestChains.State state(QuestChain chain) {
        return QuestChains.state(this.data.chains().log(), this.data.chains().level(), chain);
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
                Entity e = this.minecraft.level == null ? null : this.minecraft.level.getEntity(this.data.entity());
                this.minecraft.getSoundManager().play(spot.active() ? SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f)
                        : e instanceof GuildHerald herald ? SimpleSoundInstance.forUI(ModSounds.humanNo(herald.isFeminine()), herald.getVoicePitch())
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
        // rechts im Band: die Reiter (Aufträge, Questreihen) und davor, wie viel schon erfüllt ist
        int tabX = x0 + WIDTH - 12;
        Component chainsLabel = Component.translatable("gui.kingdomsatwar.quests.tab.chains");
        Component questsLabel = Component.translatable("gui.kingdomsatwar.quests.tab.quests");
        tabX -= this.font.width(chainsLabel) + 12;
        this.tab(g, tabX, y0 + 10, chainsLabel, this.chainsTab, mouseX, mouseY, () -> this.chainsTab = true);
        tabX -= this.font.width(questsLabel) + 12 + 3;
        this.tab(g, tabX, y0 + 10, questsLabel, !this.chainsTab, mouseX, mouseY, () -> this.chainsTab = false);
        int finished = (int) java.util.Arrays.stream(QuestChain.values()).filter(this.data.chains().log()::finished).count();
        Component done = this.chainsTab ? Component.translatable("gui.kingdomsatwar.chains.finished", finished, QuestChain.values().length)
                : Component.translatable("gui.kingdomsatwar.quests.done", this.data.done());
        g.text(this.font, done, tabX - 8 - this.font.width(done), y0 + 14, RIBBON_TEXT, true);
        if (this.chainsTab) {
            this.extractChains(g, mouseX, mouseY);
            return;
        }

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
        // gekürzt nach der Breite in der eigenen Schrift (fett ist breiter)
        String plain = text.getString();
        int end = plain.length();
        Component cut;
        do {
            end--;
            cut = Component.literal(plain.substring(0, Math.max(0, end)).stripTrailing() + "…").withStyle(text.getStyle());
        } while (end > 0 && this.font.width(cut) > width);
        g.text(this.font, cut, x, y, color, false);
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

    // =====================================================================================
    // Questreihen (seit 3.1.0)
    // =====================================================================================

    /** Ein Reiter im blauen Band: der gewählte hell wie das Pergament, die anderen blau. */
    private void tab(GuiGraphicsExtractor g, int x, int y, Component label, boolean chosen, int mouseX, int mouseY, Runnable action) {
        int w = this.font.width(label) + 12;
        int h = 14;
        boolean hover = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        float glow = UiMotion.hover(x, y, w, h, !chosen && hover);
        g.fill(x, y, x + w, y + h, chosen ? 0xFFC8A050 : UiMotion.mix(0xFF0B1230, 0xFFE0B04A, glow));
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, chosen ? 0xFFF1E4C2 : UiMotion.mix(0xFF1E2F66, 0xFF2C4388, glow));
        g.text(this.font, label, x + 6, y + 3, chosen ? TEXT : RIBBON_TEXT, !chosen);
        this.hotspots.add(new Hotspot(x, y, w, h, true, () -> {
            action.run();
            this.confirmAbandon = -1;
            this.confirmChainAbandon = false;
        }));
    }

    /** Links die Reihen (Karten), rechts die gewählte: Geschichte, Kapitel, das Ziel jetzt, der Lohn und was man tun kann. */
    private void extractChains(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x0 = this.left;
        int y0 = this.top;
        int lx = x0 + LEFT_X;
        int rx = x0 + RIGHT_X;
        int hy = y0 + 35;
        g.text(this.font, Component.translatable("gui.kingdomsatwar.chains.title").withStyle(ChatFormatting.BOLD), lx, hy, TEXT, false);
        g.fill(lx, hy + 10, lx + COLUMN_W, hy + 11, LINE);
        g.fill(x0 + 189, y0 + 36, x0 + 190, y0 + HEIGHT - 12, 0x40765A34);
        QuestChain[] chains = QuestChain.values();
        for (int i = 0; i < chains.length; i++) {
            int cy = y0 + CARDS_Y + i * (CARD_H + CARD_GAP);
            this.chainCard(g, lx, cy, chains[i], i == this.selected, mouseX, mouseY);
            int index = i;
            this.hotspots.add(new Hotspot(lx, cy, COLUMN_W, CARD_H, true, () -> {
                this.selected = index;
                this.confirmChainAbandon = false;
            }));
        }
        if (this.selected >= 0 && this.selected < chains.length) {
            this.chainDetail(g, rx, hy, chains[this.selected], mouseX, mouseY);
        }
    }

    /** Eine Reihe als Karte: Bild, Titel, Sterne, wie es um sie steht, und die Kapitel als Punkte. */
    private void chainCard(GuiGraphicsExtractor g, int x, int y, QuestChain chain, boolean chosen, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + COLUMN_W && mouseY >= y && mouseY < y + CARD_H;
        g.fill(x, y, x + COLUMN_W, y + CARD_H, chosen ? 0x40FFF0C8 : hover ? 0x33FFF6DC : CARD);
        g.outline(x, y, COLUMN_W, CARD_H, chosen ? 0xFFC8902A : CARD_BORDER);
        if (chosen) {
            g.outline(x + 1, y + 1, COLUMN_W - 2, CARD_H - 2, 0x80E0B04A);
        }
        QuestChains.State state = this.state(chain);
        g.fill(x + 3, y + 3, x + 21, y + 21, 0x33765A34);
        g.outline(x + 3, y + 3, 18, 18, 0x80A48654);
        g.item(chain.icon(), x + 4, y + 4);
        int sx = x + COLUMN_W - 4 - 21;
        this.fitted(g, Component.translatable(chain.key() + ".title").withStyle(ChatFormatting.BOLD), x + 25, y + 4, sx - 3 - (x + 25),
                state == QuestChains.State.LOCKED ? MUTED : TEXT);
        for (int s = 0; s < 3; s++) {
            g.text(this.font, "★", sx + s * 7, y + 4, s < chain.tier() ? STAR : 0x50765A34, false);
        }
        ChainLog log = this.data.chains().log();
        int chapters = chain.chapters().size();
        Component status = switch (state) {
            case LOCKED -> Component.translatable("gui.kingdomsatwar.chains.locked", chain.level());
            case DONE -> Component.translatable("gui.kingdomsatwar.chains.done");
            case ACTIVE -> Component.translatable("gui.kingdomsatwar.chains.chapter_of", log.chapter() + 1, chapters);
            default -> Component.translatable("gui.kingdomsatwar.chains.chapters", chapters);
        };
        int statusColor = switch (state) {
            case DONE -> GOOD;
            case ACTIVE -> 0xFF9A6A12;
            default -> MUTED;
        };
        g.text(this.font, status, x + 25, y + 15, statusColor, false);
        // die Kapitel als Punkte: geschafft grün, das jetzige golden, die übrigen grau
        for (int c = 0; c < chapters; c++) {
            int color;
            if (state == QuestChains.State.DONE || state == QuestChains.State.ACTIVE && c < log.chapter()) {
                color = 0xFF4E9A3A;
            } else if (state == QuestChains.State.ACTIVE && c == log.chapter()) {
                color = 0xFFD8A848;
            } else {
                color = 0x50765A34;
            }
            int dx = x + 25 + c * 9;
            g.fill(dx, y + 27, dx + 6, y + 33, 0xFF8C7650);
            g.fill(dx + 1, y + 28, dx + 5, y + 32, color);
        }
        // unten: der Lohn am Ende der Reihe
        this.chainReward(g, x + 4, y + CARD_H - 14, chain, mouseX, mouseY);
    }

    /** Rechts: die gewählte Reihe. */
    private void chainDetail(GuiGraphicsExtractor g, int x, int y, QuestChain chain, int mouseX, int mouseY) {
        QuestChains.State state = this.state(chain);
        ChainLog.View view = this.data.chains();
        ChainLog log = view.log();
        g.text(this.font, Component.translatable(chain.key() + ".title").withStyle(ChatFormatting.BOLD), x, y, TEXT, false);
        g.fill(x, y + 10, x + COLUMN_W, y + 11, LINE);
        int ty = y + 14;
        // die Geschichte (bis zu drei Zeilen)
        List<net.minecraft.util.FormattedCharSequence> intro = this.font.split(Component.translatable(chain.key() + ".intro"), COLUMN_W - 2);
        for (int l = 0; l < Math.min(3, intro.size()); l++) {
            g.text(this.font, intro.get(l), x + 1, ty, MUTED, false);
            ty += 9;
        }
        ty += 4;
        // die Kapitel: geschafft mit Haken, das jetzige golden, die übrigen erst, wenn man dort ist (nur das erste schon vorher)
        int current = state == QuestChains.State.ACTIVE ? log.chapter() : state == QuestChains.State.DONE ? chain.chapters().size() : -1;
        for (int c = 0; c < chain.chapters().size(); c++) {
            boolean known = c <= current || c == 0;
            Component title = known ? Component.translatable(chain.chapterKey(c) + ".title") : Component.translatable("gui.kingdomsatwar.chains.future");
            String mark = c < current ? "✔" : c == current ? "▶" : "·";
            int color = c < current ? GOOD : c == current ? 0xFF9A6A12 : MUTED;
            g.text(this.font, mark, x + 2, ty, color, false);
            Component line = Component.translatable("gui.kingdomsatwar.chains.chapter_line", c + 1, title);
            this.fitted(g, c == current ? line.copy().withStyle(ChatFormatting.BOLD) : line, x + 12, ty, COLUMN_W - 14, color);
            ty += 10;
        }
        ty += 3;
        int by = this.top + HEIGHT - 12 - 16;
        // das Kapitel jetzt: was verlangt ist und wie weit (oder wohin)
        if (state == QuestChains.State.ACTIVE) {
            QuestChain.Chapter chapter = chain.chapter(log.chapter());
            g.fill(x, ty, x + COLUMN_W, ty + 31, 0x30FFF0C8);
            g.outline(x, ty, COLUMN_W, 31, 0x80C8A050);
            MutableComponent goal = QuestChains.goal(chain, log.chapter(), view.foe());
            this.fitted(g, goal, x + 4, ty + 4, COLUMN_W - 8, TEXT);
            int line = ty + 17;
            switch (chapter.kind()) {
                case HUNT, BRING -> {
                    int progress = chapter.kind() == QuestChain.Kind.HUNT ? log.progress() : Math.min(chapter.amount(), view.have());
                    this.bar(g, x + 4, line, COLUMN_W - 8, progress, chapter.amount());
                }
                case REPORT -> g.text(this.font, Component.translatable("gui.kingdomsatwar.chains.report_here"), x + 4, line, GOOD, false);
                default -> {
                    Component where = log.target().isPresent() && this.minecraft.player != null
                            ? Component.translatable("gui.kingdomsatwar.chains.where",
                                    io.github.sirschrolli.kingdomsatwar.bounty.Bounties.direction(this.minecraft.player.blockPosition(), log.target().get()))
                            : Component.translatable("gui.kingdomsatwar.chains.where_unknown");
                    this.fitted(g, where, x + 4, line, COLUMN_W - 8, MUTED);
                }
            }
        }
        // unten: der Lohn und die Knöpfe
        this.chainReward(g, x + 1, by + 3, chain, mouseX, mouseY);
        int ax = x + COLUMN_W;
        switch (state) {
            case ACTIVE -> {
                QuestChain.Chapter chapter = chain.chapter(log.chapter());
                boolean armed = this.confirmChainAbandon && Util.getMillis() < this.confirmUntil;
                ax -= 16;
                this.button(g, ax, by, 16, 14, Component.literal(armed ? "!" : "✘"), true, mouseX, mouseY, () -> {
                    if (armed) {
                        this.send(QuestChains.ABANDON, 0);
                        this.confirmChainAbandon = false;
                    } else {
                        this.confirmChainAbandon = true;
                        this.confirmUntil = Util.getMillis() + 3000L;
                    }
                }, Component.translatable(armed ? "gui.kingdomsatwar.chains.abandon_confirm" : "gui.kingdomsatwar.chains.abandon"));
                boolean ready = chapter.kind() == QuestChain.Kind.REPORT
                        || chapter.kind() == QuestChain.Kind.BRING && view.have() >= chapter.amount();
                Component label = Component.translatable("gui.kingdomsatwar.chains.turn_in");
                int bw = this.font.width(label) + 12;
                ax -= 3 + bw;
                this.button(g, ax, by, bw, 14, label, ready, mouseX, mouseY, () -> this.send(QuestChains.TURN_IN, 0),
                        ready ? null : Component.translatable(chapter.atHerald() ? "gui.kingdomsatwar.chains.missing" : "gui.kingdomsatwar.chains.outside"));
            }
            case DONE -> {
                Component label = Component.translatable("gui.kingdomsatwar.chains.done").withStyle(ChatFormatting.BOLD);
                g.text(this.font, label, ax - this.font.width(label) - 2, by + 3, GOOD, false);
            }
            default -> {
                Component label = Component.translatable("gui.kingdomsatwar.chains.start");
                int bw = this.font.width(label) + 12;
                boolean open = state == QuestChains.State.OPEN;
                int index = chain.ordinal();
                this.button(g, ax - bw, by, bw, 14, label, open, mouseX, mouseY, () -> this.send(QuestChains.START, index),
                        open ? null : state == QuestChains.State.LOCKED ? Component.translatable("gui.kingdomsatwar.chains.locked", chain.level())
                                : Component.translatable("gui.kingdomsatwar.chains.busy"));
            }
        }
    }

    /** Ein Balken mit Zahl: wie weit die Jagd ist oder wie viel man bei sich hat. */
    private void bar(GuiGraphicsExtractor g, int x, int y, int width, int progress, int amount) {
        boolean ready = progress >= amount;
        Component count = Component.translatable("gui.kingdomsatwar.quests.count", progress, amount);
        int cw = this.font.width(count);
        g.text(this.font, count, x, y, ready ? GOOD : TEXT, false);
        int barX = x + cw + 5;
        int barW = width - cw - 5;
        g.fill(barX, y, barX + barW, y + 7, 0xFF8C7650);
        g.fill(barX + 1, y + 1, barX + barW - 1, y + 6, 0xFFC9B48A);
        int fw = Math.round((barW - 2) * Mth.clamp(progress / (float) Math.max(1, amount), 0.0f, 1.0f));
        if (fw > 0) {
            g.fill(barX + 1, y + 1, barX + 1 + fw, y + 6, ready ? 0xFF4E9A3A : 0xFFB0802A);
            g.fill(barX + 1, y + 1, barX + 1 + fw, y + 2, ready ? 0xFF7CC464 : 0xFFD8A848);
        }
    }

    /** Der Lohn am Ende einer Reihe in einer Zeile: Münzen, Heldenerfahrung, Ansehen, bei den Meistern ein Schmuckstück. */
    private void chainReward(GuiGraphicsExtractor g, int x, int y, QuestChain chain, int mouseX, int mouseY) {
        int cx = x;
        int rest = chain.coins();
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
        int ex = cx + 2;
        this.small(g, XP_ICON, ex, y);
        String xp = String.valueOf(chain.experience());
        g.text(this.font, xp, ex + 11, y + 1, GOOD, false);
        int end = ex + 11 + this.font.width(xp);
        if (chain.bonus()) {
            int bx = end + 6;
            g.fill(bx - 1, y - 2, bx + 13, y + 12, 0x30FFE9A8);
            g.outline(bx - 1, y - 2, 14, 14, 0x80C8902A);
            g.text(this.font, "?", bx + 4, y + 1, 0xFFB07A10, false);
            end = bx + 13;
        }
        if (mouseX >= x && mouseX < end && mouseY >= y - 2 && mouseY < y + 12) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.kingdomsatwar.chains.reward").withStyle(ChatFormatting.GOLD));
            lines.add(Coins.format(chain.coins()));
            lines.add(Component.translatable("gui.kingdomsatwar.quests.reward_xp", chain.experience()).withStyle(ChatFormatting.GREEN));
            lines.add(Component.translatable("gui.kingdomsatwar.quests.reward_reputation", chain.reputation()).withStyle(ChatFormatting.AQUA));
            if (chain.bonus()) {
                lines.add(Component.translatable("gui.kingdomsatwar.chains.reward_bonus").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            lines.add(Component.translatable("gui.kingdomsatwar.chains.reward_chapters").withStyle(ChatFormatting.GRAY));
            g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }
}
