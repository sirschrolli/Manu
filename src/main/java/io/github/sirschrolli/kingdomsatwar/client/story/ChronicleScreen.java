package io.github.sirschrolli.kingdomsatwar.client.story;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.dragon.DragonType;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownView;
import io.github.sirschrolli.kingdomsatwar.story.Chapter;
import io.github.sirschrolli.kingdomsatwar.story.ChronicleData;
import io.github.sirschrolli.kingdomsatwar.story.Story;
import io.github.sirschrolli.kingdomsatwar.story.StoryProgress.Flag;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Die Chronik des Siegels als aufgeschlagenes Buch: links das Verzeichnis der Kapitel (erreichte mit Haken, das aktuelle markiert,
 * künftige noch verborgen) und unten der Zustand des Siegels; rechts das gewählte Kapitel mit Zielen, Hinweisen, wohin es geht, und der
 * Erzählung – bei den sechs Drachen eine Liste mit Zustand und ungefährer Lage jedes Nests. Lange Seiten lassen sich
 * mit dem Mausrad blättern.
 *
 * <p>Seit 1.0 Beta 17 reicht das Verzeichnis bis zum Ende der Geschichte (elf Einträge, je eine Zeile), und jedes Kapitel sagt, was als
 * Nächstes zu tun ist und wo. Auf Wunsch liest der Erzähler die Seite vor (das Zeichen oben rechts): Der Absatz, bei dem er gerade ist, hebt
 * sich ab, und die Seite blättert mit.
 */
public class ChronicleScreen extends Screen implements UiTheme.ParchmentStyle {
    /** Wann das Fenster aufging (für das sanfte Aufgehen, siehe {@link UiMotion}). */
    private long openedAt;
    private static final Identifier BOOK = KingdomsAtWar.id("textures/gui/chronicle.png");
    private static final int TEX_W = 512;
    private static final int TEX_H = 256;
    private static final int W = 320;
    private static final int H = 200;
    private static final int LEFT_X = 20;
    private static final int RIGHT_X = 172;
    private static final int PAGE_W = 128;
    private static final int TOP = 16;
    private static final int BOTTOM = 186;
    private static final int ENTRY_Y = TOP + 23;
    private static final int ENTRY_H = 11;
    /** Breite der Spalte mit den Ziffern im Verzeichnis. */
    private static final int NUMERAL_W = 30;
    private static final int BODY_Y = TOP + 34;

    private static final int INK = 0xFF3A2414;
    private static final int MUTED = 0xFF7A6248;
    /** Die übrigen Absätze, während der Erzähler einen vorliest. */
    private static final int FADED = 0xFFA08A6A;
    private static final int RED = 0xFF7A1E12;
    private static final int GOLD = 0xFF94600E;
    private static final int GREEN = 0xFF2E6B2E;
    private static final int PURPLE = 0xFF5B2A86;

    /** Was zur Krönung nötig ist, in der Reihenfolge, in der man es angeht (ohne das Siegel – das ist hier längst gebrochen). */
    private static final int[] CROWN_STEPS = {TownView.CROWN_CITY, TownView.CROWN_REPUTATION, TownView.CROWN_HALL, TownView.CROWN_CROWN};

    /** Die Abschnitte der Chronik (die Drachen-Kapitel III–VIII stehen gemeinsam). */
    private enum Part {
        PROLOG(Chapter.PROLOG, Chapter.PROLOG, "Prolog"),
        KINGDOM(Chapter.KINGDOM, Chapter.KINGDOM, "I"),
        CHRONICLE(Chapter.CHRONICLE, Chapter.CHRONICLE, "II"),
        DRAGONS(Chapter.DRAGON_1, Chapter.DRAGON_6, "III–VIII"),
        SEAL(Chapter.SEAL, Chapter.SEAL, "IX"),
        NYXAR(Chapter.NYXAR, Chapter.NYXAR, "X"),
        CROWN(Chapter.CROWN, Chapter.CROWN, "XI"),
        VOID(Chapter.VOID, Chapter.VOID, "XII"),
        ABYSS(Chapter.ABYSS, Chapter.ABYSS, "XIII"),
        CREATOR(Chapter.CREATOR, Chapter.CREATOR, "XIV"),
        END(Chapter.END, Chapter.END, "Epilog");

