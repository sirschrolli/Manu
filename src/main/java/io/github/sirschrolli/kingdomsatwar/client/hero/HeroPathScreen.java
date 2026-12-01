package io.github.sirschrolli.kingdomsatwar.client.hero;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.hero.HeroAbility;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * Der Heldenweg (seit 2.0 neu gestaltet): alle 500 Heldenstufen als Reihe von Karten – wie eine Belohnungsleiste.
 *
 * <ul>
 *   <li>Oben der Held: sein Kopf im Goldrahmen, „Heldenweg“, Stufe und Rang, rechts die Leiste bis zur nächsten Stufe und
 *       wie weit der ganze Weg gegangen ist.</li>
 *   <li>Darunter das Band der Ränge (jeder in seiner Farbe, mit Abzeichen, Namen und Stufen; der Name bleibt am linken Rand
 *       stehen, solange man durch seinen Rang fährt) und alle fünfzig Stufen das Siegel eines Titels.</li>
 *   <li>Die Karten: oben die Zahl, in der Mitte die wichtigste Belohnung (Rang, Titel, Fähigkeit, Talentpunkt,
 *       Handwerkspunkt – sonst das Zeichen der Heldenkraft), klein daneben, was es sonst noch gibt, unten ein Haken
 *       (erreicht) oder ein Schloss. Erreichte Karten haben einen Goldrahmen, die eigene glüht und hebt sich, darüber
 *       schwebt der Kopf des Helden; darunter läuft eine goldene Schiene bis zu ihm (mit dem Stück bis zur nächsten Stufe).</li>
 *   <li>Unten die Einzelheiten der Karte unter der Maus (oder der gewählten, sonst der eigenen): alles, was die Stufe gibt,
 *       und wie viel Heldenerfahrung noch fehlt, darunter (seit 2.1) „als Nächstes“ die folgenden Stufen mit ihren Belohnungen,
 *       so viele, wie Platz haben; daneben die nächsten Meilensteine; ganz unten der ganze Weg im Kleinen (anklicken oder
 *       ziehen springt).</li>
 *   <li>Mausrad, Ziehen, Pfeiltasten (mit Umschalt je zehn), Pos1/Ende und Leertaste (zum Helden). Beim Öffnen fährt die
 *       Ansicht von Stufe 1 zum Helden, und die Karten leuchten nacheinander auf.</li>
 * </ul>
 * Ein Vampir (Vampir-Modus) steigt nicht mehr auf: Der Weg zeigt dann, wo er stehen geblieben ist.
 */
public class HeroPathScreen extends Screen implements UiTheme.HeroStyle {
    private static final int PITCH = 32;
    private static final int CARD_W = 28;
    /** Rand vor der ersten und hinter der letzten Karte (seit 2.1 schmal: am Anfang des Wegs war links zu viel leer). */
    private static final int MARGIN = 14;
    private static final int HEADER = 38;
    private static final int FOOTER = 30;
    private static final float INTRO = 1.4f;
    private static final Identifier CARD_FACE = sprite("card_face");
    private static final Identifier CARD_FRAME = sprite("card_frame");
    private static final Identifier RIBBON = sprite("ribbon");
    private static final Identifier TALENT = sprite("talent");
    private static final Identifier CRAFT = sprite("craft");
    private static final Identifier MIGHT = sprite("might");
    private static final Identifier LOCK = sprite("lock");
    private static final Identifier CHECK = sprite("check");
    private static final Identifier MARKER = sprite("marker");
    private static final int LOCKED_FRAME = 0xFF3A3452;
    private static final int DONE_FRAME = 0xFFC8963A;

    private float scroll;
    private float target;
    private long openedAt;
    private long lastFrame;
    private boolean intro = true;
    /** Die angeklickte Stufe (Einzelheiten unten), sonst 0. */
    private int selected;
    private float lift;
    private boolean dragging;
    private boolean scrubbing;
    /** Die Zeilen der Meilensteine (x0, y0, x1, y1, Stufe) – zum Anklicken. */
    private final List<int[]> milestoneRows = new ArrayList<>();

    public HeroPathScreen() {
        super(Component.translatable("gui.kingdomsatwar.path.title"));
    }

