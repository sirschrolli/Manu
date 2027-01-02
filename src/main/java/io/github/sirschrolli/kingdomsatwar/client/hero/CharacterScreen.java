package io.github.sirschrolli.kingdomsatwar.client.hero;

import io.github.sirschrolli.kingdomsatwar.hero.Crystals;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.magic.Mana;
import io.github.sirschrolli.kingdomsatwar.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * Das Charakterfenster im dunkelgoldenen Stil der Heldenstufe – seit 3.9.1 über den Knopf „Charakter“ unten im Talentbaum (die Taste K
 * öffnet seitdem gleich den Baum; K schließt auch dieses Fenster):
 *
 * <ul>
 *   <li>links der Held selbst (er folgt der Maus) in goldenem Licht, darunter sein Name, seine Werte mit Namen (Leben, Mana,
 *       Rüstung, Schaden), was er gefunden hat (Herz- und Manakristalle, Biome) und die nächsten Ziele – die Stufen, ab denen sich
 *       Knoten im Talentbaum öffnen;</li>
 *   <li>rechts oben das Abzeichen mit der Stufe (Strahlen drehen sich dahinter) und die Leiste der Heldenerfahrung (sie füllt sich
 *       beim Öffnen) – Ränge, Titel und die Heldenkraft der Stufen gibt es seit dem großen Talentbaum (3.8.0) nicht mehr, alles
 *       steckt im Baum;</li>
 *   <li>darunter, je nach Reiter (zwei Lesezeichen am rechten Rand): der Talentbaum – die freien Talentpunkte, seit 3.9.0 die acht
 *       Wege in zwei Spalten mit ihren Punkten und Kronen (ein Klick zeigt den Weg im Baum), ein großer Knopf zum Baum und daneben, wer
 *       eine Krone trägt, der Knopf für ihre Aura – oder die acht
 *       Fähigkeiten in zwei Spalten (gesperrte grau: ab welcher Stufe sich ihr Knoten öffnet bzw. dass er im Baum wartet; ein Klick
 *       legt eine auf die Fähigkeitstaste oder zeigt ihren Knoten).</li>
 * </ul>
 * Im Hintergrund steigen langsam Glutfunken auf.
 */
public class CharacterScreen extends Screen implements UiTheme.HeroStyle {
    private static final int WIDTH = 324;
    private static final int HEIGHT = 256;
    private static final int LEFT_W = 90;
    private static final int RIGHT_X = 116;
    private static final int CARD_Y = 80;
    /** Höhe des Rahmens mit dem Helden links oben. */
    private static final int MODEL_H = 100;
    private static final int CARD_H = 20;
    private static final int CARD_GAP = 2;
    private static final int TAB_W = 26;
    private static final int TAB_H = 26;
    private static final int TAB_Y = 26;
    private static final int ABILITY_H = 36;
    /** Die Karten der acht Wege im Reiter des Talentbaums (seit 3.9.0 in zwei Spalten), darunter der Knopf zum Baum. */
    private static final int ARM_H = 24;
    private static final int ARM_GAP = 3;
    private static final int ARM_COLS = 2;
    private static final int TREE_BUTTON_Y = CARD_Y + 4 * (ARM_H + ARM_GAP) + 5;
    /** Der Knopf für die Aura der Kronen (rechts neben dem Knopf zum Baum, sobald der Held eine Krone trägt). */
    private static final int AURA_W = 22;
    private static final Identifier HEART = Identifier.withDefaultNamespace("hud/heart/full");
    private static final Identifier ARMOR = Identifier.withDefaultNamespace("hud/armor_full");
    private static final Identifier ROSE = io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("hero/tree/rose");

    /** Die Reiter: der Talentbaum (seit 3.7.2 statt der Karten für Kampf und Handwerk) und die Fähigkeiten. */
    private enum Tab {
        TREE, ABILITIES
    }

    /** Welcher Reiter zuletzt offen war (bleibt, bis das Spiel endet). */
    private static Tab lastTab = Tab.TREE;

    private int left;
    private int top;
    /** Maßstab, in dem das Fenster gezeichnet wird (kleiner als 1, wenn der Bildschirm zu klein ist). */
    private float fit = 1.0f;
    private long openedAt;
    private long tabAt;
    private Tab tab = lastTab;
    /** Der Knopf zum Talentbaum (nur im Reiter des Baums). */
    private @Nullable HeroButton treeButton;
    /** Der Knopf für die Aura der Kronen (seit 3.9.0; nur zu sehen, wenn der Held eine Krone trägt). */
    private @Nullable HeroButton auraButton;

    public CharacterScreen() {
        super(Component.translatable("gui.kingdomsatwar.character.title"));
    }

