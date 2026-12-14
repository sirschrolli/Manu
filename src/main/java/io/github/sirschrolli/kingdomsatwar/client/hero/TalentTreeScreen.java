package io.github.sirschrolli.kingdomsatwar.client.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.network.HeroTalentPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Der Talentbaum (seit 3.6.2) im dunkelgoldenen Stil des Charakterfensters: Für jeden Ast eine Spalte (fünf im Kampf, vier im
 * Handwerk; die Lesezeichen am rechten Rand wechseln), oben Bild, Name und Punkte des Asts, darunter seine Knoten in drei Reihen –
 * runde Fassungen für die Talente, achteckige Wappen für die Meisterschaften. Verschlossene Knoten sind dunkles Eisen mit einem
 * Schloss, offene Silber, Knoten mit Punkten tragen einen Ring in der Farbe ihres Asts, volle sind golden.
 *
 * <p>Die Linien zwischen den Knoten füllen sich mit den Punkten des Vorgängers – ist der nächste Knoten offen, leuchten sie und
 * ein Funke wandert hinüber. Ein Klick steckt einen Punkt hinein (mit Umschalt fünf), ein neuer Punkt blitzt auf, ein Knoten, der
 * sich öffnet, schickt einen Lichtring aus; was nicht geht, schüttelt den Kopf. Unten führt ein Knopf zurück zum Charakter, ein
 * anderer verteilt alle Punkte des Topfs neu (gegen Silber).
 */
public class TalentTreeScreen extends Screen implements UiTheme.HeroStyle {
    private static final int WIDTH = 432;
    private static final int HEIGHT = 266;
    private static final int MARGIN = 12;
    private static final int GAP = 4;
    private static final int COL_TOP = 50;
    private static final int COL_BOTTOM = 228;
    private static final int ROW_Y = 104;
    private static final int ROW_STEP = 50;
    private static final int NODE = 28;
    private static final int HALF = NODE / 2;
    private static final int TAB_W = 26;
    private static final int TAB_H = 26;
    private static final int TAB_Y = 26;
    private static final Identifier LOCK = KingdomsAtWar.id("hero/tree/lock");

    /** Welcher Topf zuletzt offen war (bleibt, bis das Spiel endet). */
    private static HeroLevel.Pot lastPot = HeroLevel.Pot.COMBAT;

    private HeroLevel.Pot pot;
    private final @Nullable HeroSkill focus;
    private int left;
    private int top;
    private float fit = 1.0f;
    private long openedAt;
    private long potAt;
    private final int count = HeroSkill.values().length;
    private final long[] spentAt = new long[this.count];
    private final long[] openAt = new long[this.count];
    private final long[] deniedAt = new long[this.count];
    private final int[] lastRank = new int[this.count];
    private final boolean[] lastOpen = new boolean[this.count];
    private boolean primed;
    private @Nullable HeroButton reset;

    public TalentTreeScreen() {
        this(lastPot, null);
    }

    /** Der Baum eines Topfs; {@code focus}: dieser Knoten leuchtet beim Öffnen auf (vom Plus im Charakterfenster). */
    public TalentTreeScreen(HeroLevel.Pot pot, @Nullable HeroSkill focus) {
        super(Component.translatable("gui.kingdomsatwar.tree.title"));
        this.pot = focus != null ? focus.pot() : pot;
        this.focus = focus;
        lastPot = this.pot;
    }

