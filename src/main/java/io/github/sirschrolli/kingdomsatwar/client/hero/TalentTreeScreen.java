package io.github.sirschrolli.kingdomsatwar.client.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.network.HeroTalentPayload;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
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
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Der Talentbaum (seit 3.6.2) – ein einziger großer Baum im dunkelgoldenen Stil des Charakterfensters, unter einem Sternenhimmel. Man
 * beginnt in der Mitte: dort das Abzeichen des Helden in einer goldenen Windrose, um sie ein Kreis, auf dem die vier Gabelungen sitzen.
 * Von ihnen führen die Wege nach oben (Kampf), rechts (Mystik), unten (Handwerk) und links (Natur), jeder mit zwei oder drei Ästen, und
 * je weiter nach außen, desto tiefer im Ast. Hinter jedem Weg ein Nebel in seiner Farbe; an seinem Ende jeder Ast mit seinem Namen.
 * Runde Fassungen für die Talente, achteckige Wappen für die Meisterschaften; offene Knoten sind Silber, Knoten mit Punkten tragen einen
 * Ring in der Farbe ihres Asts, volle sind golden.
 *
 * <p>Seit 3.7.2 ist der Baum verborgen, wo man noch nicht war: Zu sehen ist nur, was man erforscht hat, und was sich als Nächstes
 * öffnet ({@link HeroLevel.Hero#revealed}). Wohin ein Ast weiter führt, zeigt nur ein Ansatz, der sich im Dunkel verliert; hat der
 * Knoten davor genug Punkte, wächst der Ast hinüber, und der neue Knoten tritt aus einem Lichtring hervor. Auch die Namen der Äste und
 * „Ganzer Baum“ richten sich nach dem, was zu sehen ist.
 *
 * <p>Seit dem großen Talentbaum (3.8.0) ist er das ganze Levelsystem: Jede Heldenstufe bringt einen Punkt (bis Stufe 1000), die Äste
 * reichen bis zu sieben Knoten weit, und in ihrer Mitte läuft ein Rückgrat aus Fähigkeiten, Heldenkraft und dem, was am Ende des Wegs
 * wartet. Die stärkeren Knoten öffnen sich erst ab einer Heldenstufe: Hat der Knoten davor genug Punkte, sieht man sie schon – versiegelt,
 * mit der Stufe darunter, ab der sie sich öffnen.
 *
 * <p>Beim Öffnen wächst der Baum aus der Mitte nach außen. Die Äste füllen sich mit den Punkten des Vorgängers – ist der nächste Knoten
 * offen, leuchten sie, und ein Funke wandert hinüber. Ein Klick steckt einen Punkt hinein (mit Umschalt fünf), ein neuer Punkt blitzt
 * auf, ein Knoten, der sich öffnet, schickt einen Lichtring aus; was nicht geht, schüttelt den Kopf. Mit gedrückter Maus verschiebt man
 * den Baum, das Mausrad zoomt; „Ganzer Baum“ zeigt alles. Unten führt ein Knopf zurück zum Charakter, ein anderer verteilt den ganzen
 * Baum neu (gegen Bronze).
 */
public class TalentTreeScreen extends Screen implements UiTheme.HeroStyle {
    // ---------------------------------------------------------------- der Baum (Einheiten des Baums; die Mitte bei 0, y nach unten)
    /** Die Gabelungen auf dem Kreis um die Mitte. */
    private static final float HUB_R = 74.0f;
    /** Wo die Äste beginnen (Abstand von der Mitte) und wie weit eine Stufe reicht – auf den senkrechten und den waagerechten Wegen. */
    private static final float START = 130.0f;
    private static final float STEP_V = 52.0f;
    private static final float STEP_H = 58.0f;
    /**
     * Abstand der beiden äußeren Spalten eines Asts (die mittlere liegt dazwischen) und der Äste eines Wegs – senkrecht bzw.
     * waagerecht (seit 3.8.0 drei Spalten: Meisterschaften, Rückgrat, was dazugehört).
     */
    private static final float COL_V = 68.0f;
    private static final float LANE_V = 110.0f;
    private static final float COL_H = 84.0f;
    private static final float LANE_H = 136.0f;
    private static final int NODE = 28;
    private static final int HALF = NODE / 2;
    // ---------------------------------------------------------------- das Fenster
    private static final int HEADER = 40;
    private static final int FOOTER = 34;
    private static final float MAX_ZOOM = 1.8f;
    /** Das Schloss eines versiegelten Knotens (auch im Charakterfenster und in der Heldenleiste). */
    static final Identifier LOCK = KingdomsAtWar.id("hero/tree/lock");
    private static final Identifier ROSE = KingdomsAtWar.id("hero/tree/rose");
    private static final Identifier HUB = KingdomsAtWar.id("hero/tree/hub");

    /** Wo jeder Knoten steht, wo die Äste ihren Namen haben, die Gabelungen und der Umriss des Baums. */
    private static final Map<HeroSkill, float[]> POS = new EnumMap<>(HeroSkill.class);
    /** Wie weit jeder Ast quer zu seinem Weg liegt (seine Bahn). */
    private static final Map<HeroSkill.Branch, Float> ACROSS = new EnumMap<>(HeroSkill.Branch.class);
    private static final Map<HeroSkill.Arm, float[]> HUB_POS = new EnumMap<>(HeroSkill.Arm.class);
    private static final float[] BOUNDS = new float[4];

    static {
        float minX = 0.0f;
        float maxX = 0.0f;
        float minY = 0.0f;
        float maxY = 0.0f;
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            boolean vertical = arm.dx() == 0;
            float col = vertical ? COL_V : COL_H;
            float lane = vertical ? LANE_V : LANE_H;
            float step = vertical ? STEP_V : STEP_H;
            // quer zum Weg: senkrechte Wege nach rechts, waagerechte nach unten
            float px = vertical ? 1.0f : 0.0f;
            float py = vertical ? 0.0f : 1.0f;
            HUB_POS.put(arm, new float[] {arm.dx() * HUB_R, arm.dy() * HUB_R});
            List<HeroSkill.Branch> branches = arm.branches();
            for (int j = 0; j < branches.size(); j++) {
                HeroSkill.Branch branch = branches.get(j);
                float across = (j - (branches.size() - 1) / 2.0f) * lane;
                ACROSS.put(branch, across);
                for (HeroSkill skill : HeroSkill.values()) {
                    if (skill.branch() == branch) {
                        float along = START + (skill.depth() - 1) * step;
                        float side = across + skill.side() * col / 2.0f;
                        float x = arm.dx() * along + px * side;
                        float y = arm.dy() * along + py * side;
                        POS.put(skill, new float[] {x, y});
                        minX = Math.min(minX, x - HALF);
                        maxX = Math.max(maxX, x + HALF);
                        minY = Math.min(minY, y - HALF);
                        maxY = Math.max(maxY, y + HALF + 9.0f);
                    }
                }
                // der Name des Asts hinter seinem äußersten Knoten
                float outer = START + (branch.reach() - 1) * step;
                float lx;
                float ly;
                if (vertical) {
                    lx = across;
                    ly = arm.dy() < 0 ? -outer - HALF - 11.0f : outer + HALF + 19.0f;
                } else {
                    lx = arm.dx() * (outer + HALF + 8.0f);
                    ly = across - 4.0f;
                }
                minX = Math.min(minX, vertical ? lx - 40.0f : arm.dx() < 0 ? lx - 70.0f : lx);
                maxX = Math.max(maxX, vertical ? lx + 40.0f : arm.dx() > 0 ? lx + 70.0f : lx);
                minY = Math.min(minY, ly - 6.0f);
                maxY = Math.max(maxY, ly + 10.0f);
            }
        }
        BOUNDS[0] = minX - 10.0f;
        BOUNDS[1] = maxX + 10.0f;
        BOUNDS[2] = minY - 8.0f;
        BOUNDS[3] = maxY + 8.0f;
    }

    private final @Nullable HeroSkill focus;
    private int left;
    private int top;
    private int width0;
    private int height0;
    private long openedAt;
    private boolean placed;
    private float zoom = 1.0f;
    private float targetZoom = 1.0f;
    private float camX;
    private float camY;
    /** Beim Zoomen bleibt dieser Punkt des Baums unter der Maus (Baum, Fenster). */
    private float anchorTreeX;
    private float anchorTreeY;
    private float anchorX;
    private float anchorY;
    private boolean anchored;
    private long lastFrame;
    private boolean pressed;
    private boolean dragging;
    private double pressX;
    private double pressY;
    private final int count = HeroSkill.values().length;
    private final long[] spentAt = new long[this.count];
    private final long[] openAt = new long[this.count];
    private final long[] deniedAt = new long[this.count];
    private final int[] lastRank = new int[this.count];
    private final boolean[] lastOpen = new boolean[this.count];
    private boolean primed;
    private @Nullable HeroButton reset;
    private int resetW = 100;
    private int wholeW = 80;
    private @Nullable HeroSkill devHover;

    public TalentTreeScreen() {
        this(null);
    }

    /** Der Baum; {@code focus}: dieser Knoten steht beim Öffnen in der Mitte und zeigt sich mit Lichtringen (vom Plus im Charakterfenster). */
    public TalentTreeScreen(@Nullable HeroSkill focus) {
        super(Component.translatable("gui.kingdomsatwar.tree.title"));
        this.focus = focus;
    }

    @Override
    protected void init() {
        this.width0 = Mth.clamp(this.width - 14, 300, 820);
        this.height0 = Mth.clamp(this.height - 10, 210, 470);
        this.left = (this.width - this.width0) / 2;
        this.top = (this.height - this.height0) / 2;
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
            this.lastFrame = this.openedAt;
        }
        if (!this.placed) {
            this.placed = true;
            if (this.focus != null) {
                float[] at = POS.get(this.focus);
                this.zoom = Mth.clamp(Math.max(this.fitZoom(), 1.0f), 0.3f, 1.3f);
                this.camX = at[0] * 0.75f;
                this.camY = at[1] * 0.75f;
            } else {
                this.startView();
            }
            this.targetZoom = this.zoom;
        } else {
            this.clampCamera();
        }
        int by = this.top + this.height0 - 29;
        this.addRenderableWidget(HeroButton.text(this.left + 12, by, 100, Component.translatable("gui.kingdomsatwar.tree.back"),
                button -> this.minecraft.gui.setScreen(new CharacterScreen())));
        Component resetLabel = Component.translatable("gui.kingdomsatwar.character.reset");
        int rw = Math.max(100, this.font.width(resetLabel) + 16);
        this.resetW = rw;
        this.reset = this.addRenderableWidget(HeroButton.text(this.left + this.width0 - 12 - rw, by, rw, resetLabel,
                button -> ClientPacketDistributor.sendToServer(new HeroTalentPayload(HeroTalentPayload.RESET_ALL))));
        Component whole = Component.translatable("gui.kingdomsatwar.tree.whole");
        this.wholeW = Math.max(80, this.font.width(whole) + 16);
        this.addRenderableWidget(HeroButton.text(this.left + this.width0 - 12 - rw - 6 - this.wholeW, by, this.wholeW, whole, button -> {
            float[] bounds = this.bounds();
            this.targetZoom = this.fitZoom();
            this.anchored = false;
            this.camX = (bounds[0] + bounds[1]) / 2.0f;
            this.camY = (bounds[2] + bounds[3]) / 2.0f;
        }));
        this.updateButtons();
        this.track();
    }

    // ------------------------------------------------------------------------------------------------ Ansicht

    private int viewX0() {
        return this.left + 9;
    }

    private int viewX1() {
        return this.left + this.width0 - 9;
    }

    private int viewY0() {
        return this.top + HEADER;
    }

    private int viewY1() {
        return this.top + this.height0 - FOOTER;
    }

    private float viewCX() {
        return (this.viewX0() + this.viewX1()) / 2.0f;
    }

    private float viewCY() {
        return (this.viewY0() + this.viewY1()) / 2.0f;
    }

    /** Der Zoom, bei dem der ganze (sichtbare) Baum ins Fenster passt. */
    private float fitZoom() {
        float[] bounds = this.bounds();
        float w = this.viewX1() - this.viewX0() - 10.0f;
        float h = this.viewY1() - this.viewY0() - 8.0f;
        return Mth.clamp(Math.min(w / (bounds[1] - bounds[0]), h / (bounds[3] - bounds[2])), 0.3f, 1.2f);
    }

    /**
     * Der Umriss dessen, was zu sehen ist (links, rechts, oben, unten): die Mitte mit den Gabelungen, die Knoten, die man sieht, und die
     * Namen der Äste dahinter – das Verborgene zählt nicht mit.
     */
    private float[] bounds() {
        Player player = this.minecraft == null ? null : this.minecraft.player;
        if (player == null) {
            return BOUNDS;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        float minX = -HUB_R - 40.0f;
        float maxX = HUB_R + 40.0f;
        float minY = -HUB_R - 30.0f;
        float maxY = HUB_R + 30.0f;
        for (HeroSkill skill : HeroSkill.values()) {
            if (hero.revealed(skill)) {
                float[] p = POS.get(skill);
                minX = Math.min(minX, p[0] - HALF);
                maxX = Math.max(maxX, p[0] + HALF);
                minY = Math.min(minY, p[1] - HALF);
                maxY = Math.max(maxY, p[1] + HALF + 9.0f);
            }
        }
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            float[] l = labelAt(hero, branch);
            minX = Math.min(minX, l[2] == 0.0f ? l[0] - 40.0f : l[2] < 0 ? l[0] - 70.0f : l[0]);
            maxX = Math.max(maxX, l[2] == 0.0f ? l[0] + 40.0f : l[2] > 0 ? l[0] + 70.0f : l[0]);
            minY = Math.min(minY, l[1] - 6.0f);
            maxY = Math.max(maxY, l[1] + 10.0f);
        }
        return new float[] {minX - 10.0f, maxX + 10.0f, minY - 8.0f, maxY + 8.0f};
    }

    /** Die tiefste Stufe eines Asts, die er schon sieht (mindestens 1: der Anfang ist immer zu sehen). */
    private static int deepest(HeroLevel.Hero hero, HeroSkill.Branch branch) {
        int deepest = 1;
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.branch() == branch && hero.revealed(skill)) {
                deepest = Math.max(deepest, skill.depth());
            }
        }
        return deepest;
    }

    /**
     * Wo der Name eines Asts steht, so weit man ihn sieht: hinter seinem äußersten sichtbaren Knoten (x, y, Richtung des Texts) – und
     * liegt dahinter noch Verborgenes, ein Stück weiter draußen, damit der Ansatz des Asts frei bleibt.
     */
    private static float[] labelAt(HeroLevel.Hero hero, HeroSkill.Branch branch) {
        boolean more = false;
        for (HeroSkill skill : HeroSkill.values()) {
            more |= skill.branch() == branch && !hero.revealed(skill);
        }
        return labelAt(branch, deepest(hero, branch), more ? 10.0f : 0.0f);
    }

    /** Wo der Name eines Asts steht, wenn man ihn bis zur Stufe {@code depth} sieht ({@code extra}: so viel weiter draußen). */
    private static float[] labelAt(HeroSkill.Branch branch, int depth, float extra) {
        HeroSkill.Arm arm = branch.arm();
        boolean vertical = arm.dx() == 0;
        float step = vertical ? STEP_V : STEP_H;
        float across = ACROSS.get(branch);
        float outer = START + (depth - 1) * step + extra;
        if (vertical) {
            return new float[] {across, arm.dy() < 0 ? -outer - HALF - 11.0f : outer + HALF + 19.0f, 0.0f};
        }
        return new float[] {arm.dx() * (outer + HALF + 8.0f), across - 4.0f, arm.dx()};
    }

    /** Zum Anfang: die Mitte, groß genug, dass die Gabelungen und die Anfänge aller Äste zu sehen sind. */
    private void startView() {
        float w = this.viewX1() - this.viewX0();
        float h = this.viewY1() - this.viewY0();
        this.zoom = Mth.clamp(Math.min(w / ((START + HALF + 20.0f) * 2.0f), h / ((START + HALF + 20.0f) * 2.0f)), this.fitZoom(), 1.15f);
        this.targetZoom = this.zoom;
        this.camX = 0.0f;
        this.camY = 0.0f;
    }

    private float minZoom() {
        return Math.min(this.fitZoom() * 0.9f, 1.0f);
    }

    private void clampCamera() {
        float[] bounds = this.bounds();
        this.camX = Mth.clamp(this.camX, bounds[0], bounds[1]);
        this.camY = Mth.clamp(this.camY, bounds[2], bounds[3]);
    }

    private float treeX(double screenX) {
        return this.camX + (float) (screenX - this.viewCX()) / this.zoom;
    }

    private float treeY(double screenY) {
        return this.camY + (float) (screenY - this.viewCY()) / this.zoom;
    }

    private boolean inView(double x, double y) {
        return x >= this.viewX0() && x < this.viewX1() && y >= this.viewY0() && y < this.viewY1();
    }

    /** Nur für Vorführungen: die Ansicht – Zoom und die Stelle des Baums in der Mitte. */
    public void devView(float zoom, float x, float y) {
        this.zoom = zoom;
        this.targetZoom = zoom;
        this.anchored = false;
        this.camX = x;
        this.camY = y;
    }

    /** Nur für Vorführungen: der ganze (sichtbare) Baum. */
    public void devWhole() {
        float[] bounds = this.bounds();
        this.devView(this.fitZoom(), (bounds[0] + bounds[1]) / 2.0f, (bounds[2] + bounds[3]) / 2.0f);
    }

    /** Nur für Vorführungen: die Lage eines Knotens im Baum. */
    public static float[] devPos(HeroSkill skill) {
        return POS.get(skill).clone();
    }

    /** Nur für Vorführungen: der Hinweis dieses Knotens, als stünde die Maus darauf (null: wieder die Maus). */
    public void devHover(@Nullable HeroSkill skill) {
        this.devHover = skill;
    }

    // ------------------------------------------------------------------------------------------------ Zustand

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
        int cost = HeroLevel.resetCost(hero);
        int spent = hero.spent();
        boolean affordable = player.hasInfiniteMaterials() || Coins.canAfford(player, cost);
        this.reset.active = spent > 0 && affordable;
        this.reset.setTooltip(Tooltip.create(spent == 0 ? Component.translatable("gui.kingdomsatwar.character.reset.none")
                : Component.translatable("gui.kingdomsatwar.tree.reset", Coins.format(cost)).withStyle(affordable ? ChatFormatting.WHITE
                        : ChatFormatting.RED)));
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

    /** Wie weit der Baum beim Öffnen gewachsen ist – für die Stufe {@code level} (0 die Mitte, 1 die Gabelungen, 2–8 die Knoten). */
    private float grown(int level) {
        return HeroGui.easeOutCubic(HeroGui.span(this.age(), 0.05f + level * 0.1f, 0.32f + level * 0.1f));
    }

    // ------------------------------------------------------------------------------------------------ Zeichnen

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, this.left, this.top, this.width0, this.height0);
        g.fillGradient(this.left + 10, this.top + 10, this.left + this.width0 - 10, this.top + 52, 0x1AE2B24A, 0x00E2B24A);
        // das Feld des Baums: ein Nachthimmel mit Sternen
        int x0 = this.viewX0();
        int y0 = this.viewY0();
        int x1 = this.viewX1();
        int y1 = this.viewY1();
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF07060B);
        g.fillGradient(x0, y0, x1, y1, 0xFF120E22, 0xFF0B0914);
        g.enableScissor(x0, y0, x1, y1);
        float time = HeroGui.seconds();
        int w = x1 - x0;
        int h = y1 - y0;
        for (int i = 0; i < 110; i++) {
            float sx = x0 + (i * 137.31f % w);
            float sy = y0 + (i * 71.77f % h);
            float k = 0.22f + 0.22f * Mth.sin(time * (0.5f + i % 5 * 0.3f) + i);
            int c = i % 7 == 0 ? 0xFFD8C8 : i % 5 == 0 ? 0xC8D8FF : 0xD8D0F0;
            g.fill(Math.round(sx), Math.round(sy), Math.round(sx) + 1, Math.round(sy) + 1, ARGB.color(Math.round(255 * k), c));
        }
        g.disableScissor();
        UiMotion.end(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            this.animate();
            Player player = this.minecraft.player;
            if (player != null) {
                HeroLevel.Hero hero = HeroLevel.of(player);
                this.drawHeader(g, hero, mouseX, mouseY);
                this.drawTree(g, hero, mouseX, mouseY);
                this.drawFooterHint(g);
            }
            super.extractRenderState(g, mouseX, mouseY, a);
        } finally {
            UiMotion.end(g);
        }
    }

    /** Weiches Zoomen: der Zoom läuft dem Ziel nach, der Punkt unter der Maus bleibt stehen. */
    private void animate() {
        long now = Util.getMillis();
        float dt = Math.min(0.1f, (now - this.lastFrame) / 1000.0f);
        this.lastFrame = now;
        if (Math.abs(this.targetZoom - this.zoom) > 1.0e-4f) {
            this.zoom += (this.targetZoom - this.zoom) * Math.min(1.0f, dt * 14.0f);
            if (Math.abs(this.targetZoom - this.zoom) < 1.0e-3f) {
                this.zoom = this.targetZoom;
            }
            if (this.anchored) {
                this.camX = this.anchorTreeX - (this.anchorX - this.viewCX()) / this.zoom;
                this.camY = this.anchorTreeY - (this.anchorY - this.viewCY()) / this.zoom;
            }
            this.clampCamera();
        }
    }

    /**
     * Kopf: „Talentbaum“ und wie er wächst; rechts die freien Punkte (ein Stern pulsiert, solange welche frei sind) und darunter klein
     * die Heldenstufe und wie viele Punkte verteilt sind.
     */
    private void drawHeader(GuiGraphicsExtractor g, HeroLevel.Hero hero, int mouseX, int mouseY) {
        int x = this.left + 16;
        int y = this.top + 11;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1.35f, 1.35f);
        Component title = Component.translatable("gui.kingdomsatwar.tree.title");
        g.text(this.font, title, 1, 1, HeroGui.SHADOW, false);
        g.text(this.font, title, 0, 0, 0xFFFFE7A0, false);
        g.pose().popMatrix();
        int right = this.left + this.width0 - 18;
        int unspent = hero.unspent();
        Component points = unspent > 0 ? Component.translatable("gui.kingdomsatwar.character.points", unspent)
                : Component.translatable("gui.kingdomsatwar.character.points.none");
        Component spent = Component.translatable("gui.kingdomsatwar.tree.level_spent", hero.level(), hero.spent(), hero.earned());
        int widest = Math.max(this.font.width(points) + 11, Math.round(this.font.width(spent) * 0.75f));
        // die Zeile darunter: so klein, dass sie vor den Punkten endet
        Component subtitle = Component.translatable("gui.kingdomsatwar.tree.subtitle");
        float room = right - widest - 14 - x;
        float scale = Mth.clamp(room / Math.max(1, this.font.width(subtitle)), 0.55f, 0.9f);
        g.pose().pushMatrix();
        g.pose().translate(x, y + 16);
        g.pose().scale(scale, scale);
        g.text(this.font, subtitle, 1, 1, HeroGui.SHADOW, false);
        g.text(this.font, subtitle, 0, 0, HeroGui.MUTED, false);
        g.pose().popMatrix();
        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 4.5f);
        int px = right - this.font.width(points) - 11;
        HeroGui.text(g, this.font, points, px, y, unspent > 0 ? HeroGui.GOOD : HeroGui.MUTED);
        if (unspent > 0) {
            HeroGui.light(g, HeroGui.GLOW, right - 3.5f, y + 3.5f, 18.0f, 0.0f, HeroGui.GOLD, 0.25f + 0.35f * pulse);
            g.text(this.font, "★", right - 7, y, ARGB.color(Math.round(170 + 85 * pulse), 0xFFE7A0), false);
        }
        g.pose().pushMatrix();
        g.pose().translate(right + 2, y + 13);
        g.pose().scale(0.75f, 0.75f);
        g.text(this.font, spent, -this.font.width(spent), 0, HeroGui.MUTED, false);
        g.pose().popMatrix();
        if (mouseX >= right - widest && mouseX < right + 2 && mouseY >= y - 1 && mouseY < y + 20) {
            g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable("gui.kingdomsatwar.character.spent", hero.spent(),
                    hero.earned()).withStyle(ChatFormatting.GOLD), Component.translatable("gui.kingdomsatwar.character.points.hint", HeroLevel.MAX_LEVEL,
                    HeroLevel.pointsFor(HeroLevel.MAX_LEVEL)).withStyle(ChatFormatting.GRAY), Component.translatable("gui.kingdomsatwar.tree.capacity",
                    HeroSkill.capacity()).withStyle(ChatFormatting.DARK_AQUA))), mouseX, mouseY);
        }
    }

    /** Unten zwischen den Knöpfen: wie es geht. */
    private void drawFooterHint(GuiGraphicsExtractor g) {
        int hx = this.left + 12 + 100 + 8;
        int hw = this.width0 - (12 + 100 + 8) - (12 + this.resetW + 6 + this.wholeW + 8);
        if (hw < 60) {
            return;
        }
        // passt der ganze Hinweis nicht in zwei Zeilen (große GUI), fallen hintere Teile weg statt mitten im Satz abzubrechen
        String[] parts = Component.translatable("gui.kingdomsatwar.tree.hint").getString().split(" · ");
        List<FormattedCharSequence> hint = List.of();
        for (int n = parts.length; n >= 1; n--) {
            hint = this.font.split(Component.literal(String.join(" · ", Arrays.copyOf(parts, n))), Math.round(hw / 0.75f));
            if (hint.size() <= 2) {
                break;
            }
        }
        int hy = this.top + this.height0 - 28 + (hint.size() > 1 ? 0 : 5);
        for (int k = 0; k < Math.min(2, hint.size()); k++) {
            g.pose().pushMatrix();
            g.pose().translate(hx + hw / 2.0f, hy + k * 10);
            g.pose().scale(0.75f, 0.75f);
            g.text(this.font, hint.get(k), -this.font.width(hint.get(k)) / 2, 0, HeroGui.MUTED, false);
            g.pose().popMatrix();
        }
    }

    /** Der Baum im Feld: Nebel, Kreis, Windrose, Wege, Äste, Knoten, Namen – verschoben und gezoomt. */
    private void drawTree(GuiGraphicsExtractor g, HeroLevel.Hero hero, int mouseX, int mouseY) {
        boolean overView = this.inView(mouseX, mouseY);
        float mx = this.treeX(mouseX);
        float my = this.treeY(mouseY);
        HeroSkill hovered = null;
        if (this.devHover != null) {
            hovered = this.devHover;
        } else if (overView && !this.dragging) {
            hovered = this.nodeAt(hero, mx, my);
        }
        g.enableScissor(this.viewX0(), this.viewY0(), this.viewX1(), this.viewY1());
        g.pose().pushMatrix();
        g.pose().translate(this.viewCX(), this.viewCY());
        g.pose().scale(this.zoom, this.zoom);
        g.pose().translate(-this.camX, -this.camY);
        float time = HeroGui.seconds();
        // hinter jedem Weg ein Nebel in seiner Farbe (er wächst mit dem, was man von ihm sieht), hinter jedem Ast ein Hauch der seinen
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            float k = this.grown(1);
            boolean used = hero.points(arm) > 0;
            int reach = 1;
            for (HeroSkill.Branch branch : arm.branches()) {
                reach = Math.max(reach, deepest(hero, branch));
            }
            float step = arm.dx() == 0 ? STEP_V : STEP_H;
            float along = START + (reach - 1) * step * 0.5f;
            HeroGui.light(g, HeroGui.GLOW, arm.dx() * along, arm.dy() * along, 330.0f + (reach - 1) * 70.0f, 0.0f, arm.color(),
                    (used ? 0.16f : 0.1f) * k);
        }
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            // in der Mitte dessen, was man vom Ast sieht
            HeroSkill.Arm arm = branch.arm();
            int deepest = deepest(hero, branch);
            float step = arm.dx() == 0 ? STEP_V : STEP_H;
            float along = START + (deepest - 1) * step * 0.5f;
            float across = ACROSS.get(branch);
            float bx = arm.dx() * along + (arm.dx() == 0 ? across : 0.0f);
            float by = arm.dy() * along + (arm.dx() == 0 ? 0.0f : across);
            HeroGui.light(g, HeroGui.GLOW, bx, by, 120.0f + (deepest - 1) * 34.0f, 0.0f, branch.color(),
                    (hero.points(branch) > 0 ? 0.14f : 0.05f) * this.grown(3));
        }
        // der Kreis durch die Gabelungen und ein zweiter, weiter draußen (wie auf einem Astrolabium)
        this.orbit(g, HUB_R, 0x60C89A3C, this.grown(1), time * 0.05f);
        this.orbit(g, START + STEP_V * 0.5f, 0x22C89A3C, this.grown(2), -time * 0.03f);
        // aus der Mitte zu den Gabelungen
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            float[] h = HUB_POS.get(arm);
            float grow = this.grown(1);
            boolean used = hero.points(arm) > 0;
            float sx = arm.dx() * 30.0f;
            float sy = arm.dy() * 30.0f;
            float ex = Mth.lerp(grow, sx, h[0]);
            float ey = Mth.lerp(grow, sy, h[1]);
            segment(g, sx, sy, ex, ey, 7.0f, 0xFF0B0910);
            segment(g, sx, sy, ex, ey, 5.0f, ARGB.srgbLerp(0.55f, arm.color(), 0xFF2A2030));
            segment(g, sx, sy, ex, ey, 2.0f, used ? ARGB.srgbLerp(0.3f, arm.color(), 0xFFFFF0C0) : ARGB.srgbLerp(0.4f, arm.color(), 0xFF3A3050));
        }
        // von den Gabelungen zu den Anfängen der Äste
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            HeroSkill.Arm arm = branch.arm();
            float[] h = HUB_POS.get(arm);
            float[] p = POS.get(this.start(branch));
            float[] a = {h[0] + arm.dx() * 15.0f, h[1] + arm.dy() * 15.0f};
            float[] b = this.inner(arm, p);
            boolean used = hero.points(branch) > 0;
            float grow = this.grown(2);
            int dx = arm.dx();
            int dy = arm.dy();
            if (used) {
                curve(g, a[0], a[1], b[0], b[1], dx, dy, 9.0f, ARGB.color(40, branch.color()), 0.0f, grow);
            }
            curve(g, a[0], a[1], b[0], b[1], dx, dy, 5.5f, 0xFF0B0910, 0.0f, grow);
            curve(g, a[0], a[1], b[0], b[1], dx, dy, 3.5f, 0xFF2A2438, 0.0f, grow);
            curve(g, a[0], a[1], b[0], b[1], dx, dy, 2.0f, used ? ARGB.srgbLerp(0.15f, branch.color(), 0xFFFFFFFF)
                    : ARGB.srgbLerp(0.55f, branch.color(), 0xFF15121F), 0.0f, grow);
        }
        // die Äste zwischen den Knoten
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.parent() != null) {
                this.drawLink(g, hero, skill);
            }
        }
        // die Knoten
        for (HeroSkill skill : HeroSkill.values()) {
            this.drawNode(g, hero, skill, skill == hovered);
        }
        // die Gabelungen, die Windrose mit dem Abzeichen, die Namen der Äste
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            this.drawHub(g, hero, arm);
        }
        this.drawCenter(g, hero);
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            this.drawBranchLabel(g, hero, branch);
        }
        g.pose().popMatrix();
        g.disableScissor();
        // Hinweise (in Fensterkoordinaten)
        if (hovered != null) {
            int tx = mouseX;
            int ty = mouseY;
            if (hovered == this.devHover) {
                // für die Bilder: der Hinweis rechts neben dem Knoten, oben mit ihm bündig (das Fenster setzt ihn 12 nach rechts und oben)
                float[] p = POS.get(hovered);
                float half = NODE * 0.5f * this.zoom;
                tx = Math.round(this.viewCX() + (p[0] - this.camX) * this.zoom + half);
                ty = Math.round(this.viewCY() + (p[1] - this.camY) * this.zoom - half) + 12;
            }
            g.setTooltipForNextFrame(this.font, this.lines(this.tooltip(hero, hovered)), tx, ty);
        } else if (overView && !this.dragging) {
            this.otherTooltips(g, hero, mx, my, mouseX, mouseY);
        }
    }

    /** Der Anfang eines Asts (der Knoten ohne Vorgänger). */
    private HeroSkill start(HeroSkill.Branch branch) {
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.branch() == branch && skill.parent() == null) {
                return skill;
            }
        }
        throw new IllegalStateException(branch.name());
    }

    /** Die Kante eines Knotens, die zur Mitte zeigt (unter seiner Zahl, wenn die Zahl zur Mitte hin steht). */
    private float[] inner(HeroSkill.Arm arm, float[] p) {
        float d = HALF - 1.0f + (arm.dy() < 0 ? 9.0f : 0.0f);
        return new float[] {p[0] - arm.dx() * d, p[1] - arm.dy() * d};
    }

    /** Die Kante eines Knotens, die nach außen zeigt (unter seiner Zahl, wenn die Zahl nach außen hin steht). */
    private float[] outer(HeroSkill.Arm arm, float[] p) {
        float d = HALF - 1.0f + (arm.dy() > 0 ? 9.0f : 0.0f);
        return new float[] {p[0] + arm.dx() * d, p[1] + arm.dy() * d};
    }

    /** Der Knoten an dieser Stelle des Baums – nur einer, den er sieht (verborgene lassen sich weder zeigen noch anklicken). */
    private @Nullable HeroSkill nodeAt(HeroLevel.Hero hero, float x, float y) {
        for (HeroSkill skill : HeroSkill.values()) {
            if (!hero.revealed(skill)) {
                continue;
            }
            float[] p = POS.get(skill);
            if (Math.abs(x - p[0]) <= HALF && Math.abs(y - p[1]) <= HALF) {
                return skill;
            }
        }
        return null;
    }

    /** Ein Kreis aus Strichen um die Mitte, langsam drehend. */
    private void orbit(GuiGraphicsExtractor g, float r, int color, float k, float turn) {
        if (k <= 0.01f) {
            return;
        }
        int dashes = Math.round(r * 0.55f);
        int c = ARGB.color(Math.round(ARGB.alpha(color) * k), color);
        for (int i = 0; i < dashes; i++) {
            float a0 = turn + i * Mth.TWO_PI / dashes;
            float a1 = a0 + Mth.TWO_PI / dashes * 0.55f;
            segment(g, Mth.cos(a0) * r, Mth.sin(a0) * r, Mth.cos(a1) * r, Mth.sin(a1) * r, 1.2f, c);
        }
    }

    /** Die Mitte: die Windrose und darin das Abzeichen des Helden mit seiner Stufe, ein langsam drehender Strahlenkranz dahinter. */
    private void drawCenter(GuiGraphicsExtractor g, HeroLevel.Hero hero) {
        float k = HeroGui.easeOutBack(HeroGui.span(this.age(), 0.0f, 0.4f));
        if (k <= 0.01f) {
            return;
        }
        float time = HeroGui.seconds();
        HeroGui.light(g, HeroGui.GLOW, 0.0f, 0.0f, 150.0f * k, 0.0f, 0xFFFFE0A0, 0.35f);
        HeroGui.light(g, HeroGui.RAYS, 0.0f, 0.0f, 170.0f * k, time * 0.12f, 0xFFF2C14E, 0.25f);
        g.pose().pushMatrix();
        g.pose().scale(k, k);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, ROSE, -48, -48, 96, 96);
        g.pose().popMatrix();
        HeroGui.emblem(g, this.font, hero.level(), 0.0f, 0.0f, 0.74f * k, Math.min(1.0f, k), 1.0f, false);
    }

    /** Eine Gabelung: ein Medaillon mit dem Bild des Wegs, daneben sein Name; es pulsiert, solange einer seiner Knoten einen Punkt nimmt. */
    private void drawHub(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill.Arm arm) {
        float[] h = HUB_POS.get(arm);
        float k = HeroGui.easeOutBack(HeroGui.span(this.age(), 0.25f, 0.55f));
        if (k <= 0.01f) {
            return;
        }
        boolean spendable = false;
        if (hero.unspent() > 0) {
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch().arm() == arm && HeroLevel.blocked(hero, skill) == null) {
                    spendable = true;
                    break;
                }
            }
        }
        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 3.0f + arm.ordinal());
        HeroGui.light(g, HeroGui.GLOW, h[0], h[1], 58.0f, 0.0f, arm.color(), (0.35f + (spendable ? 0.15f * pulse : 0.0f)) * k);
        g.pose().pushMatrix();
        g.pose().translate(h[0], h[1]);
        g.pose().scale(k, k);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HUB, -17, -17, 34, 34);
        g.item(arm.icon(), -8, -8);
        g.pose().popMatrix();
        // der Name: neben den senkrechten Wegen rechts, über den waagerechten
        MutableComponent name = Component.translatable(arm.translationKey());
        if (arm.dx() == 0) {
            float tx = h[0] + 21.0f;
            float ty = h[1] - 4.0f;
            HeroGui.shade(g, tx + this.font.width(name) * 0.45f, ty + 3.5f, this.font.width(name) * 0.9f + 14.0f, 14.0f, 0.55f * k);
            g.pose().pushMatrix();
            g.pose().translate(tx, ty);
            g.pose().scale(0.85f, 0.85f);
            g.text(this.font, name, 1, 1, HeroGui.SHADOW, false);
            g.text(this.font, name, 0, 0, ARGB.color(Math.round(255 * k), ARGB.srgbLerp(0.25f, arm.color(), 0xFFFFF0D0)), false);
            g.pose().popMatrix();
        } else {
            HeroGui.shade(g, h[0], h[1] - 23.5f, this.font.width(name) * 0.9f + 14.0f, 14.0f, 0.55f * k);
            HeroGui.centered(g, this.font, name, h[0], h[1] - 27.0f, ARGB.color(Math.round(255 * k), ARGB.srgbLerp(0.25f, arm.color(), 0xFFFFF0D0)), 0.85f);
        }
    }

    /**
     * Hinter dem äußersten Knoten eines Asts, den er schon sieht, sein Name (auf einem weichen Schatten, damit er vor dem Nebel lesbar
     * bleibt) – zeigt sich ein neuer Knoten, rückt der Name mit hinaus.
     */
    private void drawBranchLabel(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill.Branch branch) {
        float k = this.grown(4);
        if (k < 0.3f) {
            return;
        }
        float[] l = labelAt(hero, branch);
        Component name = Component.translatable(branch.translationKey());
        int color = ARGB.color(Math.round(255 * k), hero.points(branch) > 0 ? branch.color() : ARGB.srgbLerp(0.45f, branch.color(), HeroGui.MUTED));
        float w = this.font.width(name) * 0.8f;
        if (l[2] == 0.0f) {
            HeroGui.shade(g, l[0], l[1] + 3.5f, w + 16.0f, 14.0f, 0.5f * k);
            HeroGui.centered(g, this.font, name, l[0], l[1], color, 0.8f);
        } else {
            float x = l[2] > 0 ? l[0] : l[0] - w;
            HeroGui.shade(g, x + w / 2.0f, l[1] + 3.5f, w + 16.0f, 14.0f, 0.5f * k);
            g.pose().pushMatrix();
            g.pose().translate(x, l[1]);
            g.pose().scale(0.8f, 0.8f);
            g.text(this.font, name, 1, 1, ARGB.color(ARGB.alpha(color), HeroGui.SHADOW), false);
            g.text(this.font, name, 0, 0, color, false);
            g.pose().popMatrix();
        }
    }

    /** Die Hinweise zu Mitte, Gabelungen und Namen der Äste. */
    private void otherTooltips(GuiGraphicsExtractor g, HeroLevel.Hero hero, float mx, float my, int mouseX, int mouseY) {
        if (mx * mx + my * my <= 24.0f * 24.0f) {
            g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable("gui.kingdomsatwar.character.level.tip", hero.level(),
                    HeroLevel.MAX_LEVEL).withStyle(ChatFormatting.GOLD), Component.translatable("gui.kingdomsatwar.character.spent", hero.spent(),
                    hero.earned()).withStyle(ChatFormatting.YELLOW), Component.translatable("gui.kingdomsatwar.tree.root").withStyle(ChatFormatting.GRAY))),
                    mouseX, mouseY);
            return;
        }
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            float[] h = HUB_POS.get(arm);
            if (Math.abs(mx - h[0]) <= 18.0f && Math.abs(my - h[1]) <= 18.0f) {
                g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable(arm.translationKey()).withColor(arm.color() & 0xFFFFFF)
                        .withStyle(ChatFormatting.BOLD), Component.translatable(arm.translationKey() + ".desc").withStyle(ChatFormatting.GRAY),
                        Component.translatable("gui.kingdomsatwar.tree.arm_points", hero.points(arm)).withStyle(ChatFormatting.YELLOW))),
                        mouseX, mouseY);
                return;
            }
        }
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            float[] l = labelAt(hero, branch);
            float w = this.font.width(Component.translatable(branch.translationKey())) * 0.8f;
            float x0 = l[2] == 0.0f ? l[0] - w / 2.0f : l[2] > 0 ? l[0] : l[0] - w;
            if (mx >= x0 - 2.0f && mx <= x0 + w + 2.0f && my >= l[1] - 3.0f && my <= l[1] + 9.0f) {
                g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable(branch.translationKey())
                        .withColor(branch.color() & 0xFFFFFF).withStyle(ChatFormatting.BOLD), Component.translatable(branch.translationKey() + ".desc")
                        .withStyle(ChatFormatting.GRAY), Component.translatable("gui.kingdomsatwar.tree.branch_points", hero.points(branch))
                        .withStyle(ChatFormatting.YELLOW))), mouseX, mouseY);
                return;
            }
        }
    }

    /**
     * Der Ast von einem Knoten zu seinem Nachfolger: eine dunkle Rinne, die sich mit den Punkten des Vorgängers füllt; ist der
     * Nachfolger offen, leuchtet sie, und ein Funke wandert hinüber. Öffnet er sich gerade, läuft ein heller Schein den Ast entlang.
     */
    private void drawLink(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill child) {
        HeroSkill parent = child.parent();
        if (parent == null || !hero.revealed(parent)) {
            return;
        }
        float grow = this.grown(child.depth() + 1);
        if (grow <= 0.01f) {
            return;
        }
        HeroSkill.Arm arm = child.branch().arm();
        int dx = arm.dx();
        int dy = arm.dy();
        float[] a = this.outer(arm, POS.get(parent));
        float[] b = this.inner(arm, POS.get(child));
        float width = child.depth() == 2 ? 3.5f : 3.0f;
        if (!hero.revealed(child)) {
            // verborgen: nur ein Ansatz in der Farbe des Asts, der sich im Dunkel verliert – was dahinter liegt, zeigt sich, wenn der
            // Knoten davor genug Punkte hat
            int stub = ARGB.srgbLerp(0.4f, child.color(), 0xFF2A2438);
            for (int k = 0; k < 5; k++) {
                float fade = (1.0f - k / 5.0f) * grow;
                float t0 = 0.06f * k * grow;
                float t1 = 0.06f * (k + 1) * grow;
                curve(g, a[0], a[1], b[0], b[1], dx, dy, width + 2.0f, ARGB.color(Math.round(200 * fade), 0x0B0910), t0, t1);
                curve(g, a[0], a[1], b[0], b[1], dx, dy, width - 1.0f, ARGB.color(Math.round(230 * fade), stub), t0, t1);
            }
            return;
        }
        // eben erst sichtbar geworden: der Ast wächst hinüber
        long revealed = this.openAt[child.ordinal()];
        if (revealed > 0L) {
            grow = Math.min(grow, HeroGui.easeOutCubic(Mth.clamp((Util.getMillis() - revealed) / 600.0f, 0.0f, 1.0f)));
            if (grow <= 0.01f) {
                return;
            }
        }
        boolean open = hero.unlocked(child);
        int color = child.color();
        float progress = Mth.clamp(hero.rank(parent) / (float) Math.max(1, child.need()), 0.0f, 1.0f);
        if (open && hero.rank(parent) > 0) {
            curve(g, a[0], a[1], b[0], b[1], dx, dy, width + 6.0f, ARGB.color(46, color), 0.0f, grow);
        }
        curve(g, a[0], a[1], b[0], b[1], dx, dy, width + 2.0f, 0xFF0B0910, 0.0f, grow);
        curve(g, a[0], a[1], b[0], b[1], dx, dy, width, 0xFF2A2438, 0.0f, grow);
        int fill = open ? ARGB.srgbLerp(0.15f, color, 0xFFFFFFFF) : ARGB.srgbLerp(0.5f, color, 0xFF15121F);
        if (progress > 0.0f) {
            curve(g, a[0], a[1], b[0], b[1], dx, dy, width - 1.5f, fill, 0.0f, progress * grow);
        }
        if (open && grow >= 1.0f && hero.rank(parent) > 0) {
            float t = (HeroGui.seconds() * 0.5f + child.ordinal() * 0.37f) % 1.0f;
            float[] at = point(a[0], a[1], b[0], b[1], dx, dy, t);
            float k = Mth.sin(t * Mth.PI);
            HeroGui.light(g, HeroGui.GLOW, at[0], at[1], 12.0f, 0.0f, color, 0.9f * k);
            HeroGui.light(g, HeroGui.SPARKLE, at[0], at[1], 7.0f, 0.0f, 0xFFFFFFFF, 0.75f * k);
        }
        long since = Util.getMillis() - this.openAt[child.ordinal()];
        if (this.openAt[child.ordinal()] > 0L && since < 900L) {
            float k = since / 900.0f;
            float[] at = point(a[0], a[1], b[0], b[1], dx, dy, HeroGui.easeOutCubic(k));
            HeroGui.light(g, HeroGui.GLOW, at[0], at[1], 26.0f, 0.0f, 0xFFFFFFFF, 1.0f - k);
        }
    }

    /** Ein Knoten: Fassung je nach Zustand, das Bild, das Schloss oder der Ring in der Farbe des Asts, darunter die Punkte. */
    private void drawNode(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill skill, boolean hovered) {
        if (!hero.revealed(skill)) {
            return;
        }
        int i = skill.ordinal();
        float[] p = POS.get(skill);
        float cx = p[0];
        float cy = p[1];
        float appear = HeroGui.easeOutBack(HeroGui.span(this.age(), 0.3f + skill.depth() * 0.1f, 0.6f + skill.depth() * 0.1f));
        if (this.openAt[i] > 0L) {
            // eben erst sichtbar geworden: er tritt aus dem Licht hervor, wenn der Ast bei ihm ankommt
            appear = Math.min(appear, HeroGui.easeOutBack(Mth.clamp((Util.getMillis() - this.openAt[i] - 380L) / 420.0f, 0.0f, 1.0f)));
        }
        if (appear <= 0.01f) {
            return;
        }
        int rank = hero.rank(skill);
        boolean open = hero.unlocked(skill);
        // versiegelt (seit 3.8.0): Der Knoten davor hat genug Punkte, aber die Heldenstufe reicht noch nicht
        boolean sealed = !open && hero.reached(skill);
        boolean full = rank >= skill.max();
        int color = skill.color();
        long now = Util.getMillis();
        float time = HeroGui.seconds();
        float pulse = 0.5f + 0.5f * Mth.sin(time * 3.0f + i);
        float hover = UiMotion.hover(Math.round(cx * 4.0f), Math.round(cy * 4.0f), NODE, NODE + i, hovered);
        float denied = this.deniedAt[i] > 0L ? 1.0f - Mth.clamp((now - this.deniedAt[i]) / 450.0f, 0.0f, 1.0f) : 0.0f;
        float shake = denied > 0.0f ? Mth.sin(now / 16.0f) * 2.5f * denied : 0.0f;
        boolean canSpend = HeroLevel.blocked(hero, skill) == null;
        // der Anfang eines Asts ist etwas größer
        float size = skill.parent() == null ? 1.12f : 1.0f;
        if (full) {
            HeroGui.light(g, HeroGui.RAYS, cx, cy, 60.0f * appear, time * 0.4f + i, HeroGui.GOLD, 0.22f);
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 52.0f * appear, 0.0f, HeroGui.GOLD, 0.42f + 0.1f * pulse + 0.15f * hover);
        } else if (open && rank > 0) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 48.0f * appear, 0.0f, color, 0.34f + 0.12f * pulse + 0.2f * hover);
        } else if (canSpend) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 44.0f * appear, 0.0f, HeroGui.GOLD, 0.16f + 0.2f * pulse + 0.2f * hover);
        } else if (open) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 36.0f * appear, 0.0f, 0xFFB8B2CC, 0.08f + 0.15f * hover);
        } else if (sealed) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 36.0f * appear, 0.0f, 0xFFB8904A, 0.07f + 0.15f * hover);
        }
        if (skill == this.focus) {
            float since = (now - this.openedAt) / 1000.0f - 0.8f;
            if (since > 0.0f && since < 2.4f) {
                float k = (since % 0.8f) / 0.8f;
                HeroGui.light(g, HeroGui.RING, cx, cy, 30.0f + 34.0f * k, 0.0f, HeroGui.GOLD, (1.0f - k) * 0.9f);
            }
        }
        if (skill.grand() && (open || sealed)) {
            // die Großmeisterschaften (seit 3.8.0): ein langsam drehender Strahlenkranz in der Farbe des Asts
            HeroGui.light(g, HeroGui.RAYS, cx, cy, 54.0f * appear, time * 0.25f + i, color, open ? 0.2f : 0.08f);
        }
        String shape = skill.mastery() || skill.grand() ? "crest" : "round";
        String state = !open ? "locked" : full ? "full" : "open";
        g.pose().pushMatrix();
        g.pose().translate(cx + shake, cy);
        float scale = appear * size * (1.0f + 0.1f * hover);
        g.pose().scale(scale, scale);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, KingdomsAtWar.id("hero/tree/node_" + shape + "_" + state), -HALF, -HALF, NODE, NODE);
        if (open && rank > 0 && !full) {
            float k = 0.55f + 0.45f * rank / (float) skill.max();
            g.blitSprite(RenderPipelines.GUI_TEXTURED, KingdomsAtWar.id("hero/tree/ring_" + shape), -HALF, -HALF, NODE, NODE,
                    ARGB.color(Math.round(255 * k), color));
        }
        g.item(skill.icon(), -8, -8);
        if (!open) {
            disc(g, 9, 0xB8100C18);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, LOCK, 4, 3, 7, 9);
        } else if (rank == 0) {
            disc(g, 9, 0x48100C18);
        }
        g.pose().popMatrix();
        if (this.spentAt[i] > 0L) {
            float flash = 1.0f - Mth.clamp((now - this.spentAt[i]) / 650.0f, 0.0f, 1.0f);
            if (flash > 0.0f) {
                int c = full ? HeroGui.GOLD : color;
                HeroGui.light(g, HeroGui.GLOW, cx, cy, 64.0f, 0.0f, c, flash);
                HeroGui.light(g, HeroGui.RING, cx, cy, 28.0f + 30.0f * (1.0f - flash), 0.0f, 0xFFFFFFFF, flash * 0.8f);
                for (int k = 0; k < 6; k++) {
                    float ang = k * Mth.TWO_PI / 6.0f + i;
                    float r = 10.0f + 16.0f * (1.0f - flash);
                    HeroGui.light(g, HeroGui.SPARKLE, cx + Mth.cos(ang) * r, cy + Mth.sin(ang) * r, 8.0f, (1.0f - flash) * 3.0f, 0xFFFFF4D0, flash);
                }
            }
        }
        if (this.openAt[i] > 0L && now - this.openAt[i] >= 500L) {
            float opened = 1.0f - Mth.clamp((now - this.openAt[i] - 500L) / 900.0f, 0.0f, 1.0f);
            if (opened > 0.0f) {
                HeroGui.light(g, HeroGui.RING, cx, cy, 24.0f + 48.0f * (1.0f - opened), 0.0f, color, opened);
                HeroGui.light(g, HeroGui.GLOW, cx, cy, 54.0f, 0.0f, 0xFFFFFFFF, opened * 0.55f);
            }
        }
        if (appear > 0.6f) {
            if (sealed && rank == 0) {
                // versiegelt: darunter die Stufe, ab der er sich öffnet
                HeroGui.centered(g, this.font, Component.translatable("gui.kingdomsatwar.tree.from_level", skill.level()), cx + 0.5f,
                        cy + HALF * size + 2.0f, 0xFFC8A45E, 0.75f);
            } else {
                String text = rank + "/" + skill.max();
                int textColor = full ? HeroGui.GOLD : rank > 0 ? HeroGui.TEXT : open ? HeroGui.MUTED : 0xFF5A5468;
                HeroGui.centered(g, this.font, Component.literal(text), cx + 0.5f, cy + HALF * size + 2.0f, textColor, 0.75f);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ Linien

    /**
     * Ein Punkt auf dem geschwungenen Ast von (x0, y0) nach (x1, y1): an beiden Enden in Richtung des Wegs ({@code dx}, {@code dy}),
     * dazwischen ein weicher Bogen.
     */
    private static float[] point(float x0, float y0, float x1, float y1, int dx, int dy, float t) {
        float along = (x1 - x0) * dx + (y1 - y0) * dy;
        float ax = x0 + dx * along * 0.5f;
        float ay = y0 + dy * along * 0.5f;
        float bx = x1 - dx * along * 0.5f;
        float by = y1 - dy * along * 0.5f;
        float u = 1.0f - t;
        float x = u * u * u * x0 + 3.0f * u * u * t * ax + 3.0f * u * t * t * bx + t * t * t * x1;
        float y = u * u * u * y0 + 3.0f * u * u * t * ay + 3.0f * u * t * t * by + t * t * t * y1;
        return new float[] {x, y};
    }

    /** Den geschwungenen Ast zeichnen, {@code width} breit, von {@code from} bis {@code to} (Anteile seiner Länge). */
    private static void curve(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int dx, int dy, float width, int color, float from,
            float to) {
        if (to <= from || width <= 0.0f) {
            return;
        }
        int steps = 18;
        float[] lengths = new float[steps + 1];
        float[][] pts = new float[steps + 1][];
        float total = 0.0f;
        for (int s = 0; s <= steps; s++) {
            pts[s] = point(x0, y0, x1, y1, dx, dy, s / (float) steps);
            if (s > 0) {
                total += Mth.sqrt(sq(pts[s][0] - pts[s - 1][0]) + sq(pts[s][1] - pts[s - 1][1]));
            }
            lengths[s] = total;
        }
        float a = from * total;
        float b = to * total;
        for (int s = 1; s <= steps; s++) {
            float l0 = lengths[s - 1];
            float l1 = lengths[s];
            if (l1 <= a || l0 >= b || l1 <= l0) {
                continue;
            }
            float k0 = Math.max(0.0f, (a - l0) / (l1 - l0));
            float k1 = Math.min(1.0f, (b - l0) / (l1 - l0));
            segment(g, Mth.lerp(k0, pts[s - 1][0], pts[s][0]), Mth.lerp(k0, pts[s - 1][1], pts[s][1]), Mth.lerp(k1, pts[s - 1][0], pts[s][0]),
                    Mth.lerp(k1, pts[s - 1][1], pts[s][1]), width, color);
        }
    }

    /** Ein gerades Stück, {@code width} breit (ein gedrehtes Rechteck, ein wenig länger, damit keine Fugen bleiben). */
    private static void segment(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float width, int color) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float length = Mth.sqrt(dx * dx + dy * dy);
        if (length < 0.01f) {
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(x0, y0);
        g.pose().rotate((float) Math.atan2(dy, dx));
        g.pose().translate(-width * 0.25f, 0.0f);
        g.pose().scale(length + width * 0.5f, width / 2.0f);
        g.fill(0, -1, 1, 1, color);
        g.pose().popMatrix();
    }

    private static float sq(float v) {
        return v * v;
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
        MutableComponent where = Component.translatable(skill.branch().translationKey());
        if (skill.mastery()) {
            where.append(Component.literal(" · ")).append(Component.translatable("gui.kingdomsatwar.tree.mastery"));
        } else if (skill.grand()) {
            where.append(Component.literal(" · ")).append(Component.translatable("gui.kingdomsatwar.tree.grand"));
        } else if (skill.ability() != null) {
            where.append(Component.literal(" · ")).append(Component.translatable("gui.kingdomsatwar.tree.ability"));
        }
        lines.add(where.withColor(ARGB.srgbLerp(0.4f, skill.color(), HeroGui.MUTED) & 0xFFFFFF));
        HeroLevel.Talent talent = skill.talent();
        boolean base = talent != null && !skill.mastery() && !skill.grand();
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
        if (!hero.unlocked(skill)) {
            if (parent != null && !hero.reached(skill)) {
                lines.add(Component.translatable("gui.kingdomsatwar.tree.locked", skill.need(), Component.translatable(parent.translationKey()),
                        hero.rank(parent), skill.need()).withStyle(ChatFormatting.RED));
            } else {
                // versiegelt: erst ab einer Heldenstufe
                lines.add(Component.translatable("gui.kingdomsatwar.tree.sealed", skill.level(), hero.level()).withStyle(ChatFormatting.GOLD));
                lines.add(Component.translatable("gui.kingdomsatwar.character.goal.experience",
                        HeroGui.number(Math.max(0, HeroLevel.total(skill.level()) - hero.experience()))).withStyle(ChatFormatting.DARK_GRAY));
            }
            return lines;
        }
        // was dahinter liegt, bleibt verborgen: nur, ab wie vielen Punkten sich etwas zeigt (je Schwelle einmal)
        java.util.Set<Integer> needs = new java.util.TreeSet<>();
        for (HeroSkill child : skill.children()) {
            if (!hero.revealed(child)) {
                needs.add(child.need());
            }
        }
        for (int need : needs) {
            lines.add(Component.translatable("gui.kingdomsatwar.tree.opens_hidden", need, rank).withStyle(ChatFormatting.DARK_AQUA));
        }
        String blocked = HeroLevel.blocked(hero, skill);
        if (blocked == null) {
            lines.add(Component.translatable("gui.kingdomsatwar.character.talent.spend").withStyle(ChatFormatting.GOLD));
        } else if (blocked.equals("full")) {
            lines.add(Component.translatable("gui.kingdomsatwar.tree.full").withStyle(ChatFormatting.GOLD));
        } else {
            lines.add(Component.translatable("gui.kingdomsatwar.character.talent.no_points").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    /** Was die Punkte eines neuen Knotens bringen ("4,5 % Wuchtschlag"; eine Fähigkeit: wie lange sie ruht). */
    static MutableComponent effect(HeroSkill skill, int rank) {
        String key = skill.translationKey() + ".effect";
        io.github.sirschrolli.kingdomsatwar.hero.HeroAbility ability = skill.ability();
        if (ability != null) {
            return Component.translatable("gui.kingdomsatwar.tree.ability_effect", HeroGui.decimal(ability.cooldownTicks(rank) / 20.0));
        }
        return switch (skill) {
            // seit 3.8.0
            case FRENZY -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.FRENZY_SPEED * 100.0));
            case SWEEP -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.SWEEP_RATIO * 100.0));
            case HERO_MIGHT -> Component.translatable(key, HeroGui.decimal2(rank * HeroSkill.HERO_MIGHT_DAMAGE));
            case REACH -> Component.translatable(key, HeroGui.decimal2(rank * HeroSkill.REACH_RANGE));
            case DRAGONSLAYER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.DRAGONSLAYER_BONUS * 100.0));
            case BERSERKER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.BERSERKER_BONUS * 100.0));
            case FIREPROOF -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.FIREPROOF_BURN * 100.0));
            case BULWARK -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.BULWARK_RESIST * 100.0));
            case HERO_HEART -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.HERO_HEART_HEALTH / 2.0));
            case HERO_HIDE -> Component.translatable(key, HeroGui.decimal2(rank * HeroSkill.HERO_HIDE_TOUGHNESS));
            case IMMORTAL -> Component.translatable(key, HeroLevel.IMMORTAL_MINUTES - HeroSkill.IMMORTAL_STEP * Math.max(0, rank - 1));
            case LEAP -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.LEAP_JUMP / 0.42 * 100.0));
            case STALKER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.STALKER_SNEAK / 0.3 * 100.0));
            case SURE_FOOT -> Component.translatable(key, HeroGui.decimal2(rank * HeroSkill.SURE_FOOT_STEP));
            case CLARITY -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.CLARITY_REGEN * 100.0));
            case HERO_SPIRIT -> Component.translatable(key, rank * HeroSkill.HERO_SPIRIT_MANA, HeroGui.decimal(rank * HeroSkill.HERO_SPIRIT_REGEN * 100.0));
            case MANA_SHIELD -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.MANA_SHIELD_SHARE * 100.0));
            case LEARNER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.LEARNER_XP * 100.0));
            case TOOLCRAFT -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.TOOLCRAFT_EFFICIENCY));
            case STONEBREAKER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.STONEBREAKER_SPEED * 100.0));
            case BUILDER -> Component.translatable(key, HeroGui.decimal2(rank * HeroSkill.BUILDER_RANGE));
            case SWIMMER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.SWIMMER_SPEED * 100.0));
            case DIVER -> Component.translatable(key, HeroGui.decimal(Math.min(100.0, (0.2 + rank * HeroSkill.DIVER_SPEED) * 100.0)));
            case PAT -> Component.translatable(key);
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
            case EXECUTIONER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.EXECUTION_BONUS * 100.0));
            case WELLSPRING -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.WELLSPRING_CHANCE * 100.0));
            case TREASURE_HUNTER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.TREASURE_COIN * 100.0));
            case TREASURE_ANGLER -> Component.translatable(key, HeroGui.decimal2(rank * HeroSkill.TREASURE_LUCK));
            case CARPENTER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.CARPENTER_BONUS * 100.0));
            case HERDER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.HERDER_TWINS * 100.0));
            default -> Component.empty();
        };
    }

    private List<FormattedCharSequence> lines(List<Component> components) {
        return components.stream().flatMap(c -> this.font.split(c, 230).stream()).toList();
    }

    // ------------------------------------------------------------------------------------------------ Maus

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT && this.inView(event.x(), event.y())) {
            this.pressed = true;
            this.dragging = false;
            this.pressX = event.x();
            this.pressY = event.y();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.pressed) {
            if (!this.dragging && (Math.abs(event.x() - this.pressX) > 3.0 || Math.abs(event.y() - this.pressY) > 3.0)) {
                this.dragging = true;
            }
            if (this.dragging) {
                this.camX -= (float) dx / this.zoom;
                this.camY -= (float) dy / this.zoom;
                this.anchored = false;
                this.clampCamera();
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.pressed) {
            boolean click = !this.dragging;
            this.pressed = false;
            this.dragging = false;
            Player player = this.minecraft.player;
            if (click && player != null) {
                HeroLevel.Hero hero = HeroLevel.of(player);
                HeroSkill skill = this.nodeAt(hero, this.treeX(event.x()), this.treeY(event.y()));
                if (skill != null) {
                    this.spend(hero, skill);
                }
            }
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.inView(x, y) && scrollY != 0.0) {
            this.anchorTreeX = this.treeX(x);
            this.anchorTreeY = this.treeY(y);
            this.anchorX = (float) x;
            this.anchorY = (float) y;
            this.anchored = true;
            this.targetZoom = Mth.clamp(this.targetZoom * (float) Math.pow(1.18, scrollY), this.minZoom(), MAX_ZOOM);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    /** Ein Punkt (mit Umschalt fünf) in diesen Knoten – oder ein Kopfschütteln, wenn es nicht geht. */
    private void spend(HeroLevel.Hero hero, HeroSkill skill) {
        if (HeroLevel.blocked(hero, skill) != null) {
            this.deniedAt[skill.ordinal()] = Util.getMillis();
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.CHAIN_PLACE, 0.6f, 0.7f));
            return;
        }
        int times = this.minecraft.hasShiftDown() ? Math.min(5, Math.min(hero.unspent(), skill.max() - hero.rank(skill))) : 1;
        for (int k = 0; k < times; k++) {
            ClientPacketDistributor.sendToServer(new HeroTalentPayload(skill.ordinal()));
        }
    }
}