    private static Identifier sprite(String name) {
        return io.github.sirschrolli.kingdomsatwar.KingdomsAtWar.id("hero/trail/" + name);
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
            this.lastFrame = this.openedAt;
            this.scroll = 0.0f;
        }
        int y = this.height - 22;
        this.addRenderableWidget(HeroButton.text(8, y, 112, Component.translatable("gui.kingdomsatwar.path.talents"),
                button -> this.minecraft.gui.setScreen(new CharacterScreen())));
        this.addRenderableWidget(HeroButton.text(this.width - 8 - 72, y, 72, Component.translatable("gui.kingdomsatwar.character.done"),
                button -> this.onClose()));
        if (this.width >= 300) {
            this.addRenderableWidget(HeroButton.text(this.width / 2 - 40, y, 80, Component.translatable("gui.kingdomsatwar.path.to_me"), button -> {
                this.intro = false;
                this.selected = 0;
                this.target = this.scrollFor(this.heroLevel());
            }));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------------------------------------ Lage

    private static float worldX(float level) {
        return MARGIN + (level - 1.0f) * PITCH;
    }

    private static float worldWidth() {
        return worldX(HeroLevel.MAX_LEVEL) + CARD_W + MARGIN;
    }

    private float maxScroll() {
        return Math.max(0.0f, worldWidth() - this.width);
    }

    /** Wohin die Ansicht schaut, damit {@code level} etwas links der Mitte steht. */
    private float scrollFor(float level) {
        return Mth.clamp(worldX(level) + CARD_W / 2.0f - this.width * 0.42f, 0.0f, this.maxScroll());
    }

    private int ribbonY() {
        return HEADER + 8;
    }

    private int cardsY() {
        return HEADER + 30;
    }

    /** Höhe der Karten: ein Viertel der Mitte – zwischen 44 und 60. */
    private int cardH() {
        return Mth.clamp((this.height - HEADER - FOOTER) / 4, 44, 60);
    }

    private int railY() {
        return this.cardsY() + this.cardH() + 6;
    }

    private int infoY() {
        return this.railY() + 9;
    }

    private int infoBottom() {
        return this.height - FOOTER - 3;
    }

    private int scrubberY() {
        return this.height - FOOTER + 2;
    }

    private int heroLevel() {
        Player player = this.minecraft == null ? null : this.minecraft.player;
        return player == null ? 1 : HeroLevel.of(player).level();
    }

    /** Wie weit der Held auf dem Weg ist: seine Stufe plus der Teil bis zur nächsten. */
    private static float position(HeroLevel.Hero hero) {
        return hero.level() >= HeroLevel.MAX_LEVEL ? HeroLevel.MAX_LEVEL : hero.level() + HeroLevel.progress(hero.experience());
    }

    /** Springt (ohne Anfahrt) zu einer Stufe – für Vorführungen. */
    public void jumpTo(float level) {
        this.intro = false;
        this.target = this.scrollFor(level);
        this.scroll = this.target;
    }

    /** Wählt eine Stufe (für Vorführungen): ihre Einzelheiten stehen unten. */
    public void select(int level) {
        this.selected = Mth.clamp(level, 1, HeroLevel.MAX_LEVEL);
    }

    private int levelAt(double mouseX, double mouseY) {
        if (mouseY < this.cardsY() - 3 || mouseY > this.cardsY() + this.cardH() + 3) {
            return 0;
        }
        float world = (float) mouseX + this.scroll - MARGIN;
        int index = (int) Math.floor(world / PITCH);
        float inCard = world - index * PITCH;
        int level = index + 1;
        return inCard <= CARD_W && level >= 1 && level <= HeroLevel.MAX_LEVEL ? level : 0;
    }

    // ------------------------------------------------------------------------------------------------ Eingaben

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        this.intro = false;
        this.target = Mth.clamp(this.target - (float) (scrollY + scrollX) * PITCH * 2.0f, 0.0f, this.maxScroll());
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseDragged(event, dx, dy);
        }
        if (this.scrubbing) {
            this.scrubTo(event.x());
            return true;
        }
        if (this.dragging || event.y() > HEADER && event.y() < this.railY() + 4) {
            this.dragging = true;
            this.intro = false;
            this.target = Mth.clamp(this.target - (float) dx, 0.0f, this.maxScroll());
            this.scroll = this.target;
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.dragging = false;
        this.scrubbing = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        int sy = this.scrubberY();
        if (event.y() >= sy - 4 && event.y() <= sy + 6 && event.x() >= 8 && event.x() <= this.width - 8) {
            this.scrubbing = true;
            this.scrubTo(event.x());
            return true;
        }
        for (int[] row : this.milestoneRows) {
            if (event.x() >= row[0] && event.x() < row[2] && event.y() >= row[1] && event.y() < row[3]) {
                this.intro = false;
                this.selected = row[4];
                this.target = this.scrollFor(row[4]);
                return true;
            }
        }
        int level = this.levelAt(event.x(), event.y());
        if (level > 0) {
            this.selected = level == this.selected ? 0 : level;
            return true;
        }
        return false;
    }

    private void scrubTo(double x) {
        this.intro = false;
        float k = Mth.clamp((float) ((x - 8) / (this.width - 16)), 0.0f, 1.0f);
        this.target = this.scrollFor(1.0f + k * (HeroLevel.MAX_LEVEL - 1));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (io.github.sirschrolli.kingdomsatwar.client.ModKeyMappings.CHARACTER.matches(event)) {
            this.onClose();
            return true;
        }
        int key = event.key();
        if (key == InputConstants.KEY_SPACE && this.getFocused() != null) {
            return super.keyPressed(event);             // Leertaste drückt den gewählten Knopf
        }
        int base = this.selected > 0 ? this.selected : this.heroLevel();
        int step = event.hasShiftDown() ? 10 : 1;                   // Umschalt: zehn Stufen
        int next = switch (key) {
            case InputConstants.KEY_LEFT -> base - step;
            case InputConstants.KEY_RIGHT -> base + step;
            case InputConstants.KEY_HOME -> 1;
            case InputConstants.KEY_END -> HeroLevel.MAX_LEVEL;
            case InputConstants.KEY_SPACE -> this.heroLevel();
            default -> -1;
        };
        if (next > 0 || key == InputConstants.KEY_LEFT) {
            this.intro = false;
            this.selected = Mth.clamp(next, 1, HeroLevel.MAX_LEVEL);
            float x = worldX(this.selected) - this.target;
            if (x < 24 || x > this.width - CARD_W - 24 || key == InputConstants.KEY_HOME || key == InputConstants.KEY_END || key == InputConstants.KEY_SPACE) {
                this.target = this.scrollFor(this.selected);
            }
            return true;
        }
        return super.keyPressed(event);
    }