        final Chapter first;
        final Chapter last;
        final String numeral;

        Part(Chapter first, Chapter last, String numeral) {
            this.first = first;
            this.last = last;
            this.numeral = numeral;
        }

        String id() {
            return this == DRAGONS ? "dragons" : this.first.id();
        }

        /** „Kapitel IX“, „Prolog“ oder „Epilog“. */
        Component label() {
            return this == PROLOG ? Component.translatable("chapter.kingdomsatwar.label.prolog")
                    : this == END ? Component.translatable("chapter.kingdomsatwar.label.epilog")
                    : Component.translatable("chapter.kingdomsatwar.label", this.numeral);
        }

        /** Die Ziffer für das Verzeichnis (bei Prolog und Epilog das Wort). */
        Component number() {
            return this == PROLOG || this == END ? this.label() : Component.literal(this.numeral);
        }

        static Part of(Chapter chapter) {
            for (Part part : values()) {
                if (chapter.ordinal() >= part.first.ordinal() && chapter.ordinal() <= part.last.ordinal()) {
                    return part;
                }
            }
            return PROLOG;
        }
    }

    /** Eine Zeile der rechten Seite ({@code paragraph}: der wievielte Absatz der Erzählung sie ist, −1 = keiner). */
    private record Line(FormattedCharSequence text, int color, int indent, int icon, boolean iconLit, int gap, int paragraph) {
        Line(FormattedCharSequence text, int color, int indent, int icon, boolean iconLit, int gap) {
            this(text, color, indent, icon, iconLit, gap, -1);
        }
    }

    /** Lage und Größe des Zeichens zum Vorlesen (oben rechts auf der rechten Seite). */
    private static final int VOICE_X = RIGHT_X + PAGE_W - 11;
    private static final int VOICE_Y = TOP - 1;
    private static final int VOICE_W = 11;
    private static final int VOICE_H = 9;

    private final ChronicleData data;
    private Part selected;
    private final List<Line> lines = new ArrayList<>();
    private int contentHeight;
    private double scroll;
    private int left;
    private int top;
    /** Der Erzähler liest die Seite vor (seit 1.0 Beta 17): seine Stimme, seit wann, und wann jeder Absatz beginnt. */
    private @Nullable SoundInstance reading;
    private long readingSince;
    private double[] marks = new double[0];
    /** Der Absatz, zu dem die Seite zuletzt mitgeblättert ist, und wohin sie gerade gleitet (−1: nirgendwohin). */
    private int followed = -1;
    private double glide = -1.0;

    public ChronicleScreen(ChronicleData data) {
        super(Component.translatable("gui.kingdomsatwar.chronicle.title"));
        this.data = data;
        this.selected = Part.of(data.current());
    }

    @Override
    protected void init() {
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
        this.left = (this.width - W) / 2;
        this.top = (this.height - H) / 2;
        this.buildPage();
    }

    /** Schlägt einen Abschnitt auf (0 = Prolog … 10 = Epilog), auch für die Screenshot-Automatik. */
    public void select(int index) {
        Part part = Part.values()[Math.max(0, Math.min(Part.values().length - 1, index))];
        if (this.unlocked(part)) {
            this.stopReading();
            this.selected = part;
            this.buildPage();
        }
    }

    // =====================================================================================
    // Vorlesen
    // =====================================================================================

    /** Die Aufnahme zur aufgeschlagenen Seite. */
    private String recording() {
        return "page_" + this.selected.id();
    }

    /** Der Erzähler liest die Seite vor – oder hört auf. */
    public void toggleReading() {
        if (this.reading != null) {
            this.stopReading();
            return;
        }
        ChapterCardOverlay.hush();
        this.marks = StoryNarration.marks(this.recording());
        this.reading = StoryNarration.play(this.recording());
        this.readingSince = Util.getMillis();
        this.followed = -1;
    }

    private void stopReading() {
        if (this.reading != null) {
            this.minecraft.getSoundManager().stop(this.reading);
            this.reading = null;
        }
        this.glide = -1.0;
    }