    @Override
    protected void init() {
        // passt das Fenster nicht ganz auf den Bildschirm (große GUI-Skalierung), wird alles etwas kleiner gezeichnet; gerechnet
        // wird dann in der größeren, gedachten Fläche
        this.fit = HeroGui.fit(WIDTH + TAB_W + 2, HEIGHT + 6);
        int w = Mth.floor(this.width / this.fit);
        int h = Mth.floor(this.height / this.fit);
        // die Lesezeichen ragen rechts heraus: das Ganze bleibt mittig
        this.left = (w - WIDTH - TAB_W + 6) / 2;
        this.top = (h - HEIGHT) / 2;
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
            this.tabAt = this.openedAt;
        }
        int rw = WIDTH - RIGHT_X - 12;
        // seit 3.7.2 verteilt man Punkte nur noch im Talentbaum: hier nur der Weg dorthin
        this.treeButton = null;
        this.auraButton = null;
        if (this.tab == Tab.TREE) {
            this.treeButton = this.addRenderableWidget(HeroButton.text(this.left + RIGHT_X, this.top + TREE_BUTTON_Y, rw,
                    Component.translatable("gui.kingdomsatwar.character.tree.open"), button -> this.minecraft.gui.setScreen(new TalentTreeScreen())));
            // die Aura der Kronen an- und ausschalten: ein kleiner Knopf mit einer Krone, die leuchtet, solange die Aura an ist
            this.auraButton = this.addRenderableWidget(new HeroButton(this.left + RIGHT_X + rw - AURA_W, this.top + TREE_BUTTON_Y, AURA_W, 20,
                    Component.empty(), button -> net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(
                            new io.github.sirschrolli.kingdomsatwar.network.HeroTalentPayload(
                                    io.github.sirschrolli.kingdomsatwar.network.HeroTalentPayload.AURA)), false) {
                @Override
                protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
                    super.extractContents(g, mouseX, mouseY, a);
                    Player player = CharacterScreen.this.minecraft.player;
                    boolean on = player != null && player.getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.HERO_AURA);
                    float cx = this.getX() + this.getWidth() / 2.0f;
                    float cy = this.getY() + this.getHeight() / 2.0f;
                    if (on) {
                        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 3.0f);
                        HeroGui.light(g, HeroGui.GLOW, cx, cy, 26.0f, 0.0f, HeroGui.GOLD, 0.35f + 0.2f * pulse);
                    }
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, TalentTreeScreen.CROWN, Math.round(cx - 7.5f), Math.round(cy - 5.0f), 15, 10,
                            on ? 0xFFFFFFFF : 0xFF6E6880);
                }
            });
        }
        this.updateButtons();
    }

    /**
     * Wo der Talentbaum aufgeht, wenn man einen Weg anklickt: an einem Knoten dieses Wegs, der gerade einen Punkt nehmen kann –
     * sonst an seinem äußersten sichtbaren Knoten.
     */
    private static io.github.sirschrolli.kingdomsatwar.hero.HeroSkill focus(HeroLevel.Hero hero,
            io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.Arm arm) {
        io.github.sirschrolli.kingdomsatwar.hero.HeroSkill best = null;
        io.github.sirschrolli.kingdomsatwar.hero.HeroSkill first = null;
        for (io.github.sirschrolli.kingdomsatwar.hero.HeroSkill skill : io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.values()) {
            if (skill.branch().arm() != arm) {
                continue;
            }
            if (first == null && skill.parent() == null) {
                first = skill;
            }
            if (!hero.revealed(skill)) {
                continue;
            }
            boolean spendable = HeroLevel.blocked(hero, skill) == null;
            boolean bestSpendable = best != null && HeroLevel.blocked(hero, best) == null;
            if (best == null || spendable && !bestSpendable || spendable == bestSpendable && skill.depth() > best.depth()) {
                best = skill;
            }
        }
        return best != null ? best : java.util.Objects.requireNonNull(first);
    }

    /** Wechselt den Reiter (die Karten gleiten neu herein). */
    private void open(Tab next) {
        if (next == this.tab) {
            return;
        }
        this.tab = next;
        lastTab = next;
        this.tabAt = Util.getMillis();
        this.minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1.1f, 0.8f));
        this.rebuildWidgets();
    }

    /** Nur für Vorführungen: einen Reiter öffnen (0 Talentbaum, 1 Fähigkeiten). */
    public void devTab(int index) {
        this.open(Tab.values()[Math.floorMod(index, Tab.values().length)]);
    }

    @Override
    public void tick() {
        this.updateButtons();
    }

    private void updateButtons() {
        Player player = this.minecraft.player;
        if (player == null || this.treeButton == null) {
            return;
        }
        // der Knopf zum Talentbaum: im Hinweis, wie viele Punkte verteilt sind (dort wird auch neu verteilt)
        HeroLevel.Hero hero = HeroLevel.of(player);
        MutableComponent tip = Component.empty();
        tip.append(Component.translatable("gui.kingdomsatwar.character.tree.spent_talent", hero.spent(), hero.earned())
                .withStyle(ChatFormatting.GOLD)).append(Component.literal("\n"));
        tip.append(Component.translatable("gui.kingdomsatwar.character.tree.hint").withStyle(ChatFormatting.WHITE));
        this.treeButton.setTooltip(Tooltip.create(tip));
        // der Knopf der Aura: erst, wenn der Held eine Krone trägt (der Knopf zum Baum macht ihm dann Platz)
        boolean crowned = false;
        for (io.github.sirschrolli.kingdomsatwar.hero.HeroSkill crown : io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.crowns()) {
            crowned |= hero.rank(crown) > 0;
        }
        int rw = WIDTH - RIGHT_X - 12;
        this.treeButton.setWidth(crowned ? rw - AURA_W - 4 : rw);
        if (this.auraButton != null) {
            this.auraButton.visible = crowned;
            boolean on = player.getData(io.github.sirschrolli.kingdomsatwar.registry.ModAttachments.HERO_AURA);
            this.auraButton.setTooltip(Tooltip.create(Component.translatable(on ? "gui.kingdomsatwar.character.aura.on"
                    : "gui.kingdomsatwar.character.aura.off").withStyle(ChatFormatting.GOLD).append(Component.literal("\n"))
                    .append(Component.translatable("gui.kingdomsatwar.character.aura.hint").withStyle(ChatFormatting.GRAY))));
        }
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

    private float age() {
        return (Util.getMillis() - this.openedAt) / 1000.0f;
    }

    // ------------------------------------------------------------------------------------------------ Zeichnen

    /** Mausstelle in der gedachten Fläche des Fensters. */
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
        // die Lesezeichen: die anderen hinter dem Fenster, der offene davor
        for (Tab t : Tab.values()) {
            if (t != this.tab) {
                this.drawTab(g, t, mouseX, mouseY);
            }
        }
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, this.left, this.top, WIDTH, HEIGHT);
        // Tiefe: oben ein Hauch Gold, unten dunkler (seit 2.0)
        g.fillGradient(this.left + 10, this.top + 10, this.left + WIDTH - 10, this.top + 70, 0x1AE2B24A, 0x00E2B24A);
        g.fillGradient(this.left + 10, this.top + HEIGHT - 80, this.left + WIDTH - 10, this.top + HEIGHT - 10, 0x00000000, 0x38000000);
        this.drawTab(g, this.tab, mouseX, mouseY);
        this.embers(g);
        // links: der Held in seinem Rahmen, hinter ihm goldenes Licht und ein Lichtkreis zu seinen Füßen
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.INSET, this.left + 12, this.top + 12, LEFT_W, MODEL_H);
        if (this.minecraft.player != null) {
            int color = HeroGui.levelColor();
            float pulse = 0.85f + 0.15f * Mth.sin(HeroGui.seconds() * 1.6f);
            g.enableScissor(this.left + 13, this.top + 13, this.left + 12 + LEFT_W - 1, this.top + 12 + MODEL_H - 1);
            HeroGui.light(g, HeroGui.GLOW, this.left + 12 + LEFT_W / 2.0f, this.top + 12 + MODEL_H * 0.42f, 130.0f, 0.0f, color, 0.55f * pulse);
            HeroGui.lightRect(g, HeroGui.GLOW, this.left + 12 + LEFT_W / 2.0f, this.top + 12 + MODEL_H - 8.0f, 74.0f, 14.0f, color, 0.9f);
            HeroGui.lightRect(g, HeroGui.GLOW, this.left + 12 + LEFT_W / 2.0f, this.top + 12 + MODEL_H - 8.0f, 40.0f, 6.0f, 0xFFFFF4D0, 0.6f);
            g.disableScissor();
        }
        // die goldene Trennlinie zwischen den Spalten, oben und unten ein Ziernagel
        int lx = this.left + RIGHT_X - 9;
        g.fillGradient(lx, this.top + 16, lx + 1, this.top + HEIGHT - 16, 0x00B5832C, 0xFFB5832C);
        g.fill(lx, this.top + HEIGHT / 2 - 40, lx + 1, this.top + HEIGHT / 2 + 40, 0xFFE2B24A);
        g.fill(lx - 1, this.top + HEIGHT / 2 - 1, lx + 2, this.top + HEIGHT / 2 + 2, 0xFFFFE7A0);
    }

    /** Glutfunken, die langsam im Fenster aufsteigen und flackern (ohne eigenen Zustand: alles aus der Uhrzeit). */
    private void embers(GuiGraphicsExtractor g) {
        float time = HeroGui.seconds();
        g.enableScissor(this.left + 10, this.top + 10, this.left + WIDTH - 10, this.top + HEIGHT - 10);
        for (int i = 0; i < 26; i++) {
            float speed = 7.0f + (i * 37 % 11);
            float offset = (i * 97.3f) % (HEIGHT - 20);
            float y = this.top + HEIGHT - 12 - ((time * speed + offset) % (HEIGHT - 24));
            float x = this.left + 14 + ((i * 71.7f) % (WIDTH - 28)) + Mth.sin(time * 0.7f + i) * 6.0f;
            float life = ((time * speed + offset) % (HEIGHT - 24)) / (HEIGHT - 24);
            float flicker = 0.6f + 0.4f * Mth.sin(time * 5.0f + i * 1.7f);
            float k = Mth.sin(life * Mth.PI) * flicker;
            HeroGui.light(g, HeroGui.GLOW, x, y, 7.0f + (i % 4), 0.0f, i % 3 == 0 ? 0xFFFF9A3C : 0xFFF2C14E, 0.22f * k);
        }
        g.disableScissor();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int realX, int realY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            this.extractWindow(g, realX, realY, a);
        } finally {
            UiMotion.end(g);
        }
    }

    private void extractWindow(GuiGraphicsExtractor g, int realX, int realY, float a) {
        int mouseX = this.virtual(realX);
        int mouseY = this.virtual(realY);
        g.pose().pushMatrix();
        g.pose().scale(this.fit, this.fit);
        Player player = this.minecraft.player;
        if (player != null) {
            this.drawContent(g, player, mouseX, mouseY, realX, realY);
        }
        // die Knöpfe zuletzt: über den Karten
        super.extractRenderState(g, mouseX, mouseY, a);
        if (this.fit < 1.0f) {
            // Tooltips gleich hier, im selben Maßstab und an der richtigen Stelle
            g.extractDeferredElements(mouseX, mouseY, a);
        }
        g.pose().popMatrix();
    }

    private void drawContent(GuiGraphicsExtractor g, Player player, int mouseX, int mouseY, int realX, int realY) {
        HeroLevel.Hero hero = HeroLevel.of(player);
        int x0 = this.left;
        int y0 = this.top;
        // die Figur wird als eigenes Bild eingesetzt (ohne den Maßstab): Lage und Größe auf dem echten Bildschirm
        InventoryScreen.extractEntityInInventoryFollowsMouse(g, this.real(x0 + 13), this.real(y0 + 13), this.real(x0 + 12 + LEFT_W - 1),
                this.real(y0 + 12 + MODEL_H - 5), Math.round(40 * this.fit), 0.0625f, realX, realY, player);
        this.drawLeft(g, player, hero, x0 + 12, y0 + 12 + MODEL_H + 5, mouseX, mouseY);
        int rx = x0 + RIGHT_X;
        int rw = WIDTH - RIGHT_X - 12;
        this.drawHeader(g, player, hero, rx, y0 + 12, rw, mouseX, mouseY);
        if (this.tab == Tab.ABILITIES) {
            this.drawAbilities(g, player, hero, rx, y0, rw, mouseX, mouseY);
            return;
        }
        this.drawTreeTab(g, hero, rx, y0, rw, mouseX, mouseY);
    }

    /**
     * Der Reiter des Talentbaums (seit 3.7.2): oben links die freien Talentpunkte (ein Stern pulsiert, solange welche frei sind), rechts
     * wie viele schon verteilt sind; darunter die acht Wege als Karten – Bild, Name, Punkte und Kronen; kann einer gerade Punkte nehmen,
     * leuchtet seine Karte. Ein Klick zeigt den Weg im Baum. Darunter der Knopf zum Baum und ein Satz, wie er wächst.
     */
    private void drawTreeTab(GuiGraphicsExtractor g, HeroLevel.Hero hero, int rx, int y0, int rw, int mouseX, int mouseY) {
        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 4.5f);
        // die freien Punkte links, die verteilten rechts (zu breit: etwas kleiner)
        int unspent = hero.unspent();
        Component free = unspent > 0 ? Component.translatable("gui.kingdomsatwar.character.points", unspent)
                : Component.translatable("gui.kingdomsatwar.character.points.none");
        Component spent = Component.translatable("gui.kingdomsatwar.character.spent", hero.spent(), hero.earned());
        float need = this.font.width(free) + 13.0f + this.font.width(spent) * 0.75f + 10.0f;
        float scale = Math.min(1.0f, (rw - 4) / need);
        int py = y0 + CARD_Y - 13;
        float px = rx + 2;
        g.pose().pushMatrix();
        g.pose().translate(px, py);
        g.pose().scale(scale, scale);
        HeroGui.text(g, this.font, free, 0, 0, unspent > 0 ? HeroGui.GOOD : HeroGui.MUTED);
        if (unspent > 0) {
            int sx = this.font.width(free) + 3;
            HeroGui.light(g, HeroGui.GLOW, sx + 3.5f, 3.5f, 18.0f, 0.0f, HeroGui.GOLD, 0.3f + 0.4f * pulse);
            g.text(this.font, "★", sx, 0, ARGB.color(Math.round(170 + 85 * pulse), 0xFFE7A0), false);
        }
        g.pose().popMatrix();
        g.pose().pushMatrix();
        g.pose().translate(rx + rw - 2, py + 2);
        g.pose().scale(0.75f * scale, 0.75f * scale);
        g.text(this.font, spent, -this.font.width(spent), 0, HeroGui.MUTED, false);
        g.pose().popMatrix();
        if (mouseX >= rx && mouseX < rx + rw && mouseY >= py - 1 && mouseY < py + 10) {
            g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable("gui.kingdomsatwar.character.spent", hero.spent(),
                    hero.earned()).withStyle(ChatFormatting.GOLD), Component.translatable("gui.kingdomsatwar.character.points.hint", HeroLevel.MAX_LEVEL,
                    HeroLevel.pointsFor(HeroLevel.MAX_LEVEL)).withStyle(ChatFormatting.GRAY))), mouseX, mouseY);
        }
        // die acht Wege (seit 3.9.0 in zwei Spalten)
        io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.Arm[] arms = io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.Arm.values();
        int cw = armWidth(rw);
        for (int i = 0; i < arms.length; i++) {
            this.drawArm(g, hero, arms[i], i, rx + (i % ARM_COLS) * (cw + ARM_GAP), y0 + CARD_Y + i / ARM_COLS * (ARM_H + ARM_GAP), cw, mouseX,
                    mouseY);
        }
        // hinter dem Knopf ein goldener Schein, solange Punkte frei sind
        if (unspent > 0) {
            HeroGui.lightRect(g, HeroGui.GLOW, rx + rw / 2.0f, y0 + TREE_BUTTON_Y + 10.0f, rw + 16.0f, 34.0f, HeroGui.GOLD, 0.16f + 0.18f * pulse);
        }
        // wie er wächst
        float in = HeroGui.easeOutCubic(HeroGui.span(this.tabAge(), 0.3f, 0.7f));
        List<FormattedCharSequence> hint = this.font.split(Component.translatable("gui.kingdomsatwar.character.tree.only"), Math.round((rw - 6) / 0.7f));
        g.pose().pushMatrix();
        g.pose().translate(rx + 3, y0 + TREE_BUTTON_Y + 25);
        g.pose().scale(0.7f, 0.7f);
        for (int k = 0; k < Math.min(3, hint.size()); k++) {
            g.text(this.font, hint.get(k), 0, k * 10, ARGB.color(Math.round(255 * in), HeroGui.MUTED & 0xFFFFFF), false);
        }
        g.pose().popMatrix();
    }

    /** Wie breit eine Karte eines Wegs ist (zwei nebeneinander). */
    private static int armWidth(int rw) {
        return (rw - ARM_GAP * (ARM_COLS - 1)) / ARM_COLS;
    }

    /**
     * Die Karte eines Wegs: Bild, Name in seiner Farbe, darunter die Punkte und (seit 3.9.0) seine Kronen – eine kleine Krone, golden,
     * sobald er eine trägt; ein pulsierender Stern, wenn er gerade einen Punkt nehmen kann. Im Hinweis auch, wie viele Knoten erforscht
     * sind.
     */
    private void drawArm(GuiGraphicsExtractor g, HeroLevel.Hero hero, io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.Arm arm, int index, int x,
            int y, int width, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + ARM_H;
        float slide = HeroGui.easeOutCubic(HeroGui.span(this.tabAge(), 0.05f + index * 0.04f, 0.35f + index * 0.04f));
        x += Math.round(14 * (1.0f - slide));
        int points = 0;
        int explored = 0;
        boolean spendable = false;
        for (io.github.sirschrolli.kingdomsatwar.hero.HeroSkill skill : io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.values()) {
            if (skill.branch().arm() == arm && !skill.legend()) {
                int rank = hero.rank(skill);
                points += rank;
                explored += rank > 0 ? 1 : 0;
                spendable |= HeroLevel.blocked(hero, skill) == null;
            }
        }
        int crowns = 0;
        int worn = 0;
        for (io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.Branch branch : arm.branches()) {
            io.github.sirschrolli.kingdomsatwar.hero.HeroSkill crown = branch.crown();
            if (crown != null) {
                crowns++;
                worn += hero.rank(crown) > 0 ? 1 : 0;
            }
        }
        int color = arm.color();
        if (spendable) {
            float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 3.0f + index);
            HeroGui.lightRect(g, HeroGui.GLOW, x + width / 2.0f, y + ARM_H / 2.0f, width + 8.0f, ARM_H + 8.0f, color, (0.1f + 0.1f * pulse) * slide);
        }
        g.blitSprite(RenderPipelines.GUI_TEXTURED, hover ? HeroGui.CARD_HOVER : HeroGui.CARD, x, y, width, ARM_H, ARGB.white(slide));
        if (slide < 0.5f) {
            return;
        }
        // ein Streifen in der Farbe des Wegs am linken Rand
        g.fill(x + 1, y + 2, x + 3, y + ARM_H - 2, ARGB.color(points > 0 ? 230 : 110, color));
        g.item(arm.icon(), x + 5, y + (ARM_H - 16) / 2);
        int tx = x + 23;
        Component name = Component.translatable(arm.translationKey());
        float nameScale = Math.min(0.9f, (width - 23 - 10) / (float) Math.max(1, this.font.width(name)));
        g.pose().pushMatrix();
        g.pose().translate(tx, y + 3.5f);
        g.pose().scale(nameScale, nameScale);
        HeroGui.text(g, this.font, name, 0, 0, points > 0 ? ARGB.srgbLerp(0.2f, color, 0xFFFFF0D0) : HeroGui.MUTED);
        g.pose().popMatrix();
        // darunter: die Punkte, dann die Kronen dieses Wegs
        Component line = Component.translatable("gui.kingdomsatwar.character.tree.arm_points", points);
        g.pose().pushMatrix();
        g.pose().translate(tx, y + 14.5f);
        g.pose().scale(0.7f, 0.7f);
        g.text(this.font, line, 0, 0, HeroGui.MUTED, false);
        int lx = this.font.width(line) + 6;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, TalentTreeScreen.CROWN, lx, -2, 15, 10, worn > 0 ? 0xFFFFFFFF : 0xFF6E6880);
        g.text(this.font, worn + "/" + crowns, lx + 15, 0, worn > 0 ? HeroGui.GOLD : HeroGui.MUTED, false);
        g.pose().popMatrix();
        if (spendable) {
            float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 4.5f + index);
            HeroGui.light(g, HeroGui.GLOW, x + width - 6.5f, y + 6.5f, 14.0f, 0.0f, HeroGui.GOLD, 0.25f + 0.3f * pulse);
            g.text(this.font, "★", x + width - 10, y + 3, ARGB.color(Math.round(170 + 85 * pulse), 0xFFE7A0), false);
        }
        if (hover) {
            List<Component> tip = new ArrayList<>();
            tip.add(name.copy().withColor(color & 0xFFFFFF).withStyle(ChatFormatting.BOLD));
            tip.add(Component.translatable(arm.translationKey() + ".desc").withStyle(ChatFormatting.GRAY));
            tip.add(Component.translatable("gui.kingdomsatwar.character.tree.arm", points, explored).withStyle(ChatFormatting.YELLOW));
            tip.add(Component.translatable("gui.kingdomsatwar.tree.crowns", worn, crowns).withStyle(worn > 0 ? ChatFormatting.GOLD
                    : ChatFormatting.DARK_GRAY));
            if (spendable) {
                tip.add(Component.translatable("gui.kingdomsatwar.character.tree.arm_ready").withStyle(ChatFormatting.GREEN));
            }
            tip.add(Component.translatable("gui.kingdomsatwar.character.tree.arm_click").withStyle(ChatFormatting.GOLD));
            g.setTooltipForNextFrame(this.font, this.lines(tip), mouseX, mouseY);
        }
    }

    /** Die Karte des Wegs unter der Maus im Reiter des Talentbaums (oder null). */
    private io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.@Nullable Arm armAt(double mx, double my) {
        int rx = this.left + RIGHT_X;
        int rw = WIDTH - RIGHT_X - 12;
        int cw = armWidth(rw);
        io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.Arm[] arms = io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.Arm.values();
        for (int i = 0; i < arms.length; i++) {
            int x = rx + (i % ARM_COLS) * (cw + ARM_GAP);
            int y = this.top + CARD_Y + i / ARM_COLS * (ARM_H + ARM_GAP);
            if (mx >= x && mx < x + cw && my >= y && my < y + ARM_H) {
                return arms[i];
            }
        }
        return null;
    }

    private float tabAge() {
        return (Util.getMillis() - this.tabAt) / 1000.0f;
    }

    /** Ein Lesezeichen am rechten Rand: Bild des Reiters, der offene hell und ans Fenster angeschlossen. */
    private void drawTab(GuiGraphicsExtractor g, Tab t, int mouseX, int mouseY) {
        int x = this.left + WIDTH - 6;
        int y = this.top + TAB_Y + t.ordinal() * (TAB_H + 4);
        boolean open = t == this.tab;
        boolean hover = mouseX >= x && mouseX < x + TAB_W && mouseY >= y && mouseY < y + TAB_H;
        int w = open ? TAB_W + 2 : TAB_W;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, open || hover ? HeroGui.CARD_HOVER : HeroGui.CARD, x, y, w, TAB_H);
        if (open) {
            g.fill(x + 1, y + 2, x + 4, y + TAB_H - 2, 0xFF1A1626);
            g.fill(x + w - 2, y + 3, x + w - 1, y + TAB_H - 3, 0xFFE2B24A);
        }
        int ix = x + (w - 16) / 2 + 2;
        int iy = y + (TAB_H - 16) / 2;
        switch (t) {
            case TREE -> g.blitSprite(RenderPipelines.GUI_TEXTURED, ROSE, ix - 3, iy - 3, 22, 22);
            case ABILITIES -> g.blitSprite(RenderPipelines.GUI_TEXTURED, io.github.sirschrolli.kingdomsatwar.hero.HeroAbility.WHIRLWIND.icon(), ix - 2,
                    iy - 2, 20, 20);
        }
        if (!open) {
            g.fill(x, y, x + w, y + TAB_H, 0x55100C18);
        }
        if (hover) {
            g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable("gui.kingdomsatwar.character.tab." + t.name().toLowerCase(
                    java.util.Locale.ROOT)).withStyle(ChatFormatting.GOLD), Component.translatable("gui.kingdomsatwar.character.tab."
                    + t.name().toLowerCase(java.util.Locale.ROOT) + ".hint").withStyle(ChatFormatting.GRAY))), mouseX, mouseY);
        }
    }

    /** Stelle der gedachten Fläche auf dem echten Bildschirm. */
    private int real(int virtual) {
        return Math.round(virtual * this.fit);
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

    @Override
    public boolean mouseClicked(MouseButtonEvent real, boolean doubleClick) {
        MouseButtonEvent event = this.virtual(real);
        // (seit 26.x zählt das Spiel die Maustasten wie SDL: links 1, Mitte 2, rechts 3)
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            for (Tab t : Tab.values()) {
                int x = this.left + WIDTH - 6;
                int y = this.top + TAB_Y + t.ordinal() * (TAB_H + 4);
                if (event.x() >= x && event.x() < x + TAB_W + 2 && event.y() >= y && event.y() < y + TAB_H) {
                    this.open(t);
                    return true;
                }
            }
            if (this.tab == Tab.TREE && this.minecraft.player != null) {
                // ein Weg: der Talentbaum geht dort auf
                io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.Arm arm = this.armAt(event.x(), event.y());
                if (arm != null) {
                    this.minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                            net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1.2f, 0.8f));
                    this.minecraft.gui.setScreen(new TalentTreeScreen(focus(HeroLevel.of(this.minecraft.player), arm)));
                    return true;
                }
            }
            if (this.tab == Tab.ABILITIES && this.minecraft.player != null) {
                io.github.sirschrolli.kingdomsatwar.hero.HeroAbility ability = this.abilityAt(event.x(), event.y());
                if (ability != null) {
                    HeroLevel.Hero hero = HeroLevel.of(this.minecraft.player);
                    if (ability.unlocked(hero)) {
                        AbilityClient.select(this.minecraft.player, ability);
                        this.minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                                net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 0.8f));
                    } else if (hero.revealed(ability.skill())) {
                        // noch nicht gelernt, aber im Baum zu sehen: dort aufschlagen
                        this.minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                                net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1.2f, 0.8f));
                        this.minecraft.gui.setScreen(new TalentTreeScreen(ability.skill()));
                    } else {
                        this.minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                                net.minecraft.sounds.SoundEvents.CHAIN_PLACE, 0.6f, 0.6f));
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** Die Karte einer Fähigkeit unter der Maus (zwei Spalten, vier Reihen). */
    private io.github.sirschrolli.kingdomsatwar.hero.@Nullable HeroAbility abilityAt(double mx, double my) {
        int rx = this.left + RIGHT_X;
        int rw = WIDTH - RIGHT_X - 12;
        int cw = (rw - 4) / 2;
        io.github.sirschrolli.kingdomsatwar.hero.HeroAbility[] all = io.github.sirschrolli.kingdomsatwar.hero.HeroAbility.values();
        for (int i = 0; i < all.length; i++) {
            int x = rx + (i % 2) * (cw + 4);
            int y = this.top + CARD_Y + (i / 2) * (ABILITY_H + 2);
            if (mx >= x && mx < x + cw && my >= y && my < y + ABILITY_H) {
                return all[i];
            }
        }
        return null;
    }

    /**
     * Der Reiter der Fähigkeiten: oben wie viele gelernt sind und welche Taste sie auslöst, darunter acht Karten – Bild in einer
     * Fassung, Name und Zustand: ab welcher Stufe sich ihr Knoten im Talentbaum öffnet, dass er dort wartet, wie lange sie ruht oder
     * dass sie bereit ist; die gewählte golden gerahmt.
     */
    private void drawAbilities(GuiGraphicsExtractor g, Player player, HeroLevel.Hero hero, int rx, int y0, int rw, int mouseX, int mouseY) {
        int level = hero.level();
        int count = io.github.sirschrolli.kingdomsatwar.hero.HeroAbility.count(hero);
        Component head = Component.translatable("gui.kingdomsatwar.character.abilities", count,
                io.github.sirschrolli.kingdomsatwar.hero.HeroAbility.values().length);
        HeroGui.text(g, this.font, head, rx + 2, y0 + CARD_Y - 13, count > 0 ? HeroGui.TEXT : HeroGui.MUTED);
        Component key = Component.translatable("gui.kingdomsatwar.character.abilities.key",
                io.github.sirschrolli.kingdomsatwar.client.ModKeyMappings.ABILITY.getTranslatedKeyMessage());
        g.pose().pushMatrix();
        g.pose().translate(rx + rw - 2, y0 + CARD_Y - 11);
        g.pose().scale(0.75f, 0.75f);
        g.text(this.font, key, -this.font.width(key), 0, HeroGui.MUTED, false);
        g.pose().popMatrix();
        io.github.sirschrolli.kingdomsatwar.hero.HeroAbilities.State state = io.github.sirschrolli.kingdomsatwar.hero.HeroAbilities.state(player);
        io.github.sirschrolli.kingdomsatwar.hero.HeroAbility selected = state.selectedAbility();
        int cw = (rw - 4) / 2;
        io.github.sirschrolli.kingdomsatwar.hero.HeroAbility[] all = io.github.sirschrolli.kingdomsatwar.hero.HeroAbility.values();
        for (int i = 0; i < all.length; i++) {
            io.github.sirschrolli.kingdomsatwar.hero.HeroAbility ability = all[i];
            int x = rx + (i % 2) * (cw + 4);
            int y = y0 + CARD_Y + (i / 2) * (ABILITY_H + 2);
            float slide = HeroGui.easeOutCubic(HeroGui.span(this.tabAge(), 0.03f + i * 0.04f, 0.33f + i * 0.04f));
            x += Math.round(12 * (1.0f - slide));
            boolean unlocked = ability.unlocked(hero);
            // noch nicht gelernt: öffnet sich ihr Knoten erst auf einer späteren Stufe, oder wartet er schon im Baum?
            boolean waiting = !unlocked && level >= ability.level();
            boolean hover = mouseX >= x && mouseX < x + cw && mouseY >= y && mouseY < y + ABILITY_H;
            boolean chosen = unlocked && ability == selected;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, hover ? HeroGui.CARD_HOVER : HeroGui.CARD, x, y, cw, ABILITY_H, ARGB.white(slide));
            if (slide < 0.5f) {
                continue;
            }
            if (chosen) {
                float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 3.0f);
                HeroGui.lightRect(g, HeroGui.GLOW, x + cw / 2.0f, y + ABILITY_H / 2.0f, cw + 10.0f, ABILITY_H + 10.0f, ability.color(), 0.18f + 0.12f * pulse);
                g.fill(x, y, x + cw, y + 1, 0xFFE2B24A);
                g.fill(x, y + ABILITY_H - 1, x + cw, y + ABILITY_H, 0xFFB5832C);
                g.fill(x, y, x + 1, y + ABILITY_H, 0xFFE2B24A);
                g.fill(x + cw - 1, y, x + cw, y + ABILITY_H, 0xFFB5832C);
            }
            // die Fassung mit dem Bild
            int ix = x + 5;
            int iy = y + (ABILITY_H - 24) / 2;
            if (unlocked) {
                HeroGui.light(g, HeroGui.GLOW, ix + 12.0f, iy + 12.0f, 34.0f, 0.0f, ability.color(), hover || chosen ? 0.45f : 0.2f);
            } else if (waiting) {
                // wartet im Baum: ein leiser Schimmer in ihrer Farbe
                float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 2.5f + i);
                HeroGui.light(g, HeroGui.GLOW, ix + 12.0f, iy + 12.0f, 30.0f, 0.0f, ability.color(), 0.08f + 0.1f * pulse);
            }
            g.fill(ix - 1, iy - 1, ix + 25, iy + 25, 0xFF0B0910);
            g.fill(ix, iy, ix + 24, iy + 24, unlocked ? 0xFF221A33 : 0xFF17141F);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, ability.icon(), ix, iy, 24, 24, unlocked ? 0xFFFFFFFF : waiting ? 0xFF8C849E : 0xFF4A4458);
            long rest = unlocked ? io.github.sirschrolli.kingdomsatwar.hero.HeroAbilities.cooldown(player, ability) : 0L;
            if (rest > 0L) {
                int h = Mth.clamp(Mth.ceil(24.0f * rest / ability.cooldownTicks(hero)), 0, 24);
                g.fill(ix, iy + 24 - h, ix + 24, iy + 24, 0x9A0C0814);
            }
            if (!unlocked) {
                // das Schloss in der Ecke der Fassung
                g.blitSprite(RenderPipelines.GUI_TEXTURED, TalentTreeScreen.LOCK, ix + 15, iy + 15, 9, 9, waiting ? 0xFFE7C47A : 0xFF8F86A3);
            }
            // Name (zu lang für eine Zeile: auf zwei verteilt) und Zustand
            int tx = ix + 29;
            Component abilityName = Component.translatable(ability.translationKey());
            int room = x + cw - 3 - tx;
            List<FormattedCharSequence> nameLines = this.font.width(abilityName) * 0.8f > room
                    ? this.font.split(abilityName, Math.round(room / 0.8f)) : List.of(abilityName.getVisualOrderText());
            int nameColor = unlocked ? ability.color() : HeroGui.MUTED;
            for (int k = 0; k < Math.min(2, nameLines.size()); k++) {
                g.pose().pushMatrix();
                g.pose().translate(tx, y + (nameLines.size() > 1 ? 3 : 6) + k * 8);
                g.pose().scale(0.8f, 0.8f);
                g.text(this.font, nameLines.get(k), 0, 0, nameColor, false);
                g.pose().popMatrix();
            }
            Component line;
            int color;
            if (waiting) {
                line = Component.translatable("gui.kingdomsatwar.character.ability.in_tree");
                color = 0xFFE7C47A;
            } else if (!unlocked) {
                line = Component.translatable("gui.kingdomsatwar.character.ability.from", ability.level());
                color = HeroGui.MUTED;
            } else if (rest > 0L) {
                line = Component.translatable("gui.kingdomsatwar.character.ability.rest", (rest + 19L) / 20L);
                color = 0xFFFFE0A0;
            } else {
                line = Component.translatable(chosen ? "gui.kingdomsatwar.character.ability.chosen" : "gui.kingdomsatwar.character.ability.ready");
                color = chosen ? HeroGui.GOLD : HeroGui.GOOD;
            }
            g.pose().pushMatrix();
            g.pose().translate(tx, y + (nameLines.size() > 1 ? 22 : 19));
            g.pose().scale(0.75f, 0.75f);
            g.text(this.font, line, 0, 0, color, false);
            g.pose().popMatrix();
            if (hover) {
                List<Component> tip = new ArrayList<>();
                tip.add(Component.translatable(ability.translationKey()).withColor(ability.color() & 0xFFFFFF).withStyle(ChatFormatting.BOLD));
                tip.add(Component.translatable(ability.translationKey() + ".desc").withStyle(ChatFormatting.GRAY));
                int seconds = Math.round(ability.cooldownTicks(hero) / 20.0f);
                tip.add(Component.translatable("gui.kingdomsatwar.character.ability.cooldown", seconds).withStyle(ChatFormatting.DARK_AQUA));
                if (unlocked) {
                    tip.add(Component.translatable("gui.kingdomsatwar.character.ability.rank", hero.rank(ability.skill()), ability.skill().max())
                            .withStyle(ChatFormatting.YELLOW));
                    tip.add(Component.translatable(chosen ? "gui.kingdomsatwar.character.ability.on_key" : "gui.kingdomsatwar.character.ability.click",
                            io.github.sirschrolli.kingdomsatwar.client.ModKeyMappings.ABILITY.getTranslatedKeyMessage()).withStyle(ChatFormatting.GOLD));
                } else if (waiting) {
                    tip.add(Component.translatable("gui.kingdomsatwar.character.ability.waiting").withStyle(ChatFormatting.GOLD));
                } else {
                    tip.add(Component.translatable("gui.kingdomsatwar.character.ability.locked", ability.level()).withStyle(ChatFormatting.DARK_GRAY));
                }
                g.setTooltipForNextFrame(this.font, this.lines(tip), mouseX, mouseY);
            }
        }
    }

    /** Kopf: Abzeichen mit Stufe, "Heldenstufe N", Name und wie weit der Weg reicht, die Leiste (füllt sich beim Öffnen) mit Zahlen. */
    private void drawHeader(GuiGraphicsExtractor g, Player player, HeroLevel.Hero hero, int x, int y, int width, int mouseX, int mouseY) {
        int color = HeroGui.levelColor();
        float open = HeroGui.easeOutBack(HeroGui.span(this.age(), 0.0f, 0.5f));
        HeroGui.emblem(g, this.font, hero.level(), x + 25, y + 25, 0.6f + 0.4f * open, Math.min(1.0f, this.age() * 4.0f), 1.0f, true);
        int tx = x + 56;
        g.pose().pushMatrix();
        g.pose().translate(tx, y + 3);
        g.pose().scale(1.25f, 1.25f);
        Component title = Component.translatable("gui.kingdomsatwar.character.level", hero.level());
        g.text(this.font, title, 1, 1, 0xFF0B0910, false);
        g.text(this.font, title, 0, 0, 0xFFFFE7A0, false);
        g.pose().popMatrix();
        HeroGui.text(g, this.font, player.getName(), tx, y + 17, ARGB.srgbLerp(0.25f, color, 0xFFFFF0D0));
        Component of = Component.translatable("gui.kingdomsatwar.character.level_of", HeroLevel.MAX_LEVEL);
        g.pose().pushMatrix();
        g.pose().translate(x + width - 2, y + 18);
        g.pose().scale(0.75f, 0.75f);
        g.text(this.font, of, -this.font.width(of), 0, HeroGui.MUTED, false);
        g.pose().popMatrix();
        // Leiste
        float progress = HeroLevel.progress(hero.experience()) * HeroGui.easeOutCubic(HeroGui.span(this.age(), 0.15f, 0.9f));
        int bw = width - 56;
        HeroGui.bar(g, tx, y + 29, bw, 9, progress, progress, 0.0f, color);
        boolean max = hero.level() >= HeroLevel.MAX_LEVEL;
        Component numbers = max ? Component.translatable("gui.kingdomsatwar.character.experience.max", HeroGui.number(hero.experience()))
                : Component.translatable("gui.kingdomsatwar.character.experience", HeroGui.number(hero.experience()),
                        HeroGui.number(HeroLevel.total(hero.level() + 1)));
        g.pose().pushMatrix();
        g.pose().translate(tx + bw, y + 41);
        g.pose().scale(0.75f, 0.75f);
        g.text(this.font, numbers, -this.font.width(numbers), 0, HeroGui.MUTED, false);
        g.pose().popMatrix();
        if (!max) {
            // links: wie viel bis zur nächsten Stufe fehlt (in Gold)
            Component rest = Component.translatable("gui.kingdomsatwar.character.to_next", HeroGui.number(HeroLevel.total(hero.level() + 1)
                    - hero.experience()));
            if (this.font.width(rest) * 0.75f + this.font.width(numbers) * 0.75f + 6 <= bw) {
                g.pose().pushMatrix();
                g.pose().translate(tx, y + 41);
                g.pose().scale(0.75f, 0.75f);
                g.text(this.font, rest, 0, 0, ARGB.srgbLerp(0.35f, color, 0xFFEDE3C8), false);
                g.pose().popMatrix();
            }
        }
        if (mouseX >= x && mouseX < tx + bw && mouseY >= y && mouseY < y + 27) {
            g.setTooltipForNextFrame(this.font, this.lines(this.levelLines(player, hero)), mouseX, mouseY);
        }
        if (mouseX >= tx && mouseX < tx + bw && mouseY >= y + 27 && mouseY < y + 48) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.kingdomsatwar.character.sources.title").withStyle(ChatFormatting.GOLD));
            if (!max) {
                lines.add(Component.translatable("gui.kingdomsatwar.character.next", HeroGui.number(HeroLevel.total(hero.level() + 1) - hero.experience()),
                        hero.level() + 1).withStyle(ChatFormatting.YELLOW));
            }
            lines.add(Component.translatable("gui.kingdomsatwar.character.sources").withStyle(ChatFormatting.GRAY));
            g.setTooltipForNextFrame(this.font, this.lines(lines), mouseX, mouseY);
        }
    }

    /**
     * Was die Punkte eines Talents zusammen bringen ("+1,5 Schaden"; die Zähigkeit in der Meisterschaft auch die Härte, die
     * Angelkunst dazu das Glück beim Angeln). Die Punkte der Großmeisterschaft zählen halb.
     */
    static Component effect(HeroLevel.Talent talent, int points) {
        double first = talent.value(points);
        if (talent == HeroLevel.Talent.FISHING) {
            first = Math.min(first, HeroLevel.FISHING_HASTE_CAP * 100.0);
        } else if (talent == HeroLevel.Talent.FARMING) {
            first = Math.min(first, 100.0);
        }
        double mastered = HeroLevel.mastered(points);
        if (mastered > 0.0) {
            double second = switch (talent) {
                case ARCHERY -> HeroLevel.ARCHERY_SAVE * mastered * 100.0;
                case MINING -> HeroLevel.MINING_DOUBLE * mastered * 100.0;
                case WOODCUTTING -> HeroLevel.WOOD_EXTRA * mastered * 100.0;
                case FARMING -> Math.min(100.0, HeroLevel.FARM_REPLANT * mastered * 100.0);
                case FISHING -> HeroLevel.FISHING_LUCK * mastered;
                case TOUGHNESS -> HeroLevel.masteryToughness(points);
                default -> -1.0;
            };
            if (second >= 0.0) {
                return Component.translatable(talent.translationKey() + ".effect_mastery", HeroGui.decimal(first), HeroGui.decimal(second));
            }
        }
        return Component.translatable(talent.translationKey() + ".effect", HeroGui.decimal(first));
    }

    /** Unter der Maus am Kopf: die Stufe, wie viele Punkte verteilt sind und was die Heldentalente des Baums bringen. */
    private List<Component> levelLines(Player player, HeroLevel.Hero hero) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.kingdomsatwar.character.level.tip", hero.level(), HeroLevel.MAX_LEVEL).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("gui.kingdomsatwar.character.level.hint").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.kingdomsatwar.character.spent", hero.spent(), hero.earned()).withStyle(ChatFormatting.YELLOW));
        lines.addAll(this.heroLines(player, hero));
        return lines;
    }

    /**
     * Was die Heldentalente des Baums gerade bringen (Herz, Hand, Haut und Geist – seit 3.8.0 statt der Heldenkraft der Stufen), für den
     * Vampir, wie Tag und Nacht und das Blut wirken, und für den Unsterblichen, ob das Licht bereit ist.
     */
    private List<Component> heroLines(Player player, HeroLevel.Hero hero) {
        List<Component> lines = new ArrayList<>();
        double health = HeroLevel.heartHealth(hero);
        if (health > 0.0) {
            lines.add(Component.translatable("gui.kingdomsatwar.character.might.health", HeroGui.decimal(health / 2.0)).withStyle(ChatFormatting.RED));
        }
        double might = HeroLevel.mightDamage(hero);
        if (might > 0.0) {
            lines.add(Component.translatable("gui.kingdomsatwar.character.might.damage", HeroGui.decimal2(might)).withStyle(ChatFormatting.YELLOW));
        }
        if (io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.isVampire(player)) {
            // seit 2.2.4: die Heldenkraft bleibt dem Vampir ganz – Tag und Nacht wirken nur auf Faust und Waffe
            lines.add(Component.translatable("gui.kingdomsatwar.character.vampire.keeps").withStyle(ChatFormatting.DARK_RED));
            var phase = io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.phase(player.level());
            if (phase != io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.Phase.NONE) {
                lines.add(Component.translatable("gui.kingdomsatwar.character.vampire." + (phase == io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.Phase.DAY
                        ? "day" : "night")).withStyle(phase == io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.Phase.DAY ? ChatFormatting.GOLD
                        : ChatFormatting.BLUE));
            }
            int blood = io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.blood(player);
            if (blood > 0) {
                lines.add(Component.translatable("gui.kingdomsatwar.character.vampire.blood", HeroGui.decimal(
                        io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.bloodDamage(blood))).withStyle(ChatFormatting.RED));
            }
        }
        int mana = HeroLevel.spiritMana(hero);
        if (mana > 0) {
            lines.add(Component.translatable("gui.kingdomsatwar.character.might.mana", mana, Math.round(
                    io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.HERO_SPIRIT_REGEN * hero.rank(io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.HERO_SPIRIT)
                            * 100.0f)).withStyle(ChatFormatting.AQUA));
        }
        double toughness = HeroLevel.hideToughness(hero);
        if (toughness > 0.0) {
            lines.add(Component.translatable("gui.kingdomsatwar.character.might.toughness", HeroGui.decimal(toughness)).withStyle(ChatFormatting.WHITE));
        }
        float legend = HeroLevel.legend(hero);
        if (legend > 0.0f) {
            // die Legende (seit 1.0 Beta 7)
            lines.add(Component.translatable("gui.kingdomsatwar.character.legend", HeroGui.decimal(legend * 100.0))
                    .withColor(io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.LEGEND_COLOR & 0xFFFFFF));
        }
        if (HeroLevel.immortal(player)) {
            long rest = HeroLevel.immortalCooldown(player);
            lines.add(rest <= 0L ? Component.translatable("gui.kingdomsatwar.character.immortal.ready").withStyle(ChatFormatting.GOLD)
                    : Component.translatable("gui.kingdomsatwar.character.immortal.rest", (rest + 1199L) / 1200L).withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    /** Links unter dem Bild: die Werte mit Bild und Namen, was er gefunden hat, und die nächsten Ziele. */
    private void drawLeft(GuiGraphicsExtractor g, Player player, HeroLevel.Hero hero, int x, int y, int mouseX, int mouseY) {
        int line = 10;
        int w = LEFT_W;
        int sy = y;
        // die Werte: Bild, Name, Zahl (rechtsbündig) – jede zweite Zeile ein Hauch heller
        for (int i = 0; i < 4; i++) {
            int ry = sy + i * line;
            if (i % 2 == 0) {
                g.fill(x, ry - 1, x + w, ry + line - 1, 0x0FFFFFFF);
            }
            String value;
            String key;
            switch (i) {
                case 0 -> {
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, HEART, x + 2, ry, 9, 9);
                    key = "health";
                    value = HeroGui.decimal(player.getMaxHealth() / 2.0);
                }
                case 1 -> {
                    icon(g, new ItemStack(ModItems.MANA_CRYSTAL.get()), x + 1, ry - 1);
                    key = "mana";
                    value = String.valueOf(Math.round(Mana.maxFor(player)));
                }
                case 2 -> {
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, ARMOR, x + 2, ry, 9, 9);
                    key = "armor";
                    value = HeroGui.decimal(player.getAttributeValue(Attributes.ARMOR));
                }
                default -> {
                    icon(g, new ItemStack(Items.IRON_SWORD), x + 1, ry - 1);
                    key = "damage";
                    value = HeroGui.decimal(damage(player, hero));
                }
            }
            g.text(this.font, Component.translatable("gui.kingdomsatwar.character.stat." + key), x + 14, ry + 1, HeroGui.MUTED, false);
            HeroGui.text(g, this.font, Component.literal(value), x + w - 2 - this.font.width(value), ry + 1, HeroGui.TEXT);
        }
        if (mouseX >= x && mouseX < x + w && mouseY >= sy - 1 && mouseY < sy + 4 * line - 1) {
            List<Component> lines = new ArrayList<>(List.of(Component.translatable("gui.kingdomsatwar.character.stats")
                    .withStyle(ChatFormatting.GOLD), Component.translatable("gui.kingdomsatwar.character.stats.hint").withStyle(ChatFormatting.GRAY)));
            lines.addAll(this.heroLines(player, hero));
            g.setTooltipForNextFrame(this.font, this.lines(lines), mouseX, mouseY);
        }
        // was er gefunden hat: Herz- und Manakristalle, Biome – in einer Zeile
        Crystals.Count crystals = Crystals.of(player);
        int cy = sy + 4 * line + 4;
        g.fillGradient(x + 4, cy - 2, x + w / 2, cy - 1, 0x00B5832C, 0xFFB5832C);
        g.fillGradient(x + w / 2, cy - 2, x + w - 4, cy - 1, 0xFFB5832C, 0x00B5832C);
        icon(g, new ItemStack(ModItems.HEART_CRYSTAL.get()), x, cy + 1);
        g.text(this.font, String.valueOf(crystals.hearts()), x + 12, cy + 3, crystals.hearts() >= Crystals.MAX ? HeroGui.GOLD : HeroGui.TEXT, false);
        icon(g, new ItemStack(ModItems.MANA_CRYSTAL.get()), x + 31, cy + 1);
        g.text(this.font, String.valueOf(crystals.mana()), x + 43, cy + 3, crystals.mana() >= Crystals.MAX ? HeroGui.GOLD : HeroGui.TEXT, false);
        icon(g, new ItemStack(Items.FILLED_MAP), x + 62, cy + 1);
        g.text(this.font, String.valueOf(hero.discoveries()), x + 74, cy + 3, HeroGui.TEXT, false);
        if (mouseX >= x && mouseX < x + w && mouseY >= cy && mouseY < cy + 12) {
            g.setTooltipForNextFrame(this.font, this.lines(List.of(
                    Component.translatable("gui.kingdomsatwar.character.hearts", crystals.hearts(), Crystals.MAX).withStyle(ChatFormatting.RED),
                    Component.translatable("gui.kingdomsatwar.character.mana", crystals.mana(), Crystals.MAX).withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.kingdomsatwar.character.biomes", hero.discoveries()).withStyle(ChatFormatting.GREEN))),
                    mouseX, mouseY);
        }
        // darunter: die nächsten Ziele (bis zum unteren Rand ist Platz)
        this.drawGoal(g, hero, x, cy + 16, w, this.top + HEIGHT - 14, mouseX, mouseY);
    }

    /**
     * Das nächste Ziel (seit 1.12; seit 3.8.0 die nächste Stufe, ab der sich Knoten im Talentbaum öffnen) – mit Bild (das des Knotens,
     * den er schon sieht, sonst ein Schloss), Name, wie viele Stufen noch fehlen, und einer Leiste vom letzten erreichten Ziel bis
     * dorthin; ist Platz, darunter klein die Ziele danach. Unter der Maus: was es bringt und die Ziele danach.
     */
    private void drawGoal(GuiGraphicsExtractor g, HeroLevel.Hero hero, int x, int y, int w, int bottom, int mouseX, int mouseY) {
        HeroGoals.Goal goal = HeroGoals.next(hero);
        int room = bottom - y;
        if (room < 14) {
            return;
        }
        float in = HeroGui.easeOutCubic(HeroGui.span(this.age(), 0.35f, 0.85f));
        boolean full = room >= 25;
        int ry = y;
        if (full) {
            // die Überschrift sitzt in der goldenen Linie
            Component head = Component.translatable(goal == null ? "gui.kingdomsatwar.character.goal.done" : "gui.kingdomsatwar.character.goal");
            float hw = this.font.width(head) * 0.75f;
            int mid = y + 3;
            g.fillGradient(x + 4, mid, Math.round(x + w / 2.0f - hw / 2.0f - 3), mid + 1, 0x00B5832C, 0xFFB5832C);
            g.fillGradient(Math.round(x + w / 2.0f + hw / 2.0f + 3), mid, x + w - 4, mid + 1, 0xFFB5832C, 0x00B5832C);
            g.pose().pushMatrix();
            g.pose().translate(x + w / 2.0f - hw / 2.0f, y);
            g.pose().scale(0.75f, 0.75f);
            g.text(this.font, head, 0, 0, HeroGui.GOLD_DARK, false);
            g.pose().popMatrix();
            ry = y + 9;
        }
        if (goal == null) {
            return;
        }
        // Bild (das des Knotens, den er schon sieht, sonst das Schloss) mit einem Schimmer dahinter
        float pulse = 0.75f + 0.25f * Mth.sin(HeroGui.seconds() * 2.2f);
        HeroGui.light(g, HeroGui.GLOW, x + 6.5f, ry + 5.5f, 20.0f, 0.0f, goal.color(), 0.32f * pulse * in);
        this.goalIcon(g, goal, x + 1, ry, in);
        int remaining = goal.level() - hero.level();
        Component left = Component.translatable(remaining == 1 ? "gui.kingdomsatwar.character.goal.one" : "gui.kingdomsatwar.character.goal.levels",
                remaining);
        float lw = this.font.width(left) * 0.75f;
        Component name = goal.label();
        int nameRoom = Math.round(w - 14 - lw - 4);
        // zu lang: erst kleiner (bis drei Viertel), dann gekürzt
        float ns = Math.max(0.75f, Math.min(1.0f, nameRoom / (float) Math.max(1, this.font.width(name))));
        String shown = io.github.sirschrolli.kingdomsatwar.client.town.Parchment.ellipsize(this.font, name.getString(), Math.round(nameRoom / ns));
        g.pose().pushMatrix();
        g.pose().translate(x + 14, ry + 2 + (1.0f - ns) * 4.0f);
        g.pose().scale(ns, ns);
        HeroGui.text(g, this.font, Component.literal(shown), 0, 0, ARGB.color(Math.round(255 * in), goal.color() & 0xFFFFFF));
        g.pose().popMatrix();
        g.pose().pushMatrix();
        g.pose().translate(x + w - 1 - lw, ry + 3.5f);
        g.pose().scale(0.75f, 0.75f);
        g.text(this.font, left, 0, 0, HeroGui.MUTED, false);
        g.pose().popMatrix();
        // die Leiste vom letzten Ziel bis zu diesem
        int by = ry + 12;
        if (by + 4 <= bottom) {
            float progress = HeroGoals.progress(hero.experience(), goal) * HeroGui.easeOutCubic(HeroGui.span(this.age(), 0.3f, 1.0f));
            HeroGui.bar(g, x + 1, by, w - 2, 4, progress, progress, 0.0f, goal.color());
        }
        List<HeroGoals.Goal> upcoming = HeroGoals.upcoming(hero, 5);
        List<HeroGoals.Goal> later = upcoming.size() > 1 ? upcoming.subList(1, upcoming.size()) : List.of();
        // darunter, so weit Platz ist, klein die Ziele danach: Stufe, Bild, Name
        int ly = by + 9;
        int listed = 0;
        for (HeroGoals.Goal next : later) {
            if (ly + 9 > bottom) {
                break;
            }
            float fade = in * (0.85f - 0.12f * listed);
            String at = String.valueOf(next.level());
            g.pose().pushMatrix();
            g.pose().translate(x + 1, ly + 2);
            g.pose().scale(0.7f, 0.7f);
            g.text(this.font, at, 0, 0, ARGB.color(Math.round(255 * fade), HeroGui.GOLD_DARK & 0xFFFFFF), false);
            g.pose().popMatrix();
            this.goalIcon(g, next, x + 18, ly, fade * 0.9f);
            int nx = x + 31;
            String label = io.github.sirschrolli.kingdomsatwar.client.town.Parchment.ellipsize(this.font, next.label().getString(),
                    Math.round((x + w - 1 - nx) / 0.7f));
            g.pose().pushMatrix();
            g.pose().translate(nx, ly + 2);
            g.pose().scale(0.7f, 0.7f);
            g.text(this.font, label, 0, 0, ARGB.color(Math.round(255 * fade), ARGB.srgbLerp(0.45f, next.color(), 0xFF8F86A3) & 0xFFFFFF), false);
            g.pose().popMatrix();
            ly += 11;
            listed++;
        }
        if (mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < Math.min(bottom, Math.max(by + 4, ly))) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.translatable("gui.kingdomsatwar.character.goal").withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("gui.kingdomsatwar.character.goal.at", goal.label(), goal.level()).withColor(goal.color() & 0xFFFFFF));
            lines.add(goal.reward().copy().withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("gui.kingdomsatwar.character.goal.experience",
                    HeroGui.number(Math.max(0, HeroLevel.total(goal.level()) - hero.experience()))).withStyle(ChatFormatting.YELLOW));
            if (!later.isEmpty()) {
                lines.add(Component.translatable("gui.kingdomsatwar.character.goal.later").withStyle(ChatFormatting.DARK_GRAY));
                for (HeroGoals.Goal next : later.subList(0, Math.min(3, later.size()))) {
                    lines.add(Component.translatable("gui.kingdomsatwar.character.goal.at", next.label(), next.level()).withColor(
                            ARGB.srgbLerp(0.35f, next.color(), 0xFF8F86A3) & 0xFFFFFF));
                }
            }
            g.setTooltipForNextFrame(this.font, this.lines(lines), mouseX, mouseY);
        }
    }

    /** Das Bild eines Ziels (11 Pixel): das des Knotens, den er schon sieht – sonst das Schloss. */
    private void goalIcon(GuiGraphicsExtractor g, HeroGoals.Goal goal, int x, int y, float alpha) {
        ItemStack icon = goal.icon();
        if (icon == null) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, TalentTreeScreen.LOCK, x + 1, y + 1, 9, 9, ARGB.color(Math.round(255 * alpha), 0xE7C47A));
            return;
        }
        if (alpha >= 0.5f) {
            icon(g, icon, x, y);
        }
    }

    /**
     * Der Schaden eines Schlags: Der Wert des Spielers kommt nicht vollständig beim Spiel an (Waffe und Stärke rechnet der
     * Server), also hier selbst: Grundwert, Stärke und die Waffe in der Hand – seit 1.0 Beta 7 mit der Legende.
     */
    private static double damage(Player player, HeroLevel.Hero hero) {
        return hit(player, hero) * (1.0 + HeroLevel.legend(hero));
    }

    private static double hit(Player player, HeroLevel.Hero hero) {
        double might = HeroLevel.Talent.STRENGTH.value(hero.points(HeroLevel.Talent.STRENGTH)) + HeroLevel.mightDamage(hero);
        net.minecraft.world.item.component.ItemAttributeModifiers weapon = player.getMainHandItem().getOrDefault(
                net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
        double base = player.getAttributeBaseValue(Attributes.ATTACK_DAMAGE);
        if (io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.isVampire(player)) {
            // der Vampir (seit 2.2.4): Heldenkraft und Stärke ganz, Faust und Waffe nach der Tageszeit, dazu das Blut
            double natural = weapon.compute(Attributes.ATTACK_DAMAGE, base, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
            var phase = io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.phase(player.level());
            return might + natural * (1.0 + io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.phaseDamage(phase))
                    + io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.bloodDamage(io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.blood(player));
        }
        return weapon.compute(Attributes.ATTACK_DAMAGE, base + might, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
    }

    /** Ein Gegenstand als kleines Bild (11 Pixel). */
    private static void icon(GuiGraphicsExtractor g, ItemStack stack, int x, int y) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.6875f, 0.6875f);
        g.item(stack, 0, 0);
        g.pose().popMatrix();
    }

    private List<FormattedCharSequence> lines(List<Component> components) {
        return components.stream().flatMap(c -> this.font.split(c, 220).stream()).toList();
    }
}