    // ------------------------------------------------------------------------------------------------ Zeichnen

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        // ein ruhiger, dunkler Grund (kein Abdunkeln der Welt): oben Nachtblau, unten fast schwarz, eine leise Aufhellung hinter
        // den Karten und ein paar treibende Goldfunken
        g.fillGradient(0, 0, this.width, this.height, 0xFF141024, 0xFF07060C);
        float time = HeroGui.seconds();
        int cy = this.cardsY() + this.cardH() / 2;
        HeroGui.lightRect(g, HeroGui.GLOW, this.width / 2.0f, cy, this.width * 1.4f, this.cardH() * 3.2f, 0xFF3A2E6A, 0.55f);
        for (int i = 0; i < 46; i++) {
            float x = ((hash(i * 7 + 1) * (this.width + 120) - this.scroll * (0.05f + 0.1f * hash(i))) % (this.width + 120) + this.width + 120)
                    % (this.width + 120) - 60;
            float y = HEADER + hash(i * 13 + 5) * (this.height - HEADER - FOOTER) - (time * (4.0f + 6.0f * hash(i * 3))) % 40.0f;
            float twinkle = 0.5f + 0.5f * Mth.sin(time * (1.2f + hash(i) * 2.0f) + i);
            HeroGui.light(g, HeroGui.GLOW, x, y, 5.0f + 4.0f * hash(i * 17), 0.0f, i % 4 == 0 ? 0xFFB8C8FF : 0xFFF2C14E, 0.12f + 0.25f * twinkle);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        Player player = this.minecraft.player;
        if (player != null) {
            this.drawScene(g, player, mouseX, mouseY);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    private void drawScene(GuiGraphicsExtractor g, Player player, int mouseX, int mouseY) {
        HeroLevel.Hero hero = HeroLevel.of(player);
        long now = Util.getMillis();
        float dt = Mth.clamp((now - this.lastFrame) / 1000.0f, 0.0f, 0.1f);
        this.lastFrame = now;
        float age = (now - this.openedAt) / 1000.0f;
        float here = position(hero);
        float lit;
        if (this.intro) {
            float k = HeroGui.easeInOut(HeroGui.span(age, 0.1f, 0.1f + INTRO));
            this.scroll = Mth.lerp(k, 0.0f, this.scrollFor(here));
            this.target = this.scroll;
            lit = Mth.lerp(k, 1.0f, here);
            if (age > 0.1f + INTRO) {
                this.intro = false;
            }
        } else {
            this.scroll += (this.target - this.scroll) * Math.min(1.0f, dt * 10.0f);
            lit = here;
        }
        this.lift += ((this.intro ? 0.0f : 1.0f) - this.lift) * Math.min(1.0f, dt * 8.0f);
        float time = HeroGui.seconds();
        int hover = this.dragging ? 0 : this.levelAt(mouseX, mouseY);

        this.drawRibbon(g, hero, time);
        int first = Math.max(1, (int) Math.floor((this.scroll - MARGIN) / PITCH));
        int last = Math.min(HeroLevel.MAX_LEVEL, (int) Math.ceil((this.scroll + this.width - MARGIN) / PITCH) + 1);
        this.drawRail(g, lit, first, last);
        for (int level = first; level <= last; level++) {
            this.drawCard(g, level, hero, lit, hover == level, time);
        }
        // der Held über seiner Karte
        if (!this.intro) {
            float sx = worldX(hero.level()) - this.scroll + CARD_W / 2.0f;
            if (sx > -30 && sx < this.width + 30) {
                float burst = 1.0f - HeroGui.span(age, 0.1f + INTRO, 0.1f + INTRO + 0.8f);
                float sy = this.cardsY() - 4 - 3.0f * this.lift + Mth.sin(time * 3.0f) * 1.5f;
                if (burst > 0.0f && burst < 1.0f) {
                    for (int i = 0; i < 16; i++) {
                        float ang = i * Mth.TWO_PI / 16.0f + hash(i) * 0.4f;
                        float r = (1.0f - burst) * (34.0f + 26.0f * hash(i * 3));
                        HeroGui.light(g, HeroGui.SPARKLE, sx + Mth.cos(ang) * r, this.cardsY() + this.cardH() / 2.0f + Mth.sin(ang) * r, 8.0f,
                                (1.0f - burst) * 4.0f, i % 3 == 0 ? 0xFFFFFFFF : HeroGui.GOLD, burst);
                    }
                }
                this.drawMarker(g, player, sx, sy);
            }
        }
        this.drawHeader(g, hero);
        this.drawInfo(g, hero, hover > 0 ? hover : this.selected > 0 ? this.selected : hero.level(), mouseX, mouseY);
        this.drawScrubber(g, hero, here);
        if (io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.isVampire(player)) {
            Component rest = Component.translatable("gui.kingdomsatwar.path.vampire");
            HeroGui.centered(g, this.font, rest, this.width / 2.0f, this.ribbonY() - 9, 0xFFFF5A70, 0.75f);
        }
    }

    // ------------------------------------------------------------------------------------------------ Band der Ränge

    private void drawRibbon(GuiGraphicsExtractor g, HeroLevel.Hero hero, float time) {
        HeroLevel.Rank[] ranks = HeroLevel.Rank.values();
        int y = this.ribbonY();
        for (int i = 0; i < ranks.length; i++) {
            HeroLevel.Rank rank = ranks[i];
            int lastLevel = i + 1 < ranks.length ? ranks[i + 1].minLevel() - 1 : HeroLevel.MAX_LEVEL;
            float x0 = worldX(rank.minLevel()) - this.scroll;
            float x1 = worldX(lastLevel) - this.scroll + CARD_W;
            if (x1 < 0 || x0 > this.width) {
                continue;
            }
            boolean reached = hero.level() >= rank.minLevel();
            int color = HeroGui.rankColor(rank);
            int tint = reached ? ARGB.color(235, color & 0xFFFFFF) : ARGB.color(140, ARGB.srgbLerp(0.55f, color, 0xFF2A2440) & 0xFFFFFF);
            int rx0 = Math.max(-4, Math.round(x0));
            int rx1 = Math.min(this.width + 4, Math.round(x1));
            if (rx1 - rx0 > 4) {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, RIBBON, rx0, y, rx1 - rx0, 12, tint);
            }
            // Abzeichen, Name und Stufen – am linken Rand haftend, solange der Rang zu sehen ist
            Component name = Component.translatable(rank.translationKey());
            String range = rank.minLevel() + "–" + lastLevel;
            float labelW = 12 + this.font.width(name) * 0.75f + 4 + this.font.width(range) * 0.6f;
            float lx = Mth.clamp(4.0f, x0 + 2, Math.max(x0 + 2, x1 - labelW - 4));
            // nicht unter dem Kopf des Helden (der schwebt über seiner Karte und reicht bis ins Band): dann gleich rechts daneben
            float head = worldX(hero.level()) - this.scroll + CARD_W / 2.0f;
            if (!this.intro && lx < head + 13 && lx + labelW > head - 13 && head + 13 + labelW <= x1 - 4) {
                lx = head + 13;
            }
            if (x1 - lx < labelW) {
                continue;
            }
            g.pose().pushMatrix();
            g.pose().translate(lx + 5, y + 6);
            g.pose().scale(0.62f, 0.62f);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.badge(rank), -8, -8, HeroGui.BADGE, HeroGui.BADGE, reached ? 0xFFFFFFFF : 0xFF8A8499);
            g.pose().popMatrix();
            int text = reached ? 0xFF140F1C : 0xFFD8D0E4;
            g.pose().pushMatrix();
            g.pose().translate(lx + 12, y + 3.5f);
            g.pose().scale(0.75f, 0.75f);
            g.text(this.font, name, 0, 0, text, false);
            g.pose().popMatrix();
            g.pose().pushMatrix();
            g.pose().translate(lx + 12 + this.font.width(name) * 0.75f + 4, y + 4.5f);
            g.pose().scale(0.6f, 0.6f);
            g.text(this.font, range, 0, 0, ARGB.color(190, text & 0xFFFFFF), false);
            g.pose().popMatrix();
        }
        // die Titel hinter dem Unsterblichen: ihr Siegel auf dem Band
        for (HeroLevel.Title title : HeroLevel.Title.values()) {
            float x = worldX(title.minLevel()) - this.scroll + CARD_W / 2.0f;
            if (x < -12 || x > this.width + 12) {
                continue;
            }
            boolean got = hero.level() >= title.minLevel();
            if (got) {
                HeroGui.light(g, HeroGui.GLOW, x, y + 6, 26.0f, 0.0f, title.color(), 0.5f + 0.15f * Mth.sin(time * 2.0f + title.ordinal()));
            }
            g.blitSprite(RenderPipelines.GUI_TEXTURED, title.sprite(), Math.round(x - 8), y - 2, 16, 16, got ? 0xFFFFFFFF : 0xFF77708A);
        }
    }