    /** Der Absatz, bei dem der Vorleser gerade ist (−1: er liest nicht). */
    private int readParagraph() {
        if (this.reading == null) {
            return -1;
        }
        double seconds = (Util.getMillis() - this.readingSince) / 1000.0;
        int at = -1;
        for (int i = 0; i < this.marks.length; i++) {
            if (seconds >= this.marks[i] - 0.15) {
                at = i;
            }
        }
        return at;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.reading != null && Util.getMillis() - this.readingSince > 1500L && !this.minecraft.getSoundManager().isActive(this.reading)) {
            this.reading = null;     // die Seite ist zu Ende
        }
        int visible = BOTTOM - BODY_Y;
        int at = this.readParagraph();
        if (at >= 0 && at != this.followed) {
            // die Seite blättert mit
            this.followed = at;
            int y = 0;
            for (Line line : this.lines) {
                y += line.gap();
                if (line.paragraph() == at) {
                    this.glide = Mth.clamp(y - 14.0, 0.0, Math.max(0, this.contentHeight - visible));
                    break;
                }
                y += 10;
            }
        }
        if (this.glide >= 0.0) {
            this.scroll += (this.glide - this.scroll) * 0.22;
            if (Math.abs(this.glide - this.scroll) < 0.6) {
                this.scroll = this.glide;
                this.glide = -1.0;
            }
        }
    }

    @Override
    public void removed() {
        super.removed();
        this.stopReading();
    }

    private boolean overVoice(double mx, double my) {
        return mx >= this.left + VOICE_X - 2 && mx < this.left + VOICE_X + VOICE_W + 2 && my >= this.top + VOICE_Y - 2
                && my < this.top + VOICE_Y + VOICE_H + 2 && (this.reading != null || StoryNarration.audible(this.recording()));
    }

    private boolean unlocked(Part part) {
        return part.first.ordinal() <= this.data.chapter();
    }

    private boolean done(Part part) {
        return part.last.ordinal() < this.data.chapter();
    }

    // =====================================================================================
    // Inhalt der rechten Seite
    // =====================================================================================

    private void buildPage() {
        this.lines.clear();
        this.scroll = 0;
        Part part = this.selected;
        Component story = Component.translatable("chronicle.kingdomsatwar." + part.id() + ".text");
        switch (part) {
            case PROLOG, END -> this.tale(story);
            case KINGDOM -> {
                this.heading();
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.town"), this.data.has(Flag.TOWN_FOUNDED) || this.done(part));
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.recruit"), this.data.has(Flag.RECRUITED) || this.done(part));
                this.story(story);
            }
            case CHRONICLE -> {
                this.heading();
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.read", Component.keybind("key.kingdomsatwar.chronicle")), true);
                boolean found = this.data.has(Flag.FOUND_CIRCLE) || this.done(part);
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.find_circle"), found);
                this.hint(this.circleHint());
                this.story(story);
            }
            case DRAGONS -> {
                this.heading();
                int defeated = this.data.defeated();
                int inserted = this.data.insertedCount();
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.defeat", defeated), defeated >= 6);
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.insert", inserted), inserted >= 6 || this.data.sealBroken());
                Component next = this.nextDragon();
                if (next != null) {
                    this.hint(next);
                }
                this.gap(4);
                for (ChronicleData.Dragon dragon : this.data.dragons()) {
                    this.dragon(dragon);
                }
                this.hint(this.circleHint());
                this.story(story);
            }
            case SEAL -> {
                this.heading();
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.enter_shadow"), this.data.has(Flag.ENTERED_SHADOW) || this.done(part));
                this.hint(this.gateHint());
                this.story(story);
            }
            case NYXAR -> {
                this.heading();
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.nyxar"), this.data.has(Flag.NYXAR_DEFEATED) || this.done(part));
                this.targetHint(part);
                this.story(story);
            }
            case CROWN -> {
                this.heading();
                boolean crowned = this.data.has(Flag.CROWNED);
                if (!crowned) {
                    if (this.data.crown() == 0) {
                        this.goal(Component.translatable("chronicle.kingdomsatwar.goal.town"), false);
                    } else {
                        for (int bit : CROWN_STEPS) {
                            this.goal(Component.translatable("gui.kingdomsatwar.town.crown." + Integer.numberOfTrailingZeros(bit)),
                                    (this.data.crown() & bit) != 0);
                        }
                    }
                }
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.crown"), crowned);
                this.story(story);
            }
            case VOID -> {
                this.heading();
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.enter_void"), this.data.has(Flag.ENTERED_VOID) || this.done(part));
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.king"), this.data.has(Flag.KING_DEFEATED) || this.done(part));
                this.targetHint(part);
                this.story(story);
            }
            case ABYSS -> {
                this.heading();
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.enter_abyss"), this.data.has(Flag.ENTERED_ABYSS) || this.done(part));
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.eater"), this.data.has(Flag.EATER_DEFEATED) || this.done(part));
                this.targetHint(part);
                this.story(story);
            }
            case CREATOR -> {
                this.heading();
                this.goal(Component.translatable("chronicle.kingdomsatwar.goal.creator"), this.data.has(Flag.CREATOR_DEFEATED));
                this.story(story);
            }
        }
        int y = 0;
        for (Line line : this.lines) {
            y += line.gap() + 10;
        }
        this.contentHeight = y;
    }

    /** Die Erzählung des Kapitels unter Zielen und Hinweisen, durch eine Zierlinie abgesetzt. */
    private void story(Component story) {
        this.gap(6);
        this.lines.add(new Line(FormattedCharSequence.EMPTY, INK, 0, 200, false, 0));
        this.gap(4);
        this.tale(story);
    }

    /** Die Erzählung selbst, Absatz für Absatz (beim Vorlesen hebt sich der ab, bei dem der Erzähler gerade ist). */
    private void tale(Component story) {
        String[] paragraphs = story.getString().split("\n\n");
        for (int i = 0; i < paragraphs.length; i++) {
            if (i > 0) {
                this.gap(10);
            }
            for (FormattedCharSequence row : this.font.split(Component.literal(paragraphs[i]), PAGE_W)) {
                this.lines.add(new Line(row, INK, 0, -1, false, 0, i));
            }
        }
    }

    private void paragraph(Component text, int color, int indent) {
        for (FormattedCharSequence row : this.font.split(text, PAGE_W - indent)) {
            this.lines.add(new Line(row, color, indent, -1, false, 0));
        }
    }

    private void gap(int pixels) {
        this.lines.add(new Line(FormattedCharSequence.EMPTY, INK, 0, -1, false, pixels - 10));
    }

    private void heading() {
        this.lines.add(new Line(Component.translatable("chronicle.kingdomsatwar.goals").withStyle(ChatFormatting.BOLD).getVisualOrderText(),
                RED, 0, -1, false, 0));
    }

    /** Wohin es geht (violett, etwas abgesetzt). */
    private void hint(Component text) {
        this.gap(4);
        this.paragraph(text, PURPLE, 0);
    }

    /** Ein Ziel mit Kästchen (Symbol 100/101 = leer/abgehakt). */
    private void goal(Component text, boolean reached) {
        List<FormattedCharSequence> split = this.font.split(text, PAGE_W - 12);
        for (int i = 0; i < split.size(); i++) {
            this.lines.add(new Line(split.get(i), reached ? GREEN : INK, 12, i == 0 ? (reached ? 101 : 100) : -1, false, i == 0 ? 2 : 0));
        }
    }

    /** Ein Drache: Zeichen seines Elements, Name (oder Gerücht) und darunter Zustand oder Hinweis. */
    private void dragon(ChronicleData.Dragon dragon) {
        DragonType type = dragon.element();
        List<FormattedCharSequence> nameLines = this.font.split(name(dragon).withStyle(ChatFormatting.BOLD), PAGE_W - 16);
        for (int i = 0; i < nameLines.size(); i++) {
            this.lines.add(new Line(nameLines.get(i), INK, 16, i == 0 ? type.ordinal() : -1, dragon.phase() == 2, i == 0 ? 3 : 0));
        }
        Component status;
        int color;
        if (dragon.inserted()) {
            status = Component.translatable("chronicle.kingdomsatwar.dragon.inserted");
            color = GREEN;
        } else if (dragon.phase() == 2) {
            status = Component.translatable("chronicle.kingdomsatwar.dragon.defeated");
            color = GOLD;
        } else if (dragon.phase() == 1) {
            status = Component.translatable("chronicle.kingdomsatwar.dragon.awake");
            color = RED;
        } else if (dragon.discovered()) {
            status = Component.translatable("chronicle.kingdomsatwar.dragon.sleeps",
                    Component.translatable("lair.kingdomsatwar." + type.id() + ".name"), this.where(dragon.place(), true));
            color = MUTED;
        } else {
            status = Component.translatable("chronicle.kingdomsatwar.dragon.rumor",
                    Component.translatable("lair.kingdomsatwar." + type.id() + ".hint"), this.where(dragon.place(), false));
            color = MUTED;
        }
        this.paragraph(status, color, 16);
    }

    /** Der Name eines Drachen – oder, solange er unentdeckt ist, was man sich über ihn erzählt. */
    private static net.minecraft.network.chat.MutableComponent name(ChronicleData.Dragon dragon) {
        return dragon.discovered() ? Component.translatable("boss.kingdomsatwar." + dragon.element().id())
                : Component.translatable("lair.kingdomsatwar." + dragon.element().id() + ".unknown");
    }

    /** Der nächste Schritt bei den Drachen: ein Splitter, der noch in den Kreis gehört, sonst das nächstgelegene Nest. */
    private @Nullable Component nextDragon() {
        if (this.data.defeated() > this.data.insertedCount() && !this.data.sealBroken()) {
            return Component.translatable("chronicle.kingdomsatwar.next.shard");
        }
        ChronicleData.Dragon next = this.data.nearest();
        if (next == null) {
            return null;
        }
        return next.place().direction() == ChronicleData.HERE ? Component.translatable("chronicle.kingdomsatwar.next.here", name(next))
                : Component.translatable("chronicle.kingdomsatwar.next.dragon", name(next), round(next.place().distance()),
                        Component.translatable(Story.directionKey(next.place().direction())));
    }

    private Component circleHint() {
        return this.placeHint("circle", this.data.circle());
    }

    private Component gateHint() {
        return this.placeHint("gate", this.data.circle());
    }

    /** Zitadelle, Thron oder Hort: wohin es in dieser Welt geht – oder dass die Chronik es erst dort zeigt. */
    private void targetHint(Part part) {
        if (!this.done(part)) {
            boolean there = part.first == this.data.current();
            this.hint(this.placeHint("target." + part.id(), there ? this.data.target() : ChronicleData.Place.NONE));
        }
    }

    private Component placeHint(String key, ChronicleData.Place place) {
        String base = "chronicle.kingdomsatwar." + key + ".";
        if (place.direction() == ChronicleData.HERE) {
            return Component.translatable(base + "here");
        }
        if (!place.known()) {
            return Component.translatable(base + "unknown");
        }
        return Component.translatable(base + "distance", round(place.distance()), Component.translatable(Story.directionKey(place.direction())));
    }

    /** Lage eines Nests: genau (wenn entdeckt) oder nur ungefähr („weit im Norden“). */
    private Component where(ChronicleData.Place place, boolean exact) {
        if (place.direction() == ChronicleData.HERE) {
            return Component.translatable("chronicle.kingdomsatwar.where.here");
        }
        if (place.direction() == ChronicleData.UNKNOWN) {
            return Component.translatable("chronicle.kingdomsatwar.where.unknown");
        }
        if (place.direction() == ChronicleData.NOWHERE) {
            return Component.translatable("chronicle.kingdomsatwar.where.nowhere");
        }
        Component dir = Component.translatable(Story.directionKey(place.direction()));
        if (exact) {
            return Component.translatable("chronicle.kingdomsatwar.where.exact", round(place.distance()), dir);
        }
        String key = place.distance() < 500 ? "near" : place.distance() < 1200 ? "some" : "far";
        return Component.translatable("chronicle.kingdomsatwar.where." + key, dir);
    }

    private static int round(int distance) {
        return Math.max(10, Math.round(distance / 10.0f) * 10);
    }

    // =====================================================================================
    // Eingaben
    // =====================================================================================

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.overVoice(event.x(), event.y())) {
            this.toggleReading();
            return true;
        }
        Part part = this.partAt(event.x(), event.y());
        if (part != null && part != this.selected && this.unlocked(part)) {
            this.stopReading();
            this.selected = part;
            this.buildPage();
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f));
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    private @Nullable Part partAt(double mx, double my) {
        for (Part part : Part.values()) {
            int x = this.left + LEFT_X - 4;
            int y = this.top + ENTRY_Y + part.ordinal() * ENTRY_H;
            if (mx >= x && mx < x + PAGE_W + 8 && my >= y && my < y + ENTRY_H) {
                return part;
            }
        }
        return null;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int visible = BOTTOM - BODY_Y;
        if (this.contentHeight > visible) {
            this.glide = -1.0;     // wer selbst blättert, den zieht der Vorleser nicht zurück
            this.scroll = Mth.clamp(this.scroll - scrollY * 12.0, 0.0, this.contentHeight - visible);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.minecraft.options.keyInventory.matches(event)
                || io.github.sirschrolli.kingdomsatwar.client.ModKeyMappings.CHRONICLE.matches(event)) {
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
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK, this.left, this.top, 0.0f, 0.0f, W, H, TEX_W, TEX_H);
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
        this.drawLeftPage(g, mouseX, mouseY);
        this.drawRightPage(g);
        if (this.reading != null || StoryNarration.audible(this.recording())) {
            boolean over = this.overVoice(mouseX, mouseY);
            int x = this.left + VOICE_X;
            int y = this.top + VOICE_Y;
            if (over) {
                g.fill(x - 2, y - 2, x + VOICE_W + 2, y + VOICE_H + 2, 0x30784A1E);
                g.setTooltipForNextFrame(this.font, Component.translatable(this.reading != null ? "chronicle.kingdomsatwar.read.stop"
                        : "chronicle.kingdomsatwar.read.start"), mouseX, mouseY);
            }
            g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x, y, this.reading != null ? 385.0f : 372.0f, 0.0f, VOICE_W, VOICE_H, TEX_W, TEX_H);
        }
    }

    private void drawLeftPage(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x0 = this.left + LEFT_X;
        int y0 = this.top;
        Component title = this.title.copy().withStyle(ChatFormatting.BOLD);
        g.text(this.font, title, x0 + PAGE_W / 2 - this.font.width(title) / 2, y0 + TOP + 1, RED, false);
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x0 + PAGE_W / 2 - 55, y0 + TOP + 12, 320.0f, 94.0f, 110, 7, TEX_W, TEX_H);

        // Verzeichnis: Ziffer rechtsbündig in ihrer Spalte, dahinter der Name, rechts der Zustand
        Part hovered = this.partAt(mouseX, mouseY);
        for (Part part : Part.values()) {
            int y = y0 + ENTRY_Y + part.ordinal() * ENTRY_H;
            boolean open = this.unlocked(part);
            if (part == this.selected || part == hovered && open) {
                g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x0 - 4, y, 0.0f, part == this.selected ? 200.0f : 220.0f, PAGE_W + 8, ENTRY_H,
                        PAGE_W + 8, 18, TEX_W, TEX_H);
            }
            Component number = part.number();
            this.fitted(g, number, x0 + NUMERAL_W - 4 - Math.min(NUMERAL_W - 3, this.font.width(number) * 0.75f), y + 3, NUMERAL_W - 3, 0.75f,
                    open ? GOLD : MUTED);
            Component name = open ? Component.translatable("chapter.kingdomsatwar." + part.id() + ".short") : Component.literal("· · ·");
            this.fitted(g, name, x0 + NUMERAL_W, y + 2, PAGE_W - NUMERAL_W - 12, 1.0f, !open ? MUTED : part == this.selected ? RED : INK);
            int icon = !open ? 2 : this.done(part) ? 0 : 1;
            g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x0 + PAGE_W - 10, y + 1, 320.0f + icon * 10, 0.0f, 9, 9, TEX_W, TEX_H);
        }

        // Zustand des Siegels: sechs Zeichen, leuchtend, wenn der Splitter steckt
        int sy = y0 + BOTTOM - 23;
        Component label = this.data.sealBroken()
                ? Component.translatable("chronicle.kingdomsatwar.seal.broken")
                : Component.translatable("chronicle.kingdomsatwar.seal.count", this.data.insertedCount());
        g.text(this.font, label, x0 + PAGE_W / 2 - this.font.width(label) / 2, sy + 14, this.data.sealBroken() ? PURPLE : MUTED, false);
        int iconsW = 6 * 14 - 2;
        int ix = x0 + PAGE_W / 2 - iconsW / 2;
        for (DragonType type : io.github.sirschrolli.kingdomsatwar.worldgen.seal.SealCircleLayout.RING) {
            boolean lit = this.data.sealBroken() || this.data.dragons().stream().anyMatch(d -> d.element() == type && d.inserted());
            g.blit(RenderPipelines.GUI_TEXTURED, BOOK, ix, sy, 320.0f + type.ordinal() * 13, lit ? 12.0f : 25.0f, 12, 12, TEX_W, TEX_H);
            ix += 14;
        }
    }

    /** Text in höchstens dieser Größe – und kleiner, wenn er sonst breiter als {@code maxWidth} wäre. */
    private void fitted(GuiGraphicsExtractor g, Component text, float x, float y, float maxWidth, float size, int color) {
        float scale = Math.min(size, maxWidth / Math.max(1, this.font.width(text)));
        g.pose().pushMatrix();
        g.pose().translate(x, y + (size - scale) * 4.0f);
        g.pose().scale(scale, scale);
        g.text(this.font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private void drawRightPage(GuiGraphicsExtractor g) {
        int x0 = this.left + RIGHT_X;
        int y0 = this.top;
        Part part = this.selected;
        Component label = part.label();
        g.text(this.font, label, x0 + PAGE_W / 2 - this.font.width(label) / 2, y0 + TOP, MUTED, false);
        Component title = Component.translatable(part == Part.DRAGONS ? "chapter.kingdomsatwar.dragons" : part.first.titleKey())
                .withStyle(ChatFormatting.BOLD);
        float width = Math.min(PAGE_W, this.font.width(title));
        this.fitted(g, title, x0 + PAGE_W / 2.0f - width / 2.0f, y0 + TOP + 11, PAGE_W, 1.0f, RED);
        g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x0 + PAGE_W / 2 - 55, y0 + TOP + 22, 320.0f, 94.0f, 110, 7, TEX_W, TEX_H);

        int areaTop = y0 + BODY_Y;
        int areaBottom = y0 + BOTTOM;
        g.enableScissor(x0 - 2, areaTop - 1, x0 + PAGE_W + 4, areaBottom);
        int y = areaTop - (int) this.scroll;
        int read = this.readParagraph();
        for (Line line : this.lines) {
            y += line.gap();
            // nur ganze Zeilen: was oben oder unten nur halb hineinpasst, bleibt weg (statt mitten durch die Schrift
            // abgeschnitten zu werden)
            int lineTop = line.icon() >= 0 && line.icon() < 100 ? y - 2 : y;
            int lineBottom = line.icon() >= 0 && line.icon() < 100 ? y + 10 : y + 9;
            if (lineTop >= areaTop - 2 && lineBottom <= areaBottom + 1) {
                if (line.icon() == 200) {
                    g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x0 + PAGE_W / 2 - 55, y + 1, 320.0f, 94.0f, 110, 7, TEX_W, TEX_H);
                } else if (line.icon() >= 100) {
                    g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x0 + 1, y, 350.0f + (line.icon() - 100) * 10, 0.0f, 9, 9, TEX_W, TEX_H);
                } else if (line.icon() >= 0) {
                    g.blit(RenderPipelines.GUI_TEXTURED, BOOK, x0, y - 2, 320.0f + line.icon() * 13, line.iconLit() ? 12.0f : 25.0f, 12, 12,
                            TEX_W, TEX_H);
                }
                g.text(this.font, line.text(), x0 + line.indent(), y, read >= 0 && line.paragraph() >= 0 && line.paragraph() != read ? FADED
                        : line.color(), false);
            }
            y += 10;
        }
        g.disableScissor();
        // Blätter-Hinweis, wenn die Seite länger ist
        int visible = BOTTOM - BODY_Y;
        if (this.contentHeight > visible) {
            if (this.scroll < this.contentHeight - visible - 1) {
                g.text(this.font, "▼", x0 + PAGE_W - 4, areaBottom + 1, MUTED, false);
            }
            if (this.scroll > 1) {
                g.text(this.font, "▲", x0 + PAGE_W - 4, areaTop - 9, MUTED, false);
            }
        }
    }
}