    @Override
    protected void init() {
        this.fit = HeroGui.fit(WIDTH + TAB_W + 2, HEIGHT + 6);
        int w = Mth.floor(this.width / this.fit);
        int h = Mth.floor(this.height / this.fit);
        this.left = (w - WIDTH - TAB_W + 6) / 2;
        this.top = (h - HEIGHT) / 2;
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
            this.potAt = this.openedAt;
        }
        int by = this.top + HEIGHT - 32;
        this.addRenderableWidget(HeroButton.text(this.left + 14, by, 100, Component.translatable("gui.kingdomsatwar.tree.back"),
                button -> this.minecraft.gui.setScreen(new CharacterScreen())));
        Component resetLabel = Component.translatable("gui.kingdomsatwar.character.reset");
        int rw = Math.max(100, this.font.width(resetLabel) + 16);
        this.reset = this.addRenderableWidget(HeroButton.text(this.left + WIDTH - 14 - rw, by, rw, resetLabel,
                button -> ClientPacketDistributor.sendToServer(new HeroTalentPayload(this.pot == HeroLevel.Pot.CRAFT ? HeroTalentPayload.RESET_CRAFT
                        : HeroTalentPayload.RESET))));
        this.updateButtons();
        this.track();
    }

    /** Nur für Vorführungen: einen Topf zeigen (0 Kampf, 1 Handwerk). */
    public void devPot(int index) {
        this.open(HeroLevel.Pot.values()[Math.floorMod(index, 2)]);
    }

    private void open(HeroLevel.Pot next) {
        if (next == this.pot) {
            return;
        }
        this.pot = next;
        lastPot = next;
        this.potAt = Util.getMillis();
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.1f, 0.8f));
        this.updateButtons();
    }

    @Override
    public void tick() {
        this.updateButtons();
        this.track();
    }

    /** Merkt, wann ein Knoten einen Punkt bekam oder sich öffnete (für das Aufblitzen). */
    private void track() {
        Player player = this.minecraft == null ? null : this.minecraft.player;
        if (player == null) {
            return;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        long now = Util.getMillis();
        for (HeroSkill skill : HeroSkill.values()) {
            int i = skill.ordinal();
            int rank = hero.rank(skill);
            boolean open = hero.unlocked(skill);
            if (this.primed) {
                if (rank > this.lastRank[i]) {
                    this.spentAt[i] = now;
                }
                if (open && !this.lastOpen[i]) {
                    this.openAt[i] = now;
                }
            }
            this.lastRank[i] = rank;
            this.lastOpen[i] = open;
        }
        this.primed = true;
    }

    private void updateButtons() {
        Player player = this.minecraft == null ? null : this.minecraft.player;
        if (player == null || this.reset == null) {
            return;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        int cost = HeroLevel.resetCost(hero, this.pot);
        boolean affordable = player.hasInfiniteMaterials() || Coins.canAfford(player, cost);
        this.reset.active = hero.spent(this.pot) > 0 && affordable;
        Component spentLine = Component.translatable("gui.kingdomsatwar.character.spent", hero.spent(this.pot), hero.earned(this.pot));
        this.reset.setTooltip(Tooltip.create(hero.spent(this.pot) == 0 ? Component.translatable("gui.kingdomsatwar.character.reset.none")
                : spentLine.copy().withStyle(ChatFormatting.GOLD).append(Component.literal("\n")).append(Component.translatable(
                        this.pot == HeroLevel.Pot.CRAFT ? "gui.kingdomsatwar.character.reset.hint_craft" : "gui.kingdomsatwar.character.reset.hint",
                        Coins.format(cost)).withStyle(affordable ? ChatFormatting.WHITE : ChatFormatting.RED))));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.minecraft.options.keyInventory.matches(event)
                || io.github.sirschrolli.kingdomsatwar.client.ModKeyMappings.CHARACTER.matches(event)) {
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

    private float potAge() {
        return (Util.getMillis() - this.potAt) / 1000.0f;
    }

    // ------------------------------------------------------------------------------------------------ Lage

    private List<HeroSkill.Branch> branches() {
        return HeroSkill.Branch.of(this.pot);
    }

    private int colW() {
        int n = this.branches().size();
        return (WIDTH - 2 * MARGIN - (n - 1) * GAP) / n;
    }

    private int colX(int index) {
        int n = this.branches().size();
        int cw = this.colW();
        int used = n * cw + (n - 1) * GAP;
        return this.left + (WIDTH - used) / 2 + index * (cw + GAP);
    }

    private int nodeX(HeroSkill skill) {
        int index = skill.branch().index();
        float frac = Mth.clamp(skill.column() - 2.0f * index, 0.0f, 1.0f);
        return this.colX(index) + Math.round(this.colW() * (0.26f + 0.48f * frac));
    }

    private int nodeY(HeroSkill skill) {
        return this.top + ROW_Y + skill.row() * ROW_STEP;
    }

    private @Nullable HeroSkill nodeAt(double mx, double my) {
        for (HeroSkill skill : HeroSkill.of(this.pot)) {
            if (Math.abs(mx - this.nodeX(skill)) <= HALF && Math.abs(my - this.nodeY(skill)) <= HALF) {
                return skill;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------------------------------------ Zeichnen

    private int virtual(double screen) {
        return Mth.floor(screen / this.fit);
    }

    private MouseButtonEvent virtual(MouseButtonEvent event) {
        return this.fit >= 1.0f ? event : new MouseButtonEvent(event.x() / this.fit, event.y() / this.fit, event.buttonInfo());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        g.pose().pushMatrix();
        g.pose().scale(this.fit, this.fit);
        this.background(g, this.virtual(mouseX), this.virtual(mouseY));
        g.pose().popMatrix();
        UiMotion.end(g);
    }

    private void background(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        for (HeroLevel.Pot p : HeroLevel.Pot.values()) {
            if (p != this.pot) {
                this.drawTab(g, p, mouseX, mouseY);
            }
        }
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, this.left, this.top, WIDTH, HEIGHT);
        g.fillGradient(this.left + 10, this.top + 10, this.left + WIDTH - 10, this.top + 60, 0x1AE2B24A, 0x00E2B24A);
        g.fillGradient(this.left + 10, this.top + HEIGHT - 70, this.left + WIDTH - 10, this.top + HEIGHT - 10, 0x00000000, 0x38000000);
        this.drawTab(g, this.pot, mouseX, mouseY);
        this.embers(g);
        // die goldene Linie unter dem Kopf
        int ly = this.top + COL_TOP - 6;
        g.fillGradient(this.left + 16, ly, this.left + WIDTH / 2, ly + 1, 0x00B5832C, 0xFFB5832C);
        g.fillGradient(this.left + WIDTH / 2, ly, this.left + WIDTH - 16, ly + 1, 0xFFB5832C, 0x00B5832C);
        g.fill(this.left + WIDTH / 2 - 1, ly - 1, this.left + WIDTH / 2 + 2, ly + 2, 0xFFFFE7A0);
        // die Spalten der Äste: ein vertieftes Feld, oben ein Schein in der Farbe des Asts
        List<HeroSkill.Branch> branches = this.branches();
        int cw = this.colW();
        for (HeroSkill.Branch branch : branches) {
            float in = HeroGui.easeOutCubic(HeroGui.span(this.potAge(), 0.02f + branch.index() * 0.05f, 0.3f + branch.index() * 0.05f));
            if (in <= 0.01f) {
                continue;
            }
            int x = this.colX(branch.index());
            int y = this.top + COL_TOP + Math.round(8 * (1.0f - in));
            int h = COL_BOTTOM - COL_TOP;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.INSET, x, y, cw, h, ARGB.white(in));
            int glow = ARGB.color(Math.round(70 * in), branch.color());
            g.fillGradient(x + 2, y + 2, x + cw - 2, y + 34, glow, ARGB.color(0, branch.color()));
            g.fill(x + 2, y + 1, x + cw - 2, y + 2, ARGB.color(Math.round(150 * in), branch.color()));
        }
    }

    /** Glutfunken, die langsam im Fenster aufsteigen (wie im Charakterfenster). */
    private void embers(GuiGraphicsExtractor g) {
        float time = HeroGui.seconds();
        g.enableScissor(this.left + 10, this.top + 10, this.left + WIDTH - 10, this.top + HEIGHT - 10);
        for (int i = 0; i < 30; i++) {
            float speed = 7.0f + (i * 37 % 11);
            float offset = (i * 97.3f) % (HEIGHT - 20);
            float y = this.top + HEIGHT - 12 - ((time * speed + offset) % (HEIGHT - 24));
            float x = this.left + 14 + ((i * 71.7f) % (WIDTH - 28)) + Mth.sin(time * 0.7f + i) * 6.0f;
            float life = ((time * speed + offset) % (HEIGHT - 24)) / (HEIGHT - 24);
            float flicker = 0.6f + 0.4f * Mth.sin(time * 5.0f + i * 1.7f);
            float k = Mth.sin(life * Mth.PI) * flicker;
            HeroGui.light(g, HeroGui.GLOW, x, y, 7.0f + (i % 4), 0.0f, i % 3 == 0 ? 0xFFFF9A3C : 0xFFF2C14E, 0.18f * k);
        }
        g.disableScissor();
    }

    /** Ein Lesezeichen am rechten Rand: Schwert für den Kampf, Spitzhacke für das Handwerk. */
    private void drawTab(GuiGraphicsExtractor g, HeroLevel.Pot p, int mouseX, int mouseY) {
        int x = this.left + WIDTH - 6;
        int y = this.top + TAB_Y + p.ordinal() * (TAB_H + 4);
        boolean open = p == this.pot;
        boolean hover = mouseX >= x && mouseX < x + TAB_W && mouseY >= y && mouseY < y + TAB_H;
        int w = open ? TAB_W + 2 : TAB_W;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, open || hover ? HeroGui.CARD_HOVER : HeroGui.CARD, x, y, w, TAB_H);
        if (open) {
            g.fill(x + 1, y + 2, x + 4, y + TAB_H - 2, 0xFF1A1626);
            g.fill(x + w - 2, y + 3, x + w - 1, y + TAB_H - 3, 0xFFE2B24A);
        }
        g.item(new ItemStack(p == HeroLevel.Pot.COMBAT ? Items.IRON_SWORD : Items.IRON_PICKAXE), x + (w - 16) / 2 + 2, y + (TAB_H - 16) / 2);
        if (!open) {
            g.fill(x, y, x + w, y + TAB_H, 0x55100C18);
        }
        if (hover) {
            String id = p == HeroLevel.Pot.COMBAT ? "combat" : "craft";
            g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable("gui.kingdomsatwar.character.tab." + id)
                    .withStyle(ChatFormatting.GOLD), Component.translatable("gui.kingdomsatwar.character.tab." + id + ".hint")
                    .withStyle(ChatFormatting.GRAY))), mouseX, mouseY);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int realX, int realY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            int mouseX = this.virtual(realX);
            int mouseY = this.virtual(realY);
            g.pose().pushMatrix();
            g.pose().scale(this.fit, this.fit);
            Player player = this.minecraft.player;
            if (player != null) {
                this.drawContent(g, HeroLevel.of(player), mouseX, mouseY);
            }
            super.extractRenderState(g, mouseX, mouseY, a);
            if (this.fit < 1.0f) {
                g.extractDeferredElements(mouseX, mouseY, a);
            }
            g.pose().popMatrix();
        } finally {
            UiMotion.end(g);
        }
    }

    private void drawContent(GuiGraphicsExtractor g, HeroLevel.Hero hero, int mouseX, int mouseY) {
        this.drawHeader(g, hero, mouseX, mouseY);
        List<HeroSkill> skills = HeroSkill.of(this.pot);
        for (HeroSkill.Branch branch : this.branches()) {
            this.drawBranchHead(g, hero, branch, mouseX, mouseY);
        }
        for (HeroSkill skill : skills) {
            if (skill.parent() != null) {
                this.drawLink(g, hero, skill);
            }
        }
        HeroSkill hovered = this.nodeAt(mouseX, mouseY);
        for (HeroSkill skill : skills) {
            this.drawNode(g, hero, skill, skill == hovered);
        }
        // unten zwischen den Knöpfen: wie es geht
        int hx = this.left + 14 + 100 + 8;
        int hw = WIDTH - 2 * (14 + 100 + 8);
        List<FormattedCharSequence> hint = this.font.split(Component.translatable("gui.kingdomsatwar.tree.hint"), Math.round(hw / 0.75f));
        int hy = this.top + HEIGHT - 31 + (hint.size() > 1 ? 0 : 5);
        for (int k = 0; k < Math.min(2, hint.size()); k++) {
            g.pose().pushMatrix();
            g.pose().translate(hx + hw / 2.0f, hy + k * 10);
            g.pose().scale(0.75f, 0.75f);
            g.text(this.font, hint.get(k), -this.font.width(hint.get(k)) / 2, 0, HeroGui.MUTED, false);
            g.pose().popMatrix();
        }
        if (hovered != null) {
            g.setTooltipForNextFrame(this.font, this.lines(this.tooltip(hero, hovered)), mouseX, mouseY);
        }
    }

    /** Kopf: „Talentbaum“, darunter der Topf; rechts die freien Punkte (ein Stern pulsiert, solange welche frei sind). */
    private void drawHeader(GuiGraphicsExtractor g, HeroLevel.Hero hero, int mouseX, int mouseY) {
        int x = this.left + 16;
        int y = this.top + 13;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1.35f, 1.35f);
        Component title = Component.translatable("gui.kingdomsatwar.tree.title");
        g.text(this.font, title, 1, 1, HeroGui.SHADOW, false);
        g.text(this.font, title, 0, 0, 0xFFFFE7A0, false);
        g.pose().popMatrix();
        boolean craft = this.pot == HeroLevel.Pot.CRAFT;
        HeroGui.text(g, this.font, Component.translatable(craft ? "gui.kingdomsatwar.tree.subtitle.craft" : "gui.kingdomsatwar.tree.subtitle.combat"),
                x, y + 16, HeroGui.MUTED);
        int unspent = hero.unspent(this.pot);
        Component points = unspent > 0 ? Component.translatable(craft ? "gui.kingdomsatwar.character.craft_points" : "gui.kingdomsatwar.character.points",
                unspent) : Component.translatable(craft ? "gui.kingdomsatwar.character.craft_points.none" : "gui.kingdomsatwar.character.points.none");
        int right = this.left + WIDTH - 18;
        int pw = this.font.width(points);
        int px = right - pw - (unspent > 0 ? 12 : 0);
        HeroGui.text(g, this.font, points, px, y + 2, unspent > 0 ? HeroGui.GOOD : HeroGui.MUTED);
        if (unspent > 0) {
            float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 4.5f);
            HeroGui.light(g, HeroGui.GLOW, right - 3.5f, y + 5.5f, 20.0f, 0.0f, HeroGui.GOLD, 0.3f + 0.4f * pulse);
            g.text(this.font, "★", right - 7, y + 2, ARGB.color(Math.round(170 + 85 * pulse), 0xFFE7A0), false);
        }
        Component spent = Component.translatable("gui.kingdomsatwar.character.spent", hero.spent(this.pot), hero.earned(this.pot));
        g.pose().pushMatrix();
        g.pose().translate(right, y + 15);
        g.pose().scale(0.75f, 0.75f);
        g.text(this.font, spent, -this.font.width(spent), 0, HeroGui.MUTED, false);
        g.pose().popMatrix();
        if (mouseX >= px && mouseX < right + 2 && mouseY >= y && mouseY < y + 24) {
            g.setTooltipForNextFrame(this.font, this.lines(List.of(spent.copy().withStyle(ChatFormatting.GOLD),
                    Component.translatable(craft ? "gui.kingdomsatwar.character.points.hint_craft" : "gui.kingdomsatwar.character.points.hint")
                            .withStyle(ChatFormatting.GRAY))), mouseX, mouseY);
        }
    }

    /** Oben in der Spalte: Bild des Asts, sein Name und wie viele Punkte darin stecken. */
    private void drawBranchHead(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill.Branch branch, int mouseX, int mouseY) {
        float in = HeroGui.easeOutCubic(HeroGui.span(this.potAge(), 0.05f + branch.index() * 0.05f, 0.35f + branch.index() * 0.05f));
        if (in < 0.5f) {
            return;
        }
        int x = this.colX(branch.index());
        int cw = this.colW();
        int y = this.top + COL_TOP;
        int points = hero.points(branch);
        float cx = x + cw / 2.0f;
        HeroGui.light(g, HeroGui.GLOW, cx, y + 12.0f, 34.0f, 0.0f, branch.color(), points > 0 ? 0.42f : 0.18f);
        g.item(branch.icon(), Math.round(cx) - 8, y + 4);
        Component name = Component.translatable(branch.translationKey());
        HeroGui.centered(g, this.font, name, cx, y + 22, points > 0 ? branch.color() : ARGB.srgbLerp(0.45f, branch.color(), HeroGui.MUTED), 0.8f);
        if (points > 0) {
            String text = String.valueOf(points);
            int tw = this.font.width(text);
            int bx = x + cw - 5 - Math.round(tw * 0.75f);
            g.pose().pushMatrix();
            g.pose().translate(bx, y + 5);
            g.pose().scale(0.75f, 0.75f);
            g.text(this.font, text, 1, 1, HeroGui.SHADOW, false);
            g.text(this.font, text, 0, 0, ARGB.srgbLerp(0.35f, branch.color(), 0xFFFFFFFF), false);
            g.pose().popMatrix();
        }
        if (mouseX >= x && mouseX < x + cw && mouseY >= y && mouseY < y + 32) {
            g.setTooltipForNextFrame(this.font, this.lines(List.of(name.copy().withColor(branch.color() & 0xFFFFFF).withStyle(ChatFormatting.BOLD),
                    Component.translatable(branch.translationKey() + ".desc").withStyle(ChatFormatting.GRAY),
                    Component.translatable("gui.kingdomsatwar.tree.branch_points", points).withStyle(ChatFormatting.YELLOW))), mouseX, mouseY);
        }
    }

    /**
     * Die Linie von einem Knoten zu seinem Nachfolger: eine dunkle Rinne, die sich mit den Punkten des Vorgängers füllt; ist der
     * Nachfolger offen, leuchtet sie, und ein Funke wandert hinüber. Öffnet er sich gerade, läuft ein heller Schein die Linie entlang.
     */
    private void drawLink(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill child) {
        HeroSkill parent = child.parent();
        if (parent == null) {
            return;
        }
        float appear = HeroGui.easeOutCubic(HeroGui.span(this.potAge(), 0.2f + child.row() * 0.09f + child.branch().index() * 0.03f,
                0.5f + child.row() * 0.09f + child.branch().index() * 0.03f));
        if (appear <= 0.01f) {
            return;
        }
        int x0 = this.nodeX(parent);
        int y0 = this.nodeY(parent) + HALF - 1;
        int x1 = this.nodeX(child);
        int y1 = this.nodeY(child) - HALF + 1;
        int my = (y0 + y1) / 2;
        List<int[]> segments = new ArrayList<>();
        if (x0 == x1) {
            segments.add(new int[] {x0, y0, x1, y1});
        } else {
            segments.add(new int[] {x0, y0, x0, my});
            segments.add(new int[] {x0, my, x1, my});
            segments.add(new int[] {x1, my, x1, y1});
        }
        float total = 0.0f;
        for (int[] s : segments) {
            total += Math.abs(s[2] - s[0]) + Math.abs(s[3] - s[1]);
        }
        boolean open = hero.unlocked(child);
        int color = child.color();
        float progress = Mth.clamp(hero.rank(parent) / (float) Math.max(1, child.need()), 0.0f, 1.0f);
        // die Rinne
        for (int[] s : segments) {
            segment(g, s, 1.0f, 2, ARGB.color(Math.round(255 * appear), HeroGui.SHADOW));
            segment(g, s, 1.0f, 1, ARGB.color(Math.round(255 * appear), 0x2A2438));
        }
        // gefüllt bis zum Fortschritt (offen: hell, sonst gedämpft)
        float rest = progress * total * appear;
        int fill = open ? ARGB.srgbLerp(0.15f, color, 0xFFFFFFFF) : ARGB.srgbLerp(0.5f, color, 0xFF15121F);
        for (int[] s : segments) {
            float length = Math.abs(s[2] - s[0]) + Math.abs(s[3] - s[1]);
            float take = Math.min(length, rest);
            if (take > 0.0f && length > 0.0f) {
                segment(g, s, take / length, 1, fill);
            }
            rest -= take;
        }
        if (open) {
            for (int[] s : segments) {
                float cx = (s[0] + s[2]) / 2.0f;
                float cy = (s[1] + s[3]) / 2.0f;
                float w = Math.abs(s[2] - s[0]) + 10.0f;
                float h = Math.abs(s[3] - s[1]) + 10.0f;
                HeroGui.lightRect(g, HeroGui.GLOW, cx, cy, w, h, color, 0.22f * appear);
            }
            // ein Funke wandert zum Nachfolger
            float t = (HeroGui.seconds() * 0.45f + child.ordinal() * 0.37f) % 1.0f;
            float[] at = this.along(segments, t * total);
            float k = Mth.sin(t * Mth.PI);
            HeroGui.light(g, HeroGui.GLOW, at[0], at[1], 12.0f, 0.0f, color, 0.9f * k * appear);
            HeroGui.light(g, HeroGui.SPARKLE, at[0], at[1], 7.0f, 0.0f, 0xFFFFFFFF, 0.8f * k * appear);
        }
        // gerade geöffnet: ein heller Schein läuft die Linie entlang
        long since = Util.getMillis() - this.openAt[child.ordinal()];
        if (this.openAt[child.ordinal()] > 0L && since < 900L) {
            float k = since / 900.0f;
            float[] at = this.along(segments, HeroGui.easeOutCubic(k) * total);
            HeroGui.light(g, HeroGui.GLOW, at[0], at[1], 26.0f, 0.0f, 0xFFFFFFFF, 1.0f - k);
        }
    }

    /** Der Punkt nach {@code distance} Pixeln auf der Linie. */
    private float[] along(List<int[]> segments, float distance) {
        float rest = distance;
        for (int[] s : segments) {
            float length = Math.abs(s[2] - s[0]) + Math.abs(s[3] - s[1]);
            if (rest <= length || s == segments.getLast()) {
                float k = length <= 0.0f ? 1.0f : Mth.clamp(rest / length, 0.0f, 1.0f);
                return new float[] {s[0] + (s[2] - s[0]) * k + 0.5f, s[1] + (s[3] - s[1]) * k + 0.5f};
            }
            rest -= length;
        }
        return new float[] {0.0f, 0.0f};
    }

    /** Ein Stück der Linie (waagerecht oder senkrecht), {@code part} (0–1) davon vom Anfang an, {@code half} Pixel zu jeder Seite. */
    private static void segment(GuiGraphicsExtractor g, int[] s, float part, int half, int color) {
        int ax = s[0];
        int ay = s[1];
        int bx = Math.round(s[0] + (s[2] - s[0]) * part);
        int by = Math.round(s[1] + (s[3] - s[1]) * part);
        if (ax == bx) {
            g.fill(ax - half, Math.min(ay, by) - (half - 1), ax + half, Math.max(ay, by) + half, color);
        } else {
            g.fill(Math.min(ax, bx) - (half - 1), ay - half, Math.max(ax, bx) + half, ay + half, color);
        }
    }

    /** Ein Knoten: Fassung je nach Zustand, das Bild, das Schloss oder der Ring in der Farbe des Asts, darunter die Punkte. */
    private void drawNode(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill skill, boolean hovered) {
        int i = skill.ordinal();
        int cx = this.nodeX(skill);
        int cy = this.nodeY(skill);
        float appear = HeroGui.easeOutBack(HeroGui.span(this.potAge(), 0.12f + skill.row() * 0.09f + skill.branch().index() * 0.03f,
                0.42f + skill.row() * 0.09f + skill.branch().index() * 0.03f));
        if (appear <= 0.01f) {
            return;
        }
        int rank = hero.rank(skill);
        boolean open = hero.unlocked(skill);
        boolean full = rank >= skill.max();
        int color = skill.color();
        long now = Util.getMillis();
        float time = HeroGui.seconds();
        float pulse = 0.5f + 0.5f * Mth.sin(time * 3.0f + i);
        float hover = UiMotion.hover(cx - HALF, cy - HALF, NODE, NODE, hovered);
        float denied = this.deniedAt[i] > 0L ? 1.0f - Mth.clamp((now - this.deniedAt[i]) / 450.0f, 0.0f, 1.0f) : 0.0f;
        float shake = denied > 0.0f ? Mth.sin(now / 16.0f) * 2.5f * denied : 0.0f;
        boolean canSpend = HeroLevel.blocked(hero, skill) == null;
        // Licht dahinter
        if (full) {
            HeroGui.light(g, HeroGui.RAYS, cx, cy, 58.0f * appear, time * 0.4f + i, HeroGui.GOLD, 0.2f);
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 50.0f * appear, 0.0f, HeroGui.GOLD, 0.4f + 0.1f * pulse + 0.15f * hover);
        } else if (open && rank > 0) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 46.0f * appear, 0.0f, color, 0.3f + 0.12f * pulse + 0.2f * hover);
        } else if (canSpend) {
            // offen, noch leer und ein Punkt frei: es lockt
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 40.0f * appear, 0.0f, HeroGui.GOLD, 0.1f + 0.14f * pulse + 0.2f * hover);
        } else if (open) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 36.0f * appear, 0.0f, 0xFFB8B2CC, 0.08f + 0.15f * hover);
        }
        // vom Plus im Charakterfenster: dieser Knoten zeigt sich mit Lichtringen
        if (skill == this.focus) {
            float since = (now - this.openedAt) / 1000.0f;
            if (since < 2.4f) {
                float k = (since % 0.8f) / 0.8f;
                HeroGui.light(g, HeroGui.RING, cx, cy, 30.0f + 34.0f * k, 0.0f, HeroGui.GOLD, (1.0f - k) * 0.9f);
            }
        }
        String shape = skill.mastery() ? "crest" : "round";
        String state = !open ? "locked" : full ? "full" : "open";
        g.pose().pushMatrix();
        g.pose().translate(cx + shake, cy);
        float scale = appear * (1.0f + 0.08f * hover);
        g.pose().scale(scale, scale);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, KingdomsAtWar.id("hero/tree/node_" + shape + "_" + state), -HALF, -HALF, NODE, NODE);
        if (open && rank > 0 && !full) {
            // der Ring in der Farbe des Asts: je mehr Punkte, desto kräftiger
            float k = 0.55f + 0.45f * rank / (float) skill.max();
            g.blitSprite(RenderPipelines.GUI_TEXTURED, KingdomsAtWar.id("hero/tree/ring_" + shape), -HALF, -HALF, NODE, NODE,
                    ARGB.color(Math.round(255 * k), color));
        }
        g.item(skill.icon(), -8, -8);
        if (!open) {
            disc(g, 9, 0xB8100C18);
        } else if (rank == 0) {
            disc(g, 9, 0x48100C18);
        }
        g.pose().popMatrix();
        if (!open) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, LOCK, cx + 4, cy + 3, 7, 9);
        }
        // ein neuer Punkt: Aufblitzen, ein Lichtring und Funken
        if (this.spentAt[i] > 0L) {
            float flash = 1.0f - Mth.clamp((now - this.spentAt[i]) / 650.0f, 0.0f, 1.0f);
            if (flash > 0.0f) {
                int c = full ? HeroGui.GOLD : color;
                HeroGui.light(g, HeroGui.GLOW, cx, cy, 64.0f, 0.0f, c, flash);
                HeroGui.light(g, HeroGui.RING, cx, cy, 28.0f + 30.0f * (1.0f - flash), 0.0f, 0xFFFFFFFF, flash * 0.8f);
                for (int k = 0; k < 6; k++) {
                    float a = k * Mth.TWO_PI / 6.0f + i;
                    float r = 10.0f + 16.0f * (1.0f - flash);
                    HeroGui.light(g, HeroGui.SPARKLE, cx + Mth.cos(a) * r, cy + Mth.sin(a) * r, 8.0f, (1.0f - flash) * 3.0f, 0xFFFFF4D0, flash);
                }
            }
        }
        // gerade geöffnet: ein Lichtring in der Farbe des Asts
        if (this.openAt[i] > 0L) {
            float opened = 1.0f - Mth.clamp((now - this.openAt[i] - 500L) / 900.0f, 0.0f, 1.0f);
            if (opened > 0.0f && now - this.openAt[i] >= 500L) {
                HeroGui.light(g, HeroGui.RING, cx, cy, 24.0f + 48.0f * (1.0f - opened), 0.0f, color, opened);
                HeroGui.light(g, HeroGui.GLOW, cx, cy, 54.0f, 0.0f, 0xFFFFFFFF, opened * 0.55f);
            }
        }
        // die Punkte darunter
        if (appear > 0.6f) {
            String text = rank + "/" + skill.max();
            int textColor = full ? HeroGui.GOLD : rank > 0 ? HeroGui.TEXT : open ? HeroGui.MUTED : 0xFF5A5468;
            HeroGui.centered(g, this.font, Component.literal(text), cx + 0.5f, cy + HALF + 2.0f, textColor, 0.75f);
        }
    }

    /** Eine gefüllte Scheibe mit Radius {@code r} um den Nullpunkt (dunkelt das Bild eines Knotens ab). */
    private static void disc(GuiGraphicsExtractor g, int r, int color) {
        for (int dy = -r; dy < r; dy++) {
            float yy = dy + 0.5f;
            int half = (int) Math.floor(Math.sqrt(r * r - yy * yy));
            if (half > 0) {
                g.fill(-half, dy, half, dy + 1, color);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ Texte

    /** Der Hinweis zu einem Knoten: Name und Punkte, was er tut, was er jetzt bringt und mit dem nächsten Punkt, was ihn öffnet. */
    private List<Component> tooltip(HeroLevel.Hero hero, HeroSkill skill) {
        List<Component> lines = new ArrayList<>();
        int rank = hero.rank(skill);
        lines.add(Component.translatable(skill.translationKey()).withColor(skill.color() & 0xFFFFFF).withStyle(ChatFormatting.BOLD)
                .append(Component.literal("  " + rank + "/" + skill.max()).withStyle(ChatFormatting.YELLOW)));
        HeroLevel.Talent talent = skill.talent();
        boolean base = talent != null && !skill.mastery();
        lines.add(Component.translatable(base ? talent.translationKey() + ".desc" : skill.translationKey() + ".desc").withStyle(ChatFormatting.GRAY));
        if (talent != null) {
            int points = hero.points(talent);
            if (points > 0) {
                lines.add(Component.translatable("gui.kingdomsatwar.character.talent.now", CharacterScreen.effect(talent, points)).withStyle(ChatFormatting.YELLOW));
            }
            if (rank < skill.max()) {
                lines.add(Component.translatable("gui.kingdomsatwar.tree.next", CharacterScreen.effect(talent, points + 1)).withStyle(ChatFormatting.GREEN));
            }
        } else {
            if (rank > 0) {
                lines.add(Component.translatable("gui.kingdomsatwar.character.talent.now", effect(skill, rank)).withStyle(ChatFormatting.YELLOW));
            }
            if (rank < skill.max()) {
                lines.add(Component.translatable("gui.kingdomsatwar.tree.next", effect(skill, rank + 1)).withStyle(ChatFormatting.GREEN));
            }
        }
        HeroSkill parent = skill.parent();
        if (!hero.unlocked(skill) && parent != null) {
            lines.add(Component.translatable("gui.kingdomsatwar.tree.locked", skill.need(), Component.translatable(parent.translationKey()),
                    hero.rank(parent), skill.need()).withStyle(ChatFormatting.RED));
            return lines;
        }
        for (HeroSkill child : skill.children()) {
            if (!hero.unlocked(child)) {
                lines.add(Component.translatable("gui.kingdomsatwar.tree.opens", Component.translatable(child.translationKey()), child.need())
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        String blocked = HeroLevel.blocked(hero, skill);
        if (blocked == null) {
            lines.add(Component.translatable("gui.kingdomsatwar.character.talent.spend").withStyle(ChatFormatting.GOLD));
        } else if (blocked.equals("full")) {
            lines.add(Component.translatable("gui.kingdomsatwar.tree.full").withStyle(ChatFormatting.GOLD));
        } else {
            lines.add(Component.translatable(this.pot == HeroLevel.Pot.CRAFT ? "gui.kingdomsatwar.character.talent.no_craft"
                    : "gui.kingdomsatwar.character.talent.no_points").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    /** Was die Punkte eines neuen Knotens bringen ("4,5 % Wuchtschlag"). */
    static MutableComponent effect(HeroSkill skill, int rank) {
        String key = skill.translationKey() + ".effect";
        return switch (skill) {
            case CRITICAL -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.CRIT_CHANCE * 100.0));
            case BLOODLUST -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.BLOODLUST_HEAL / 2.0));
            case STEADFAST -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.STEADFAST_RESIST * 100.0));
            case FEATHERFALL -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.FEATHERFALL_SAVE * 100.0));
            case MANA_FLOW -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.MANA_SAVE * 100.0));
            case RUNE_LORE -> Component.translatable(key, Math.min(rank * HeroSkill.RUNE_LEVELS,
                    io.github.sirschrolli.kingdomsatwar.rune.RuneForgeMenu.COST - io.github.sirschrolli.kingdomsatwar.rune.RuneForgeMenu.MIN_COST));
            case BLESSED -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.BLESSED_DUNGEON * 100.0),
                    HeroGui.decimal(rank * HeroSkill.BLESSED_TAROT * 100.0));
            case HAGGLER -> Component.translatable(key, rank * HeroSkill.HAGGLE_TENTHS / 10);
            case SMITHING -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.SMITH_ZONE * 100.0));
            case MASTER_SMITH -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.MASTER_SMITH_CHANCE * 100.0));
            case COOKING -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.COOKING_SATURATION * 100.0));
            case SEAFARER -> Component.translatable(key, rank);
            case FORESTER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.FORESTER_SAPLING * 100.0));
            default -> Component.empty();
        };
    }

    private List<FormattedCharSequence> lines(List<Component> components) {
        return components.stream().flatMap(c -> this.font.split(c, 230).stream()).toList();
    }

    // ------------------------------------------------------------------------------------------------ Maus

    @Override
    public boolean mouseClicked(MouseButtonEvent real, boolean doubleClick) {
        MouseButtonEvent event = this.virtual(real);
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            for (HeroLevel.Pot p : HeroLevel.Pot.values()) {
                int x = this.left + WIDTH - 6;
                int y = this.top + TAB_Y + p.ordinal() * (TAB_H + 4);
                if (event.x() >= x && event.x() < x + TAB_W + 2 && event.y() >= y && event.y() < y + TAB_H) {
                    this.open(p);
                    return true;
                }
            }
            HeroSkill skill = this.nodeAt(event.x(), event.y());
            Player player = this.minecraft.player;
            if (skill != null && player != null) {
                this.spend(HeroLevel.of(player), skill);
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Ein Punkt (mit Umschalt fünf) in diesen Knoten – oder ein Kopfschütteln, wenn es nicht geht. */
    private void spend(HeroLevel.Hero hero, HeroSkill skill) {
        if (HeroLevel.blocked(hero, skill) != null) {
            this.deniedAt[skill.ordinal()] = Util.getMillis();
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_PLACE, 0.6f, 0.7f));
            return;
        }
        int times = this.minecraft.hasShiftDown() ? Math.min(5, Math.min(hero.unspent(this.pot), skill.max() - hero.rank(skill))) : 1;
        for (int k = 0; k < times; k++) {
            ClientPacketDistributor.sendToServer(new HeroTalentPayload(skill.ordinal()));
        }
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return super.mouseReleased(this.virtual(event));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return super.mouseDragged(this.virtual(event), dx / this.fit, dy / this.fit);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        return super.mouseScrolled(x / this.fit, y / this.fit, scrollX, scrollY);
    }

    @Override
    public void mouseMoved(double x, double y) {
        super.mouseMoved(x / this.fit, y / this.fit);
    }
}