    // ------------------------------------------------------------------------------------------------ Schiene

    private void drawRail(GuiGraphicsExtractor g, float lit, int first, int last) {
        int y = this.railY();
        int x0 = Math.max(0, Math.round(worldX(1) - this.scroll));
        int x1 = Math.min(this.width, Math.round(worldX(HeroLevel.MAX_LEVEL) - this.scroll + CARD_W));
        if (x1 <= x0) {
            return;
        }
        g.fill(x0, y - 1, x1, y + 3, 0xFF07060B);
        g.fill(x0, y, x1, y + 2, 0xFF2A2440);
        // golden bis zum Helden (das angebrochene Stück seiner Karte dazu)
        float litX = worldX((float) Math.floor(lit)) - this.scroll + CARD_W * (lit - (float) Math.floor(lit)) + (lit >= HeroLevel.MAX_LEVEL ? CARD_W : 0);
        int fx = Math.min(x1, Math.round(litX));
        if (fx > x0) {
            g.fillGradient(x0, y, fx, y + 2, 0xFFFFE7A0, 0xFFB5832C);
            HeroGui.light(g, HeroGui.GLOW, fx, y + 1, 16.0f, 0.0f, HeroGui.GOLD, 0.8f);
        }
        for (int level = first; level <= last; level++) {
            int cx = Math.round(worldX(level) - this.scroll + CARD_W / 2.0f);
            boolean on = level <= lit;
            g.fill(cx - 1, y - 2, cx + 1, y + 4, on ? 0xFFFFE7A0 : 0xFF4A4262);
            g.fill(cx, y - 6, cx + 1, y - 2, on ? 0x80F2C14E : 0x403A3452);
        }
    }

    // ------------------------------------------------------------------------------------------------ Karten

    private void drawCard(GuiGraphicsExtractor g, int level, HeroLevel.Hero hero, float lit, boolean hovered, float time) {
        int h = this.cardH();
        float cx = worldX(level) - this.scroll;
        boolean done = level <= lit;
        boolean current = level == hero.level() && !this.intro;
        boolean picked = level == this.selected;
        HeroLevel.Rank rank = rankAt(level);
        HeroLevel.Title title = titleAt(level);
        HeroAbility ability = HeroAbility.unlockedAt(level);
        int talents = level > 1 ? HeroLevel.pointsFor(level) - HeroLevel.pointsFor(level - 1) : 0;
        int crafts = level > 1 ? HeroLevel.craftPointsFor(level) - HeroLevel.craftPointsFor(level - 1) : 0;
        int x = Math.round(cx);
        int y = this.cardsY() - (current ? Math.round(3.0f * this.lift) : 0) - (hovered && !current ? 1 : 0);
        // die Farbe des Rahmens: eigene Karte golden glühend, Rang und Titel in ihrer Farbe, erreichte golden, sonst grau
        int accent = rank != null ? HeroGui.rankColor(rank) : title != null ? title.color() : ability != null ? ability.color() : 0;
        int frame = current ? ARGB.srgbLerp(0.5f + 0.5f * Mth.sin(time * 4.0f), 0xFFFFE7A0, 0xFFF2C14E)
                : accent != 0 ? (done ? accent : ARGB.srgbLerp(0.55f, accent, LOCKED_FRAME))
                : done ? DONE_FRAME : LOCKED_FRAME;
        if (current) {
            HeroGui.light(g, HeroGui.GLOW, cx + CARD_W / 2.0f, y + h / 2.0f, 78.0f + 6.0f * Mth.sin(time * 4.0f), 0.0f, 0xFFFFE58A, 0.6f);
        } else if (accent != 0 && done) {
            HeroGui.light(g, HeroGui.GLOW, cx + CARD_W / 2.0f, y + h / 2.0f, 54.0f, 0.0f, accent, 0.35f);
        }
        int face = done || current ? 0xFFFFFFFF : 0xFF9A96A8;
        g.blitSprite(RenderPipelines.GUI_TEXTURED, CARD_FACE, x, y, CARD_W, h, face);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, CARD_FRAME, x, y, CARD_W, h, frame);
        if (hovered || picked) {
            g.fill(x + 2, y + 2, x + CARD_W - 2, y + h - 2, picked ? 0x30FFE7A0 : 0x20FFFFFF);
        }
        // die Zahl (zehnte Stufen größer, mit einer goldenen Kerbe)
        boolean milestone = level % 10 == 0;
        String number = String.valueOf(level);
        float ns = milestone ? 0.8f : number.length() >= 3 ? 0.62f : 0.7f;
        int numberColor = current ? 0xFFFFFFFF : done ? (milestone ? 0xFFFFE7A0 : 0xFFE8D8B0) : 0xFF8F86A3;
        g.pose().pushMatrix();
        g.pose().translate(cx + CARD_W / 2.0f, y + 3.5f + (milestone ? 0.0f : 0.5f));
        g.pose().scale(ns, ns);
        g.text(this.font, number, -this.font.width(number) / 2, 0, numberColor, false);
        g.pose().popMatrix();
        if (milestone && accent == 0) {
            g.fill(x + CARD_W / 2 - 3, y, x + CARD_W / 2 + 3, y + 1, done ? 0xFFF2C14E : 0xFF5A5468);
        }
        // die wichtigste Belohnung in der Mitte
        float mx = cx + CARD_W / 2.0f;
        float my = y + 13 + (h - 13 - 12) / 2.0f;
        int tint = done || current ? 0xFFFFFFFF : 0xFF8A8499;
        boolean talentShown = false;
        boolean craftShown = false;
        if (rank != null) {
            icon(g, HeroGui.badge(rank), mx, my, HeroGui.BADGE, HeroGui.BADGE, 1.1f, tint);
        } else if (title != null) {
            icon(g, title.sprite(), mx, my, 24, 24, 0.7f, tint);
        } else if (ability != null) {
            icon(g, ability.icon(), mx, my, 24, 24, 0.7f, tint);
        } else if (talents > 0) {
            icon(g, TALENT, mx, my - 1, 12, 12, 1.0f, tint);
            talentShown = true;
        } else if (crafts > 0) {
            icon(g, CRAFT, mx, my - 1, 12, 12, 1.0f, tint);
            craftShown = true;
        } else {
            icon(g, MIGHT, mx, my, 9, 9, 1.0f, done || current ? 0xC0F2C14E : 0x705A5468);
        }
        // klein darunter: was die Stufe sonst noch gibt
        int extras = (talents > 0 && !talentShown ? 1 : 0) + (crafts > 0 && !craftShown ? 1 : 0);
        float ex = mx - (extras - 1) * 4.5f;
        float ey = my + (rank != null || title != null || ability != null ? 9.5f : 8.5f);
        if (talents > 0 && !talentShown) {
            icon(g, TALENT, ex, ey, 12, 12, 0.55f, tint);
            ex += 9.0f;
        }
        if (crafts > 0 && !craftShown) {
            icon(g, CRAFT, ex, ey, 12, 12, 0.55f, tint);
        }
        if (talents > 1 && (talentShown || rank != null)) {
            String plus = "+" + talents;
            g.pose().pushMatrix();
            g.pose().translate(x + CARD_W - 3, y + 14);
            g.pose().scale(0.5f, 0.5f);
            g.text(this.font, plus, -this.font.width(plus), 0, done ? HeroGui.GOOD : 0xFF8F86A3, true);
            g.pose().popMatrix();
        }
        // unten: erreicht oder verschlossen
        int by = y + h - 10;
        if (current) {
            g.fill(x + 3, by - 1, x + CARD_W - 3, by + 7, ARGB.color(220, 0xFFE7A0));
            HeroGui.centered(g, this.font, Component.translatable("gui.kingdomsatwar.path.you"), mx, by + 0.5f, 0xFF140F1C, 0.6f);
        } else if (done) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, CHECK, Math.round(mx - 4), by, 8, 7);
        } else {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, LOCK, Math.round(mx - 3.5f), by - 1, 7, 9, 0xFFB0A8C0);
        }
    }

    private static void icon(GuiGraphicsExtractor g, Identifier sprite, float cx, float cy, int w, int h, float scale, int tint) {
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(scale, scale);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, -w / 2, -h / 2, w, h, tint);
        g.pose().popMatrix();
    }

    /** Der Kopf des Helden im Goldrahmen mit einer Spitze nach unten. */
    private void drawMarker(GuiGraphicsExtractor g, Player player, float x, float bottom) {
        int fx = Math.round(x - 11);
        int fy = Math.round(bottom - 24);
        HeroGui.light(g, HeroGui.GLOW, x, fy + 10, 44.0f, 0.0f, 0xFFFFE58A, 0.55f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, MARKER, fx, fy, 22, 24);
        if (player instanceof AbstractClientPlayer client) {
            PlayerFaceExtractor.extractRenderState(g, client.getSkin(), fx + 3, fy + 3, 16);
        }
    }

    // ------------------------------------------------------------------------------------------------ Kopf

    private void drawHeader(GuiGraphicsExtractor g, HeroLevel.Hero hero) {
        g.fillGradient(0, 0, this.width, HEADER + 4, 0xF20B0910, 0x000B0910);
        g.fill(0, HEADER - 1, this.width, HEADER, 0x50B5832C);
        HeroLevel.Rank rank = hero.rank();
        // links: Rangabzeichen mit Stufe, „Heldenweg“, darunter Stufe und Rang
        HeroGui.emblem(g, this.font, rank, hero.level(), 22, 19, 0.6f, 1.0f, 1.0f, true);
        g.pose().pushMatrix();
        g.pose().translate(42, 6);
        g.pose().scale(1.4f, 1.4f);
        Component title = Component.translatable("gui.kingdomsatwar.path.title");
        g.text(this.font, title, 1, 1, 0xFF0B0910, false);
        g.text(this.font, title, 0, 0, 0xFFFFE7A0, false);
        g.pose().popMatrix();
        Component level = Component.translatable("gui.kingdomsatwar.character.level", hero.level()).append(" · ")
                .append(Component.translatable(rank.translationKey()).withColor(HeroGui.rankColor(rank) & 0xFFFFFF));
        HeroGui.text(g, this.font, level, 42, 23, HeroGui.TEXT);
        // rechts: bis zur nächsten Stufe, darunter der ganze Weg
        int bw = Mth.clamp(this.width / 3, 96, 180);
        int rx = this.width - 10 - bw;
        int left = 42 + Math.max(this.font.width(level), Math.round(this.font.width(title) * 1.4f)) + 10;
        if (rx < left) {
            bw = Math.max(60, this.width - 10 - left);
            rx = this.width - 10 - bw;
        }
        boolean max = hero.level() >= HeroLevel.MAX_LEVEL;
        Component next = max ? Component.translatable("gui.kingdomsatwar.path.complete")
                : Component.translatable("gui.kingdomsatwar.path.next_level", hero.level() + 1);
        small(g, next, rx, 6, HeroGui.TEXT, 0.75f, false);
        if (!max) {
            Component missing = Component.translatable("gui.kingdomsatwar.path.missing_short",
                    HeroGui.number(HeroLevel.total(hero.level() + 1) - hero.experience()));
            small(g, missing, rx + bw, 6, HeroGui.MUTED, 0.75f, true);
        }
        HeroGui.bar(g, rx, 14, bw, 8, max ? 1.0f : HeroLevel.progress(hero.experience()), 1.0f, 0.0f, HeroGui.rankColor(rank));
        float total = HeroLevel.total(HeroLevel.MAX_LEVEL);
        int percent = Math.min(100, (int) Math.floor(hero.experience() * 100.0f / total));
        Component way = Component.translatable("gui.kingdomsatwar.path.way", percent, HeroGui.number(hero.experience()), HeroGui.number((long) total));
        small(g, way, rx + bw, 25, HeroGui.MUTED, 0.6f, true);
    }

    private void small(GuiGraphicsExtractor g, Component text, float x, float y, int color, float scale, boolean right) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(this.font, text, right ? -this.font.width(text) : 0, 0, color, true);
        g.pose().popMatrix();
    }

    // ------------------------------------------------------------------------------------------------ Einzelheiten

    private void drawInfo(GuiGraphicsExtractor g, HeroLevel.Hero hero, int level, int mouseX, int mouseY) {
        int y0 = this.infoY();
        int y1 = this.infoBottom();
        this.milestoneRows.clear();
        if (y1 - y0 < 18) {
            return;
        }
        int x0 = 8;
        int x1 = this.width - 8;
        // rechts die nächsten Meilensteine (nur wenn Platz ist)
        boolean split = this.width >= 360 && y1 - y0 >= 44;
        int mid = split ? x0 + Math.round((x1 - x0) * 0.5f) : x1;
        this.drawLevelPanel(g, hero, level, x0, y0, split ? mid - 3 : x1, y1);
        if (split) {
            this.drawMilestones(g, hero, mid + 3, y0, x1, y1, mouseX, mouseY);
        }
    }

    /** Links: die gewählte Stufe mit ihrem Rang, dem Stand und allem, was sie gibt. */
    private void drawLevelPanel(GuiGraphicsExtractor g, HeroLevel.Hero hero, int level, int x0, int y0, int x1, int y1) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, x0, y0, x1 - x0, y1 - y0);
        Font font = this.font;
        boolean reached = hero.level() >= level;
        boolean here = hero.level() == level;
        HeroLevel.Rank rankHere = HeroLevel.Rank.of(level);
        boolean roomy = y1 - y0 >= 50;
        // oben: das Rangabzeichen mit der Stufe, daneben die Stufe groß, der Rang und der Stand
        int lx = x0 + 9;
        if (roomy) {
            HeroGui.emblem(g, font, rankHere, level, x0 + 21, y0 + 19, 0.5f, reached ? 1.0f : 0.55f, 1.0f, reached);
            lx = x0 + 38;
        }
        g.pose().pushMatrix();
        g.pose().translate(lx, y0 + 7);
        g.pose().scale(1.2f, 1.2f);
        Component title = Component.translatable("gui.kingdomsatwar.character.level", level);
        g.text(font, title, 1, 1, 0xFF0B0910, false);
        g.text(font, title, 0, 0, here ? 0xFFFFFFFF : reached ? 0xFFFFE7A0 : HeroGui.TEXT, false);
        g.pose().popMatrix();
        Component status = here ? Component.translatable("gui.kingdomsatwar.path.status.here")
                : reached ? Component.translatable("gui.kingdomsatwar.path.status.reached")
                : Component.translatable("gui.kingdomsatwar.path.missing", HeroGui.number(HeroLevel.total(level) - hero.experience()));
        Component line = Component.translatable(rankHere.translationKey()).withColor(HeroGui.rankColor(rankHere) & 0xFFFFFF)
                .append(Component.literal("  ·  ").withColor(0x6E6880))
                .append(status.copy().withColor((here ? 0xFFE7A0 : reached ? HeroGui.GOOD : HeroGui.MUTED) & 0xFFFFFF));
        small(g, line, lx, y0 + 20, HeroGui.TEXT, 0.7f, false);
        // darunter, was die Stufe gibt
        int top = y0 + (roomy ? 36 : 30);
        g.fill(x0 + 7, top - 4, x1 - 7, top - 3, 0x30EDE3C8);
        List<Reward> rewards = rewards(level);
        int lineH = 10;
        // ganz unten, wenn Platz ist: was man bis zu dieser Stufe insgesamt bekommen hat
        boolean total = y1 - 6 - top >= (rewards.size() + 2) * lineH;
        if (total) {
            Component sum = Component.translatable("gui.kingdomsatwar.path.so_far", HeroLevel.pointsFor(level), HeroLevel.craftPointsFor(level));
            g.fill(x0 + 7, y1 - 19, x1 - 7, y1 - 18, 0x30EDE3C8);
            small(g, sum, x0 + 9, y1 - 14, HeroGui.MUTED, 0.65f, false);
        }
        int rows = Math.max(1, (y1 - 6 - top - (total ? 14 : 0)) / lineH);
        int cols = rewards.size() > rows ? 2 : 1;
        int colW = (x1 - x0 - 16) / cols;
        // darunter, wo Platz ist: was die nächsten Stufen bringen (am Anfang des Wegs stand dort sonst eine leere Fläche)
        if (cols == 1 && level < HeroLevel.MAX_LEVEL) {
            int ny = top + rewards.size() * lineH + 3;
            int bottom = y1 - 6 - (total ? 14 : 0);
            int count = (bottom - ny - 11) / lineH;
            if (count >= 2) {
                g.fill(x0 + 7, ny - 1, x1 - 7, ny, 0x30EDE3C8);
                small(g, Component.translatable("gui.kingdomsatwar.path.next_levels"), x0 + 9, ny + 3, 0xFFFFE7A0, 0.65f, false);
                for (int k = 1; k <= count && level + k <= HeroLevel.MAX_LEVEL; k++) {
                    this.drawNextLevel(g, hero, level + k, x0 + 9, ny + 2 + k * lineH, x1 - 9);
                }
            }
        }
        for (int i = 0; i < rewards.size(); i++) {
            int c = i / rows;
            int r = i % rows;
            if (c >= cols) {
                break;
            }
            Reward reward = rewards.get(i);
            int rx = x0 + 9 + c * colW;
            int ry = top + r * lineH;
            if (reward.icon() != null) {
                icon(g, reward.icon(), rx + 4, ry + 3.5f, reward.iconW(), reward.iconH(), reward.iconScale(), reached ? 0xFFFFFFFF : 0xFFB0A8C0);
            }
            List<FormattedCharSequence> text = font.split(reward.text(), Math.round((colW - 14) / 0.75f));
            if (!text.isEmpty()) {
                g.pose().pushMatrix();
                g.pose().translate(rx + 11, ry + 1);
                g.pose().scale(0.75f, 0.75f);
                g.text(font, text.getFirst(), 0, 0, reward.color(), true);
                g.pose().popMatrix();
            }
        }
    }

    /**
     * Eine Zeile „als Nächstes“: links die Stufe in einem kleinen Schild, daneben das Zeichen und der Text der Belohnungen (ohne
     * die Heldenerfahrung, ab der sie kommt) – was nicht mehr in die Zeile passt, fällt weg.
     */
    private void drawNextLevel(GuiGraphicsExtractor g, HeroLevel.Hero hero, int level, int x0, int y, int x1) {
        boolean reached = hero.level() >= level;
        List<Reward> rewards = rewards(level);
        rewards = rewards.subList(0, Math.max(0, rewards.size() - 1));
        // das Schild mit der Stufe (zehnte Stufen golden umrandet)
        String number = String.valueOf(level);
        int pillW = 15;
        g.fill(x0, y, x0 + pillW, y + 8, level % 10 == 0 ? 0xFF7A5A22 : 0xFF2A2440);
        g.fill(x0 + 1, y + 1, x0 + pillW - 1, y + 7, reached ? 0xFF3A3020 : 0xFF17131F);
        HeroGui.centered(g, this.font, Component.literal(number), x0 + pillW / 2.0f, y + 1.5f, reached ? 0xFFFFE7A0 : 0xFFB0A8C0, 0.55f);
        if (rewards.isEmpty()) {
            return;
        }
        Reward first = rewards.getFirst();
        int tx = x0 + pillW + 4;
        if (first.icon() != null) {
            icon(g, first.icon(), tx + 3.5f, y + 4.0f, first.iconW(), first.iconH(), first.iconScale() * 0.9f, reached ? 0xFFFFFFFF : 0xFFC8C0D8);
            tx += 10;
        }
        // so viele Belohnungen, wie ganz in die Zeile passen (keine halben)
        int room = Math.max(20, Math.round((x1 - tx) / 0.7f));
        net.minecraft.network.chat.MutableComponent line = Component.empty();
        for (int i = 0; i < rewards.size(); i++) {
            net.minecraft.network.chat.MutableComponent part = Component.empty();
            if (i > 0) {
                part.append(Component.literal("  ·  ").withColor(0x6E6880));
            }
            part.append(rewards.get(i).text().copy().withColor(rewards.get(i).color() & 0xFFFFFF));
            if (i > 0 && this.font.width(line) + this.font.width(part) > room) {
                break;
            }
            line.append(part);
        }
        List<FormattedCharSequence> text = this.font.split(line, room);
        if (!text.isEmpty()) {
            g.pose().pushMatrix();
            g.pose().translate(tx, y + 1);
            g.pose().scale(0.7f, 0.7f);
            g.text(this.font, text.getFirst(), 0, 0, 0xFFFFFFFF, true);
            g.pose().popMatrix();
        }
    }

    /** Ein Meilenstein vor dem Helden: Rang, Titel oder Fähigkeit. */
    private record Milestone(int level, Identifier icon, int iconW, int iconH, float iconScale, Component name, int color) {}

    /** Die nächsten {@code count} Meilensteine hinter Stufe {@code from}. */
    private static List<Milestone> milestones(int from, int count) {
        List<Milestone> out = new ArrayList<>();
        for (int level = from + 1; level <= HeroLevel.MAX_LEVEL && out.size() < count; level++) {
            HeroLevel.Rank rank = rankAt(level);
            HeroLevel.Title title = titleAt(level);
            HeroAbility ability = HeroAbility.unlockedAt(level);
            if (rank != null) {
                out.add(new Milestone(level, HeroGui.badge(rank), HeroGui.BADGE, HeroGui.BADGE, 0.8f, Component.translatable(
                        "gui.kingdomsatwar.path.reward.rank", Component.translatable(rank.translationKey())), HeroGui.rankColor(rank)));
            }
            if (title != null) {
                out.add(new Milestone(level, title.sprite(), 24, 24, 0.5f, Component.translatable("gui.kingdomsatwar.path.reward.title_named",
                        Component.translatable(title.translationKey())), title.color()));
            }
            if (ability != null) {
                out.add(new Milestone(level, ability.icon(), 24, 24, 0.5f, Component.translatable("gui.kingdomsatwar.path.ability",
                        Component.translatable(ability.translationKey())), ability.color()));
            }
        }
        return out.size() > count ? out.subList(0, count) : out;
    }

    /** Rechts: die nächsten Meilensteine mit dem Weg dorthin (anklicken: dorthin). */
    private void drawMilestones(GuiGraphicsExtractor g, HeroLevel.Hero hero, int x0, int y0, int x1, int y1, int mouseX, int mouseY) {
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, x0, y0, x1 - x0, y1 - y0);
        Font font = this.font;
        small(g, Component.translatable("gui.kingdomsatwar.path.milestones"), x0 + 9, y0 + 7, 0xFFFFE7A0, 0.8f, false);
        int rowH = 19;
        int top = y0 + 18;
        int count = Math.max(1, (y1 - 6 - top) / rowH);
        List<Milestone> list = milestones(hero.level(), count);
        if (list.isEmpty()) {
            small(g, Component.translatable("gui.kingdomsatwar.path.complete"), x0 + 9, top + 4, HeroGui.MUTED, 0.75f, false);
            return;
        }
        long have = hero.experience();
        long from = HeroLevel.total(hero.level());
        for (int i = 0; i < list.size(); i++) {
            Milestone m = list.get(i);
            int rx0 = x0 + 6;
            int rx1 = x1 - 6;
            int ry0 = top + i * rowH;
            int ry1 = ry0 + rowH - 2;
            boolean hover = mouseX >= rx0 && mouseX < rx1 && mouseY >= ry0 && mouseY < ry1;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.CARD, rx0, ry0, rx1 - rx0, ry1 - ry0, hover ? 0xFFFFFFFF : 0xFFC8C0D8);
            if (hover) {
                g.fill(rx0 + 2, ry0 + 2, rx1 - 2, ry1 - 2, 0x18FFE7A0);
            }
            icon(g, m.icon(), rx0 + 10, ry0 + (ry1 - ry0) / 2.0f, m.iconW(), m.iconH(), m.iconScale(), 0xFFFFFFFF);
            // rechts: die Stufe und wie viele Stufen noch
            Component at = Component.translatable("gui.kingdomsatwar.path.at_level", m.level());
            int steps = m.level() - hero.level();
            Component left = steps == 1 ? Component.translatable("gui.kingdomsatwar.path.level_left")
                    : Component.translatable("gui.kingdomsatwar.path.levels_left", steps);
            float rw = Math.max(font.width(at) * 0.7f, font.width(left) * 0.6f);
            small(g, at, rx1 - 5, ry0 + 3, HeroGui.TEXT, 0.7f, true);
            small(g, left, rx1 - 5, ry0 + 10, HeroGui.MUTED, 0.6f, true);
            // der Name (gekürzt, wenn er nicht passt)
            int nameW = Math.round((rx1 - rx0 - 22 - rw - 8) / 0.75f);
            List<FormattedCharSequence> name = font.split(m.name(), Math.max(20, nameW));
            if (!name.isEmpty()) {
                g.pose().pushMatrix();
                g.pose().translate(rx0 + 19, ry0 + 4);
                g.pose().scale(0.75f, 0.75f);
                g.text(font, name.getFirst(), 0, 0, m.color(), true);
                g.pose().popMatrix();
            }
            // der Weg dorthin: wie viel der Heldenerfahrung bis zu diesem Meilenstein schon gesammelt ist
            long need = HeroLevel.total(m.level());
            float k = need <= from ? 1.0f : Mth.clamp((float) (have - from) / (float) (need - from), 0.0f, 1.0f);
            int bx0 = rx0 + 19;
            int bx1 = Math.round(rx1 - 8 - rw);
            if (bx1 - bx0 > 12) {
                g.fill(bx0, ry0 + 11, bx1, ry0 + 13, 0xFF1A1628);
                g.fill(bx0, ry0 + 11, bx0 + Math.max(1, Math.round((bx1 - bx0) * k)), ry0 + 13, ARGB.color(255, m.color() & 0xFFFFFF));
            }
            this.milestoneRows.add(new int[] {rx0, ry0, rx1, ry1, m.level()});
        }
    }

    /** Eine Zeile der Einzelheiten: Symbol und Text. */
    private record Reward(@Nullable Identifier icon, int iconW, int iconH, float iconScale, Component text, int color) {}

    private static List<Reward> rewards(int level) {
        List<Reward> out = new ArrayList<>();
        HeroLevel.Rank rank = rankAt(level);
        HeroLevel.Title title = titleAt(level);
        HeroAbility ability = HeroAbility.unlockedAt(level);
        if (rank != null) {
            out.add(new Reward(HeroGui.badge(rank), HeroGui.BADGE, HeroGui.BADGE, 0.6f, Component.translatable("gui.kingdomsatwar.path.reward.rank",
                    Component.translatable(rank.translationKey())), rank.color()));
            if (rank == HeroLevel.Rank.LEGEND) {
                out.add(new Reward(null, 0, 0, 0, Component.translatable("gui.kingdomsatwar.path.reward.pat"), 0xFFE0B8FF));
            } else if (rank == HeroLevel.Rank.IMMORTAL) {
                out.add(new Reward(null, 0, 0, 0, Component.translatable("gui.kingdomsatwar.path.reward.immortal"), 0xFFFFE9A6));
            }
        }
        if (title != null) {
            out.add(new Reward(title.sprite(), 24, 24, 0.33f, Component.translatable("gui.kingdomsatwar.path.reward.title_named",
                    Component.translatable(title.translationKey())), title.color()));
        }
        if (ability != null) {
            out.add(new Reward(ability.icon(), 24, 24, 0.33f, Component.translatable("gui.kingdomsatwar.path.ability",
                    Component.translatable(ability.translationKey())), ability.color()));
        }
        if (level > 1) {
            int talents = HeroLevel.pointsFor(level) - HeroLevel.pointsFor(level - 1);
            if (talents > 0) {
                out.add(new Reward(TALENT, 12, 12, 0.6f, talents == 1 ? Component.translatable("gui.kingdomsatwar.path.point")
                        : Component.translatable("gui.kingdomsatwar.path.reward.points", talents), 0xFFFFE7A0));
            }
            int crafts = HeroLevel.craftPointsFor(level) - HeroLevel.craftPointsFor(level - 1);
            if (crafts > 0) {
                out.add(new Reward(CRAFT, 12, 12, 0.6f, Component.translatable("gui.kingdomsatwar.path.craft_point"), 0xFFB8E4FF));
            }
            Component might = HeroGui.might(level - 1, level);
            if (!might.getString().isEmpty()) {
                out.add(new Reward(MIGHT, 9, 9, 0.7f, Component.translatable("hero.kingdomsatwar.level_up.might", might), 0xFFE8D8B0));
            }
        } else {
            out.add(new Reward(null, 0, 0, 0, Component.translatable("gui.kingdomsatwar.path.start"), HeroGui.TEXT));
        }
        out.add(new Reward(null, 0, 0, 0, Component.translatable("gui.kingdomsatwar.path.needs", HeroGui.number(HeroLevel.total(level))), HeroGui.MUTED));
        return out;
    }

    // ------------------------------------------------------------------------------------------------ der ganze Weg im Kleinen

    private void drawScrubber(GuiGraphicsExtractor g, HeroLevel.Hero hero, float here) {
        int y = this.scrubberY();
        int x0 = 8;
        int x1 = this.width - 8;
        float span = x1 - x0;
        g.fill(x0 - 1, y - 1, x1 + 1, y + 3, 0xFF07060B);
        HeroLevel.Rank[] ranks = HeroLevel.Rank.values();
        for (int i = 0; i < ranks.length; i++) {
            int from = ranks[i].minLevel();
            int to = i + 1 < ranks.length ? ranks[i + 1].minLevel() : HeroLevel.MAX_LEVEL + 1;
            int a = Math.round(x0 + span * (from - 1) / HeroLevel.MAX_LEVEL);
            int b = Math.round(x0 + span * (to - 1) / HeroLevel.MAX_LEVEL);
            boolean reached = hero.level() >= from;
            int color = ranks[i].color();
            g.fill(a, y, b, y + 2, reached ? ARGB.color(255, color & 0xFFFFFF) : ARGB.color(255, ARGB.srgbLerp(0.7f, color, 0xFF1A1628) & 0xFFFFFF));
        }
        // das sichtbare Stück
        float from = 1.0f + (this.scroll - MARGIN) / PITCH;
        float to = 1.0f + (this.scroll + this.width - MARGIN) / PITCH;
        int vx0 = Math.round(x0 + span * Mth.clamp((from - 1.0f) / HeroLevel.MAX_LEVEL, 0.0f, 1.0f));
        int vx1 = Math.round(x0 + span * Mth.clamp((to - 1.0f) / HeroLevel.MAX_LEVEL, 0.0f, 1.0f));
        g.fill(vx0, y - 2, vx1, y - 1, 0xC0EDE3C8);
        g.fill(vx0, y + 3, vx1, y + 4, 0xC0EDE3C8);
        g.fill(vx0, y - 2, vx0 + 1, y + 4, 0xC0EDE3C8);
        g.fill(vx1 - 1, y - 2, vx1, y + 4, 0xC0EDE3C8);
        int hx = Math.round(x0 + span * (here - 1.0f) / HeroLevel.MAX_LEVEL);
        HeroGui.light(g, HeroGui.GLOW, hx, y + 1, 14.0f, 0.0f, 0xFFFFE58A, 0.9f);
        g.fill(hx - 1, y - 2, hx + 1, y + 4, 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------------------------------------ Hilfen

    private static HeroLevel.@Nullable Title titleAt(int level) {
        for (HeroLevel.Title title : HeroLevel.Title.values()) {
            if (title.minLevel() == level) {
                return title;
            }
        }
        return null;
    }

    private static HeroLevel.@Nullable Rank rankAt(int level) {
        for (HeroLevel.Rank rank : HeroLevel.Rank.values()) {
            if (rank.minLevel() == level) {
                return rank;
            }
        }
        return null;
    }

    /** Eine feste Zufallszahl (0 bis 1) je Nummer – Funken sehen jedes Mal gleich aus. */
    private static float hash(int i) {
        int x = i * 0x27d4eb2d + 0x165667b1;
        x ^= x >>> 15;
        x *= 0x85ebca6b;
        x ^= x >>> 13;
        return (x & 0xFFFFFF) / (float) 0xFFFFFF;
    }
}
