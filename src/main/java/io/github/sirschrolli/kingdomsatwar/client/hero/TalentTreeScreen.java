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
 * beginnt in der Mitte: dort das Abzeichen des Helden in einer goldenen Windrose, um sie ein Kreis mit den Gabelungen der Wege.
 *
 * <p>Seit 3.9.0 ist er riesig und rund: <b>Acht Wege</b> führen wie die Strahlen eines Sterns aus der Mitte – oben der Kampf, rechts
 * oben die Zauberklinge, rechts die Mystik, rechts unten die Alchemie, unten das Handwerk, links unten die Siedlung, links die Natur,
 * links oben die Jagd. Jeder Weg beginnt mit einem Stamm aus drei kleinen Knoten; auf einem Ring teilt er sich in zwei oder drei Äste,
 * die fächerförmig nach außen wachsen – zwanzig Äste mit 358 Knoten. Kleine Knoten (klein und rund) heben je einen Wert ein Stück,
 * Knoten der Lage (Rauten) bringen mehr Schaden in einer Lage (nachts, gegen Untote, von hinten …), und ganz außen trägt jeder Ast
 * seine <b>Krone</b>: ein großes Wappen mit einer Krone darauf und einem Strahlenkranz – ein Punkt, eine besondere Kraft. Ist ein Ast
 * ganz voll, leuchtet er golden; wer eine Krone erringt, dem steigt sie in goldenem Licht auf. Seit 1.0 Beta 4 (378 Knoten) trägt
 * jeder Ast dazu am Ende seines längsten Seitenstrangs ein <b>Kleinod</b>: eine sechseckige Fassung mit einem kleinen Edelstein in
 * der Farbe des Asts darüber, umkreist von Funken – eine Fähigkeit, die von selbst wirkt.
 *
 * <p>Seit 3.7.2 ist der Baum verborgen, wo man noch nicht war: Zu sehen ist nur, was man erforscht hat, und was sich als Nächstes
 * öffnet ({@link HeroLevel.Hero#revealed}). Wohin ein Ast weiter führt, zeigt nur ein Ansatz, der sich im Dunkel verliert; hat der
 * Knoten davor genug Punkte, wächst der Ast hinüber, und der neue Knoten tritt aus einem Lichtring hervor. Die stärkeren Knoten öffnen
 * sich erst ab einer Heldenstufe (seit 3.8.0): Man sieht sie dann versiegelt, mit der Stufe darunter.
 *
 * <p>Beim Öffnen wächst der Baum aus der Mitte nach außen. Die Äste füllen sich mit den Punkten des Vorgängers – ist der nächste Knoten
 * offen, leuchten sie, und ein Funke wandert hinüber. Ein Klick steckt einen Punkt hinein (mit Umschalt fünf), ein neuer Punkt blitzt
 * auf, ein Knoten, der sich öffnet, schickt einen Lichtring aus; was nicht geht, schüttelt den Kopf. Mit gedrückter Maus verschiebt man
 * den Baum, das Mausrad zoomt; „Ganzer Baum“ zeigt alles. Ein Knopf unten rechts verteilt den ganzen Baum neu (gegen Bronze).
 *
 * <p>Seit 3.9.1 öffnet die Taste K nur noch den Baum (bis dahin kam zuerst das Charakterfenster, für Vampire der Blutpfad): Unten
 * links führt ein Knopf zum Charakter, für Vampire daneben einer zum Blutpfad – er glüht rot, solange dort ein Punkt frei ist.
 */
public class TalentTreeScreen extends Screen implements UiTheme.HeroStyle {
    // ---------------------------------------------------------------- der Baum (Einheiten des Baums; die Mitte bei 0, y nach unten)
    /** Die Gabelungen auf dem Kreis um die Mitte, und die Namen der Wege auf einem Ring dahinter. */
    private static final float HUB_R = 74.0f;
    private static final float NAME_R = 118.0f;
    /** Die Stämme: ihr erster Knoten so weit von der Mitte, jeder weitere so viel weiter draußen. */
    private static final float T_START = 160.0f;
    private static final float T_STEP = 42.0f;
    /** Der Ring, auf dem sich die Stämme in ihre Äste teilen. */
    private static final float FORK_R = 272.0f;
    /** Die Äste: ihr Anfang so weit von der Mitte, jede Stufe so viel weiter draußen. */
    private static final float B_START = 300.0f;
    private static final float B_STEP = 50.0f;
    /** Wie weit die Spalten eines Asts auseinanderliegen (auf flachen Ästen etwas weiter, wegen der Zahlen unter den Knoten). */
    private static final float SIDE_BASE = 37.0f;
    private static final float SIDE_EXTRA = 10.0f;
    /** Die Seitenknoten stehen etwas weiter draußen als die Mitte (wie Blätter an einem Zweig), die Kronen ein Stück abgesetzt. */
    private static final float[] STAGGER = {0.0f, 18.0f, 9.0f};
    private static final float CROWN_OUT = 14.0f;
    private static final int NODE = 28;
    private static final int HALF = NODE / 2;
    /** Die Legende (seit 1.0 Beta 7): so groß wie das Abzeichen in der Mitte (zum Zeigen und Anklicken). */
    private static final float LEGEND_SIZE = 1.75f;
    // ---------------------------------------------------------------- das Fenster
    private static final int HEADER = 40;
    private static final int FOOTER = 34;
    private static final float MAX_ZOOM = 1.8f;
    /** Das Schloss eines versiegelten Knotens (auch im Charakterfenster und in der Heldenleiste). */
    static final Identifier LOCK = KingdomsAtWar.id("hero/tree/lock");
    /** Die kleine Krone über den Kronen (auch im Charakterfenster). */
    static final Identifier CROWN = KingdomsAtWar.id("hero/tree/crown");
    /** Der kleine Edelstein über den Kleinoden (seit 1.0 Beta 4) – grau, getönt in der Farbe des Asts. */
    static final Identifier JEWEL = KingdomsAtWar.id("hero/tree/jewel");
    private static final Identifier ROSE = KingdomsAtWar.id("hero/tree/rose");
    private static final Identifier HUB = KingdomsAtWar.id("hero/tree/hub");

    private static final HeroSkill[] SKILLS = HeroSkill.values();
    private static final HeroSkill.Branch[] BRANCHES = HeroSkill.Branch.values();
    private static final int COUNT = SKILLS.length;
    /** Wo jeder Knoten steht und wie groß er ist (nach der Ordnungszahl). */
    private static final float[][] POS = new float[COUNT][];
    private static final float[] SIZE = new float[COUNT];
    /** Die Äste zwischen den Knoten als Linienzug (x, y, x, y …) und wie lang er bis zu jedem Punkt ist – einmal berechnet. */
    private static final float[][] LINK = new float[COUNT][];
    private static final float[][] LINK_LEN = new float[COUNT][];
    /** Die Richtung jedes Asts (x, y) und die Knoten jedes Asts. */
    private static final Map<HeroSkill.Branch, float[]> DIR = new EnumMap<>(HeroSkill.Branch.class);
    private static final Map<HeroSkill.Branch, List<HeroSkill>> NODES = new EnumMap<>(HeroSkill.Branch.class);
    private static final Map<HeroSkill.Arm, float[]> HUB_POS = new EnumMap<>(HeroSkill.Arm.class);
    private static final float[] BOUNDS = new float[4];

    static {
        for (HeroSkill.Branch branch : BRANCHES) {
            double th = Math.toRadians(branch.angle());
            DIR.put(branch, new float[] {(float) Math.cos(th), (float) Math.sin(th)});
            NODES.put(branch, new ArrayList<>());
        }
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            HUB_POS.put(arm, new float[] {arm.dirX() * HUB_R, arm.dirY() * HUB_R});
        }
        float[] bounds = {-NAME_R - 50.0f, NAME_R + 50.0f, -NAME_R - 20.0f, NAME_R + 20.0f};
        for (HeroSkill skill : SKILLS) {
            POS[skill.ordinal()] = place(skill);
            SIZE[skill.ordinal()] = size(skill);
            NODES.get(skill.branch()).add(skill);
            include(bounds, skill);
        }
        for (HeroSkill skill : SKILLS) {
            if (skill.parent() != null) {
                link(skill);
            }
        }
        for (HeroSkill.Branch branch : BRANCHES) {
            if (!branch.trunk()) {
                includeLabel(bounds, labelAt(branch, branch.reach(), 0.0f));
            }
        }
        BOUNDS[0] = bounds[0] - 10.0f;
        BOUNDS[1] = bounds[1] + 10.0f;
        BOUNDS[2] = bounds[2] - 8.0f;
        BOUNDS[3] = bounds[3] + 8.0f;
    }

    /**
     * Wo ein Knoten steht: auf einem Stamm Schritt für Schritt nach außen; auf einem Ast nach seiner Stufe nach außen und nach seiner
     * Spalte quer dazu (die Spalten etwas weiter draußen, die Krone ein Stück abgesetzt).
     */
    private static float[] place(HeroSkill skill) {
        if (skill.legend()) {
            // die Legende (seit 1.0 Beta 7): das Abzeichen in der Mitte
            return new float[] {0.0f, 0.0f};
        }
        HeroSkill.Branch branch = skill.branch();
        float[] dir = DIR.get(branch);
        float cos = dir[0];
        float sin = dir[1];
        if (branch.trunk()) {
            float r = T_START + (skill.depth() - 1) * T_STEP;
            return new float[] {r * cos, r * sin};
        }
        float r = B_START + (skill.depth() - 1) * B_STEP + STAGGER[Math.min(2, Math.abs(skill.side()))] + (skill.crown() ? CROWN_OUT : 0.0f);
        float s = skill.side() * (SIDE_BASE + SIDE_EXTRA * Math.abs(cos));
        return new float[] {r * cos - s * sin, r * sin + s * cos};
    }

    /** Wie groß ein Knoten ist: die kleinen klein, die Kronen groß, der Anfang eines Asts etwas größer. */
    private static float size(HeroSkill skill) {
        if (skill.legend()) {
            return LEGEND_SIZE;
        }
        if (skill.small()) {
            return 0.72f;
        }
        if (skill.crown()) {
            return 1.3f;
        }
        if (skill.jewel()) {
            return 1.15f;
        }
        return skill.depth() == 1 && !skill.branch().trunk() ? 1.12f : 1.0f;
    }

    private static void include(float[] b, HeroSkill skill) {
        float[] p = POS[skill.ordinal()];
        float h = HALF * SIZE[skill.ordinal()];
        b[0] = Math.min(b[0], p[0] - h);
        b[1] = Math.max(b[1], p[0] + h);
        b[2] = Math.min(b[2], p[1] - h - (skill.crown() ? 10.0f : skill.jewel() ? 8.0f : 0.0f));
        b[3] = Math.max(b[3], p[1] + h + 9.0f);
    }

    private static void includeLabel(float[] b, float[] l) {
        b[0] = Math.min(b[0], l[2] == 0.0f ? l[0] - 45.0f : l[2] < 0.0f ? l[0] - 80.0f : l[0]);
        b[1] = Math.max(b[1], l[2] == 0.0f ? l[0] + 45.0f : l[2] > 0.0f ? l[0] + 80.0f : l[0]);
        b[2] = Math.min(b[2], l[1] - 6.0f);
        b[3] = Math.max(b[3], l[1] + 8.0f);
    }

    /**
     * Den Ast zu einem Knoten berechnen: vom Rand des Vorgängers in Richtung seines Asts los, in Richtung des eigenen Asts an – dazwischen
     * ein weicher Bogen. Er beginnt und endet unter den Knoten, nur nicht dort, wo er durch die Zahl unter einem Knoten liefe.
     */
    private static void link(HeroSkill child) {
        HeroSkill parent = java.util.Objects.requireNonNull(child.parent());
        float[] p0 = POS[parent.ordinal()];
        float[] p1 = POS[child.ordinal()];
        float[] t0 = DIR.get(parent.branch());
        float[] t1 = DIR.get(child.branch());
        float d0 = edge(SIZE[parent.ordinal()], t0[1]);
        float d1 = edge(SIZE[child.ordinal()], -t1[1]);
        float x0 = p0[0] + t0[0] * d0;
        float y0 = p0[1] + t0[1] * d0;
        float x1 = p1[0] - t1[0] * d1;
        float y1 = p1[1] - t1[1] * d1;
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dist = Math.max(0.01f, Mth.sqrt(dx * dx + dy * dy));
        float along0 = Math.max(dist * 0.2f, dx * t0[0] + dy * t0[1]);
        float along1 = Math.max(dist * 0.2f, dx * t1[0] + dy * t1[1]);
        float ax = x0 + t0[0] * along0 * 0.5f;
        float ay = y0 + t0[1] * along0 * 0.5f;
        float bx = x1 - t1[0] * along1 * 0.5f;
        float by = y1 - t1[1] * along1 * 0.5f;
        boolean straight = Math.abs(t0[0] * t1[1] - t0[1] * t1[0]) < 0.01f && Math.abs(t0[0] * dy - t0[1] * dx) / dist < 0.01f;
        int steps = straight ? 1 : 16;
        float[] pts = new float[(steps + 1) * 2];
        float[] lengths = new float[steps + 1];
        float total = 0.0f;
        for (int s = 0; s <= steps; s++) {
            float t = s / (float) steps;
            float u = 1.0f - t;
            pts[s * 2] = u * u * u * x0 + 3.0f * u * u * t * ax + 3.0f * u * t * t * bx + t * t * t * x1;
            pts[s * 2 + 1] = u * u * u * y0 + 3.0f * u * u * t * ay + 3.0f * u * t * t * by + t * t * t * y1;
            if (s > 0) {
                total += Mth.sqrt(sq(pts[s * 2] - pts[s * 2 - 2]) + sq(pts[s * 2 + 1] - pts[s * 2 - 1]));
            }
            lengths[s] = total;
        }
        LINK[child.ordinal()] = pts;
        LINK_LEN[child.ordinal()] = lengths;
    }

    /** Wie weit ein Ast von der Mitte eines Knotens entfernt beginnt: unter dem Knoten – außer er liefe steil durch die Zahl darunter. */
    private static float edge(float size, float down) {
        return down > 0.8f ? (HALF * size + 9.0f) / down : HALF * size * 0.6f;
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
    private final long[] spentAt = new long[COUNT];
    private final long[] openAt = new long[COUNT];
    private final long[] deniedAt = new long[COUNT];
    private final int[] lastRank = new int[COUNT];
    private final boolean[] lastOpen = new boolean[COUNT];
    private final boolean[] lastFull = new boolean[BRANCHES.length];
    private final long[] fullAt = new long[BRANCHES.length];
    private boolean primed;
    /** Der Gruß oben im Feld, wenn eine Krone errungen oder ein Ast vollendet ist. */
    private @Nullable Component bannerTitle;
    private @Nullable Component bannerName;
    private int bannerColor;
    private long bannerAt;
    /** Der Gruß gilt einem Kleinod (seit 1.0 Beta 4): über ihm der Edelstein statt der Krone. */
    private boolean bannerJewel;
    /** Wann die Legende ihren ersten Punkt bekam (seit 1.0 Beta 7) – für die Feier in der Mitte. */
    private long legendAt;
    private @Nullable HeroButton reset;
    private int resetW = 100;
    private int wholeW = 80;
    /** Wie breit die Knöpfe unten links zusammen sind (Charakter, für Vampire auch Blutpfad). */
    private int leftW = 100;
    /** Der Knopf zum Blutpfad (seit 3.9.1, nur für Vampire). */
    private @Nullable HeroButton bloodButton;
    private @Nullable HeroSkill devHover;
    /** Was im Feld zu sehen ist (Baum, mit etwas Rand) – nur das wird gezeichnet. */
    private float seeX0;
    private float seeX1;
    private float seeY0;
    private float seeY1;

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
        this.width0 = Mth.clamp(this.width - 14, 300, 900);
        this.height0 = Mth.clamp(this.height - 10, 210, 520);
        this.left = (this.width - this.width0) / 2;
        this.top = (this.height - this.height0) / 2;
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
            this.lastFrame = this.openedAt;
        }
        if (!this.placed) {
            this.placed = true;
            if (this.focus != null) {
                float[] at = POS[this.focus.ordinal()];
                this.zoom = Mth.clamp(Math.max(this.fitZoom(), 0.9f), 0.3f, 1.2f);
                this.camX = at[0] * 0.8f;
                this.camY = at[1] * 0.8f;
            } else {
                this.startView();
            }
            this.targetZoom = this.zoom;
        } else {
            this.clampCamera();
        }
        // unten links der Weg zum Charakter und für Vampire der zum Blutpfad (seit 3.9.1 öffnet K nur noch den Baum), rechts „Ganzer
        // Baum“ und „Neu verteilen“ – jeder Knopf so breit wie sein Text mit etwas Luft; ist das Fenster dafür zu schmal (große
        // GUI-Skalierung), rücken sie knapper zusammen
        int by = this.top + this.height0 - 29;
        Player player = this.minecraft.player;
        boolean vampire = player != null && io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.isVampire(player);
        Component character = Component.translatable("gui.kingdomsatwar.tree.character");
        Component blood = Component.translatable("gui.kingdomsatwar.tree.blood_path");
        Component resetLabel = Component.translatable("gui.kingdomsatwar.character.reset");
        Component whole = Component.translatable("gui.kingdomsatwar.tree.whole");
        boolean tight = 12 + this.footerWidth(character, 76, false) + (vampire ? 4 + this.footerWidth(blood, 64, false) : 0) + 10
                + this.footerWidth(whole, 80, false) + 6 + this.footerWidth(resetLabel, 100, false) + 12 > this.width0;
        int cw = this.footerWidth(character, 76, tight);
        int bw = vampire ? this.footerWidth(blood, 64, tight) : 0;
        this.leftW = cw + (vampire ? 4 + bw : 0);
        this.addRenderableWidget(HeroButton.text(this.left + 12, by, cw, character, button -> this.minecraft.gui.setScreen(new CharacterScreen())))
                .setTooltip(Tooltip.create(Component.translatable("gui.kingdomsatwar.tree.character.hint")));
        if (vampire) {
            this.bloodButton = this.addRenderableWidget(new HeroButton(this.left + 12 + cw + 4, by, bw, 20, blood,
                    button -> this.minecraft.gui.setScreen(new io.github.sirschrolli.kingdomsatwar.client.vampire.BloodPathScreen()), false) {
                @Override
                protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
                    super.extractContents(g, mouseX, mouseY, a);
                    // ist auf dem Blutpfad ein Punkt frei, glüht der Knopf blutrot
                    if (TalentTreeScreen.this.bloodFree() > 0) {
                        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 4.0f);
                        HeroGui.lightRect(g, HeroGui.GLOW, this.getX() + this.getWidth() / 2.0f, this.getY() + this.getHeight() / 2.0f,
                                this.getWidth() + 26.0f, this.getHeight() + 20.0f, 0xFFC0182A, 0.45f + 0.3f * pulse);
                    }
                }
            });
        } else {
            this.bloodButton = null;
        }
        int rw = this.footerWidth(resetLabel, 100, tight);
        this.resetW = rw;
        this.reset = this.addRenderableWidget(HeroButton.text(this.left + this.width0 - 12 - rw, by, rw, resetLabel,
                button -> ClientPacketDistributor.sendToServer(new HeroTalentPayload(HeroTalentPayload.RESET_ALL))));
        this.wholeW = this.footerWidth(whole, 80, tight);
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

    /**
     * Wie breit ein Knopf unten ist: sein Text mit Luft, aber mindestens {@code min} – im schmalen Fenster ({@code tight}) knapper und
     * ohne Mindestbreite.
     */
    private int footerWidth(Component label, int min, boolean tight) {
        return tight ? this.font.width(label) + 10 : Math.max(min, this.font.width(label) + 16);
    }

    /** Wie viele Punkte ein Vampir auf seinem Blutpfad frei hat (0 für alle anderen). */
    private int bloodFree() {
        Player player = this.minecraft == null ? null : this.minecraft.player;
        return player != null && io.github.sirschrolli.kingdomsatwar.vampire.Vampirism.isVampire(player)
                ? io.github.sirschrolli.kingdomsatwar.vampire.BloodPath.of(player).unspent() : 0;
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
        return Mth.clamp(Math.min(w / (bounds[1] - bounds[0]), h / (bounds[3] - bounds[2])), 0.12f, 1.2f);
    }

    /**
     * Der Umriss dessen, was zu sehen ist (links, rechts, oben, unten): die Mitte mit den Gabelungen und den Namen der Wege, die Knoten,
     * die man sieht, und die Namen der Äste dahinter – das Verborgene zählt nicht mit.
     */
    private float[] bounds() {
        Player player = this.minecraft == null ? null : this.minecraft.player;
        if (player == null) {
            return BOUNDS;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        float[] b = {-NAME_R - 50.0f, NAME_R + 50.0f, -NAME_R - 20.0f, NAME_R + 20.0f};
        for (HeroSkill skill : SKILLS) {
            if (hero.revealed(skill)) {
                include(b, skill);
            }
        }
        for (HeroSkill.Branch branch : BRANCHES) {
            if (!branch.trunk() && seen(hero, branch)) {
                includeLabel(b, labelAt(hero, branch));
            }
        }
        return new float[] {b[0] - 10.0f, b[1] + 10.0f, b[2] - 8.0f, b[3] + 8.0f};
    }

    /** Sieht er schon etwas von diesem Ast? */
    private static boolean seen(HeroLevel.Hero hero, HeroSkill.Branch branch) {
        for (HeroSkill skill : NODES.get(branch)) {
            if (hero.revealed(skill)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Wo der Name eines Asts steht, so weit man ihn sieht: hinter seinem äußersten sichtbaren Knoten – und liegt dahinter noch
     * Verborgenes, ein Stück weiter draußen, damit der Ansatz des Asts frei bleibt.
     */
    private static float[] labelAt(HeroLevel.Hero hero, HeroSkill.Branch branch) {
        int deepest = 1;
        boolean more = false;
        for (HeroSkill skill : NODES.get(branch)) {
            if (hero.revealed(skill)) {
                deepest = Math.max(deepest, skill.depth());
            } else {
                more = true;
            }
        }
        return labelAt(branch, deepest, more ? 10.0f : 0.0f);
    }

    /**
     * Wo der Name eines Asts steht, wenn man ihn bis zur Stufe {@code depth} sieht ({@code extra}: so viel weiter draußen): x, y und wie
     * er ausgerichtet ist (1 links-, −1 rechtsbündig, 0 mittig – unten etwas tiefer, wegen der Zahlen unter den Knoten).
     */
    private static float[] labelAt(HeroSkill.Branch branch, int depth, float extra) {
        float[] dir = DIR.get(branch);
        float r = B_START + (depth - 1) * B_STEP + 48.0f + extra;
        float x = r * dir[0];
        float y = r * dir[1];
        float align = dir[0] > 0.35f ? 1.0f : dir[0] < -0.35f ? -1.0f : 0.0f;
        if (align == 0.0f && dir[1] > 0.0f) {
            y += 8.0f;
        }
        return new float[] {x, y, align};
    }

    /** Zum Anfang: die Mitte, groß genug, dass die Gabelungen, die Stämme und der Ring, auf dem sie sich teilen, zu sehen sind. */
    private void startView() {
        float w = this.viewX1() - this.viewX0();
        float h = this.viewY1() - this.viewY0();
        this.zoom = Mth.clamp(Math.min(w, h) / ((FORK_R + 24.0f) * 2.0f), this.fitZoom(), 1.15f);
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

    /** Liegt etwas um (x, y) mit dem Halbmesser {@code r} im Feld? (Was draußen liegt, wird nicht gezeichnet.) */
    private boolean seen(float x, float y, float r) {
        return x + r >= this.seeX0 && x - r <= this.seeX1 && y + r >= this.seeY0 && y - r <= this.seeY1;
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
        return POS[skill.ordinal()].clone();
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

    /** Merkt, wann ein Knoten einen Punkt bekam oder sich öffnete, wann eine Krone errungen und ein Ast vollendet wurde. */
    private void track() {
        Player player = this.minecraft == null ? null : this.minecraft.player;
        if (player == null) {
            return;
        }
        HeroLevel.Hero hero = HeroLevel.of(player);
        long now = Util.getMillis();
        for (HeroSkill skill : SKILLS) {
            int i = skill.ordinal();
            int rank = hero.rank(skill);
            boolean open = hero.unlocked(skill);
            if (this.primed) {
                if (rank > this.lastRank[i]) {
                    this.spentAt[i] = now;
                    if (skill.crown()) {
                        this.banner(Component.translatable("gui.kingdomsatwar.tree.crown_won"), Component.translatable(skill.translationKey()),
                                skill.color(), now, false);
                    } else if (skill.jewel()) {
                        this.banner(Component.translatable("gui.kingdomsatwar.tree.jewel_won"), Component.translatable(skill.translationKey()),
                                skill.color(), now, true);
                    } else if (skill.legend() && this.lastRank[i] == 0) {
                        // die Legende erwacht (seit 1.0 Beta 7): gefeiert wie eine Krone
                        this.legendAt = now;
                        this.banner(Component.translatable("gui.kingdomsatwar.tree.legend_won"), Component.translatable(skill.translationKey()),
                                skill.color(), now, false);
                    }
                }
                if (open && !this.lastOpen[i]) {
                    this.openAt[i] = now;
                }
            }
            this.lastRank[i] = rank;
            this.lastOpen[i] = open;
        }
        for (HeroSkill.Branch branch : BRANCHES) {
            int i = branch.ordinal();
            boolean full = !branch.trunk() && HeroLevel.full(hero, branch);
            if (this.primed && full && !this.lastFull[i]) {
                this.fullAt[i] = now;
                if (this.bannerAt != now) {
                    this.banner(Component.translatable("gui.kingdomsatwar.tree.branch_full"), Component.translatable(branch.translationKey()),
                            HeroGui.GOLD, now, false);
                }
            }
            this.lastFull[i] = full;
        }
        this.primed = true;
    }

    private void banner(Component title, Component name, int color, long now, boolean jewel) {
        this.bannerTitle = title;
        this.bannerName = name;
        this.bannerColor = color;
        this.bannerAt = now;
        this.bannerJewel = jewel;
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
        if (this.bloodButton != null) {
            // der Blutpfad: was dort ist und ob ein Punkt frei ist
            int free = this.bloodFree();
            MutableComponent tip = Component.translatable("gui.kingdomsatwar.tree.blood_path.hint").withStyle(ChatFormatting.WHITE);
            if (free > 0) {
                tip.append(Component.literal("\n")).append(Component.translatable(free == 1 ? "gui.kingdomsatwar.blood_path.point"
                        : "gui.kingdomsatwar.blood_path.points", free).withStyle(ChatFormatting.RED));
            }
            this.bloodButton.setTooltip(Tooltip.create(tip));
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

    /** Wie weit der Baum beim Öffnen gewachsen ist – für den Ring {@code level} (0 die Mitte, 1 die Gabelungen, dann nach außen). */
    private float grown(int level) {
        return HeroGui.easeOutCubic(HeroGui.span(this.age(), 0.05f + level * 0.07f, 0.32f + level * 0.07f));
    }

    /** Der Ring eines Knotens beim Wachsen: die Stämme 1 bis 3, die Äste dahinter. */
    private static int ring(HeroSkill skill) {
        return skill.branch().trunk() ? skill.depth() : 3 + skill.depth();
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
        for (int i = 0; i < 140; i++) {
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
     * Kopf: „Talentbaum“ und wie er wächst; rechts die freien Punkte (ein Stern pulsiert, solange welche frei sind), davor die Kronen
     * (seit 3.9.0), darunter klein die Heldenstufe und wie viele Punkte verteilt sind.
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
        // die Kronen: eine kleine Krone und wie viele er trägt
        int crowns = 0;
        int all = 0;
        for (HeroSkill crown : HeroSkill.crowns()) {
            all++;
            crowns += hero.rank(crown) > 0 ? 1 : 0;
        }
        Component crownText = Component.literal(crowns + "/" + all);
        int px = right - this.font.width(points) - 11;
        int cw = this.font.width(crownText) + 17;
        int cx = px - 10 - cw;
        int widest = Math.max(right - cx, Math.round(this.font.width(spent) * 0.75f));
        // die Zeile darunter: so klein, dass sie vor den Punkten endet
        Component subtitle = Component.translatable("gui.kingdomsatwar.tree.subtitle");
        float room = right - widest - 14 - x;
        float fit = room / Math.max(1, this.font.width(subtitle));
        // auf schmalen Bildschirmen (große GUI-Skalierung) fiele sie selbst halb so groß noch in die Stufe: dann lieber gar nicht
        if (fit >= 0.5f) {
            float scale = Math.min(fit, 0.9f);
            g.pose().pushMatrix();
            g.pose().translate(x, y + 16);
            g.pose().scale(scale, scale);
            g.text(this.font, subtitle, 1, 1, HeroGui.SHADOW, false);
            g.text(this.font, subtitle, 0, 0, HeroGui.MUTED, false);
            g.pose().popMatrix();
        }
        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 4.5f);
        HeroGui.text(g, this.font, points, px, y, unspent > 0 ? HeroGui.GOOD : HeroGui.MUTED);
        if (unspent > 0) {
            HeroGui.light(g, HeroGui.GLOW, right - 3.5f, y + 3.5f, 18.0f, 0.0f, HeroGui.GOLD, 0.25f + 0.35f * pulse);
            g.text(this.font, "★", right - 7, y, ARGB.color(Math.round(170 + 85 * pulse), 0xFFE7A0), false);
        }
        if (crowns > 0) {
            HeroGui.light(g, HeroGui.GLOW, cx + 7.0f, y + 3.5f, 22.0f, 0.0f, HeroGui.GOLD, 0.35f);
        }
        g.blitSprite(RenderPipelines.GUI_TEXTURED, CROWN, cx, y - 2, 15, 10, crowns > 0 ? 0xFFFFFFFF : 0xFF7A7488);
        HeroGui.text(g, this.font, crownText, cx + 17, y, crowns > 0 ? HeroGui.GOLD : HeroGui.MUTED);
        g.pose().pushMatrix();
        g.pose().translate(right + 2, y + 13);
        g.pose().scale(0.75f, 0.75f);
        g.text(this.font, spent, -this.font.width(spent), 0, HeroGui.MUTED, false);
        g.pose().popMatrix();
        if (mouseX >= cx - 2 && mouseX < cx + cw && mouseY >= y - 2 && mouseY < y + 10) {
            // dazu die Kleinode (seit 1.0 Beta 4)
            int jewels = 0;
            for (HeroSkill jewel : HeroSkill.jewels()) {
                jewels += hero.rank(jewel) > 0 ? 1 : 0;
            }
            g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable("gui.kingdomsatwar.tree.crowns", crowns, all)
                    .withStyle(ChatFormatting.GOLD), Component.translatable("gui.kingdomsatwar.tree.crowns.hint").withStyle(ChatFormatting.GRAY),
                    Component.translatable("gui.kingdomsatwar.tree.jewels", jewels, HeroSkill.jewels().size()).withStyle(ChatFormatting.AQUA),
                    Component.translatable("gui.kingdomsatwar.tree.jewels.hint").withStyle(ChatFormatting.GRAY))), mouseX, mouseY);
        } else if (mouseX >= px - 2 && mouseX < right + 2 && mouseY >= y - 1 && mouseY < y + 20) {
            g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable("gui.kingdomsatwar.character.spent", hero.spent(),
                    hero.earned()).withStyle(ChatFormatting.GOLD), Component.translatable("gui.kingdomsatwar.character.points.hint", HeroLevel.MAX_LEVEL,
                    HeroLevel.pointsFor(HeroLevel.MAX_LEVEL)).withStyle(ChatFormatting.GRAY), Component.translatable("gui.kingdomsatwar.tree.capacity",
                    HeroSkill.capacity()).withStyle(ChatFormatting.DARK_AQUA))), mouseX, mouseY);
        }
    }

    /** Unten zwischen den Knöpfen: wie es geht. */
    private void drawFooterHint(GuiGraphicsExtractor g) {
        int hx = this.left + 12 + this.leftW + 8;
        int hw = this.width0 - (12 + this.leftW + 8) - (12 + this.resetW + 6 + this.wholeW + 8);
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

    /** Der Baum im Feld: Nebel, Kreise, Windrose, Wege, Äste, Knoten, Namen – verschoben und gezoomt. */
    private void drawTree(GuiGraphicsExtractor g, HeroLevel.Hero hero, int mouseX, int mouseY) {
        boolean overView = this.inView(mouseX, mouseY);
        float mx = this.treeX(mouseX);
        float my = this.treeY(mouseY);
        float margin = 60.0f / Math.max(0.1f, this.zoom) * 0.5f + 40.0f;
        this.seeX0 = this.treeX(this.viewX0()) - margin;
        this.seeX1 = this.treeX(this.viewX1()) + margin;
        this.seeY0 = this.treeY(this.viewY0()) - margin;
        this.seeY1 = this.treeY(this.viewY1()) + margin;
        HeroSkill hovered = null;
        if (this.devHover != null) {
            hovered = this.devHover;
        } else if (overView && !this.dragging) {
            hovered = this.nodeAt(hero, mx, my);
        }
        boolean[] full = new boolean[BRANCHES.length];
        for (HeroSkill.Branch branch : BRANCHES) {
            full[branch.ordinal()] = !branch.trunk() && HeroLevel.full(hero, branch);
        }
        g.enableScissor(this.viewX0(), this.viewY0(), this.viewX1(), this.viewY1());
        g.pose().pushMatrix();
        g.pose().translate(this.viewCX(), this.viewCY());
        g.pose().scale(this.zoom, this.zoom);
        g.pose().translate(-this.camX, -this.camY);
        float time = HeroGui.seconds();
        this.drawNebula(g, hero, full);
        // der Kreis durch die Gabelungen und der, auf dem sich die Stämme teilen (wie auf einem Astrolabium)
        this.orbit(g, HUB_R, 0x60C89A3C, this.grown(1), time * 0.05f);
        this.orbit(g, FORK_R, 0x2AC89A3C, this.grown(4), -time * 0.02f);
        // aus der Mitte zu den Gabelungen, von den Gabelungen zum Anfang der Stämme
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            this.drawSpoke(g, hero, arm);
        }
        // die Äste zwischen den Knoten
        for (HeroSkill skill : SKILLS) {
            if (skill.parent() != null) {
                this.drawLink(g, hero, skill, full[skill.branch().ordinal()]);
            }
        }
        // die Knoten
        for (HeroSkill skill : SKILLS) {
            this.drawNode(g, hero, skill, skill == hovered, full[skill.branch().ordinal()]);
        }
        // die Gabelungen, die Windrose mit dem Abzeichen, die Namen der Wege und der Äste
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            this.drawHub(g, hero, arm);
        }
        this.drawCenter(g, hero, hovered == HeroSkill.LEGEND);
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            this.drawArmName(g, hero, arm);
        }
        for (HeroSkill.Branch branch : BRANCHES) {
            if (!branch.trunk()) {
                this.drawBranchLabel(g, hero, branch, full[branch.ordinal()]);
            }
        }
        g.pose().popMatrix();
        this.drawBanner(g);
        g.disableScissor();
        // Hinweise (in Fensterkoordinaten)
        if (hovered != null) {
            int tx = mouseX;
            int ty = mouseY;
            if (hovered == this.devHover) {
                // für die Bilder: der Hinweis rechts neben dem Knoten, oben mit ihm bündig (das Fenster setzt ihn 12 nach rechts und oben)
                float[] p = POS[hovered.ordinal()];
                float half = HALF * SIZE[hovered.ordinal()] * this.zoom;
                tx = Math.round(this.viewCX() + (p[0] - this.camX) * this.zoom + half);
                ty = Math.round(this.viewCY() + (p[1] - this.camY) * this.zoom - half) + 12;
            }
            g.setTooltipForNextFrame(this.font, this.lines(this.tooltip(hero, hovered)), tx, ty);
        } else if (overView && !this.dragging) {
            this.otherTooltips(g, hero, mx, my, mouseX, mouseY);
        }
    }

    /**
     * Hinter jedem Weg ein Nebel in seiner Farbe (er wächst mit dem, was man von ihm sieht), hinter jedem Ast ein Hauch der seinen – ein
     * voller Ast golden.
     */
    private void drawNebula(GuiGraphicsExtractor g, HeroLevel.Hero hero, boolean[] full) {
        float k1 = this.grown(1);
        for (HeroSkill.Arm arm : HeroSkill.Arm.values()) {
            float reach = T_START;
            for (HeroSkill skill : NODES.get(arm.trunk())) {
                if (hero.revealed(skill)) {
                    reach = Math.max(reach, Mth.sqrt(sq(POS[skill.ordinal()][0]) + sq(POS[skill.ordinal()][1])));
                }
            }
            for (HeroSkill.Branch branch : arm.branches()) {
                for (HeroSkill skill : NODES.get(branch)) {
                    if (hero.revealed(skill)) {
                        reach = Math.max(reach, Mth.sqrt(sq(POS[skill.ordinal()][0]) + sq(POS[skill.ordinal()][1])));
                    }
                }
            }
            float along = reach * 0.55f;
            float cx = arm.dirX() * along;
            float cy = arm.dirY() * along;
            float size = 260.0f + reach * 0.9f;
            if (this.seen(cx, cy, size / 2.0f)) {
                HeroGui.light(g, HeroGui.GLOW, cx, cy, size, 0.0f, arm.color(), (hero.points(arm) > 0 ? 0.15f : 0.09f) * k1);
            }
        }
        float k3 = this.grown(5);
        for (HeroSkill.Branch branch : BRANCHES) {
            if (branch.trunk() || !seen(hero, branch)) {
                continue;
            }
            int deepest = 1;
            for (HeroSkill skill : NODES.get(branch)) {
                if (hero.revealed(skill)) {
                    deepest = Math.max(deepest, skill.depth());
                }
            }
            float[] dir = DIR.get(branch);
            float along = B_START + (deepest - 1) * B_STEP * 0.5f;
            float size = 110.0f + (deepest - 1) * 34.0f;
            float bx = dir[0] * along;
            float by = dir[1] * along;
            if (!this.seen(bx, by, size / 2.0f)) {
                continue;
            }
            boolean done = full[branch.ordinal()];
            HeroGui.light(g, HeroGui.GLOW, bx, by, size * (done ? 1.15f : 1.0f), 0.0f, done ? HeroGui.GOLD : branch.color(),
                    (done ? 0.2f : hero.points(branch) > 0 ? 0.13f : 0.05f) * k3);
        }
    }

    /** Aus der Mitte zu einer Gabelung, und von ihr zum ersten Knoten des Stamms. */
    private void drawSpoke(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill.Arm arm) {
        float[] h = HUB_POS.get(arm);
        float dx = arm.dirX();
        float dy = arm.dirY();
        boolean used = hero.points(arm) > 0;
        float grow = this.grown(1);
        float sx = dx * 30.0f;
        float sy = dy * 30.0f;
        float ex = Mth.lerp(grow, sx, h[0]);
        float ey = Mth.lerp(grow, sy, h[1]);
        segment(g, sx, sy, ex, ey, 7.0f, 0xFF0B0910);
        segment(g, sx, sy, ex, ey, 5.0f, ARGB.srgbLerp(0.55f, arm.color(), 0xFF2A2030));
        segment(g, sx, sy, ex, ey, 2.0f, used ? ARGB.srgbLerp(0.3f, arm.color(), 0xFFFFF0C0) : ARGB.srgbLerp(0.4f, arm.color(), 0xFF3A3050));
        // zum Stamm: so weit, wie der Baum schon gewachsen ist
        HeroSkill first = NODES.get(arm.trunk()).get(0);
        float[] p = POS[first.ordinal()];
        float a = HUB_R + 16.0f;
        float b = Mth.sqrt(sq(p[0]) + sq(p[1])) - HALF * SIZE[first.ordinal()] * 0.6f;
        float grow2 = this.grown(2);
        float bx = dx * Mth.lerp(grow2, a, b);
        float by = dy * Mth.lerp(grow2, a, b);
        if (grow2 <= 0.01f) {
            return;
        }
        if (used) {
            segment(g, dx * a, dy * a, bx, by, 9.0f, ARGB.color(40, arm.color()));
        }
        segment(g, dx * a, dy * a, bx, by, 5.5f, 0xFF0B0910);
        segment(g, dx * a, dy * a, bx, by, 3.5f, 0xFF2A2438);
        segment(g, dx * a, dy * a, bx, by, 2.0f, used ? ARGB.srgbLerp(0.15f, arm.color(), 0xFFFFFFFF)
                : ARGB.srgbLerp(0.55f, arm.color(), 0xFF15121F));
    }

    /** Der Knoten an dieser Stelle des Baums – nur einer, den er sieht (verborgene lassen sich weder zeigen noch anklicken). */
    private @Nullable HeroSkill nodeAt(HeroLevel.Hero hero, float x, float y) {
        for (HeroSkill skill : SKILLS) {
            if (!hero.revealed(skill)) {
                continue;
            }
            float[] p = POS[skill.ordinal()];
            float h = HALF * SIZE[skill.ordinal()];
            if (Math.abs(x - p[0]) <= h && Math.abs(y - p[1]) <= h) {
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
            float x0 = Mth.cos(a0) * r;
            float y0 = Mth.sin(a0) * r;
            if (this.seen(x0, y0, 4.0f)) {
                segment(g, x0, y0, Mth.cos(a1) * r, Mth.sin(a1) * r, 1.2f, c);
            }
        }
    }

    /**
     * Die Mitte: die Windrose und darin das Abzeichen des Helden mit seiner Stufe, ein langsam drehender Strahlenkranz dahinter. Seit
     * 1.0 Beta 7 ist sie zugleich die <b>Legende</b>: Darunter steht, ab welcher Stufe sie sich öffnet („ab 800“), danach ihre Punkte;
     * je mehr es sind, desto heller und weiter strahlt sie – golden mit allen 200. Nimmt sie einen Punkt, pulsiert ein goldener Ring um
     * sie; der erste Punkt wird gefeiert wie eine Krone.
     */
    private void drawCenter(GuiGraphicsExtractor g, HeroLevel.Hero hero, boolean hovered) {
        float k = HeroGui.easeOutBack(HeroGui.span(this.age(), 0.0f, 0.4f));
        if (k <= 0.01f || !this.seen(0.0f, 0.0f, 120.0f)) {
            return;
        }
        float time = HeroGui.seconds();
        long now = Util.getMillis();
        HeroSkill legend = HeroSkill.LEGEND;
        int i = legend.ordinal();
        int rank = hero.rank(legend);
        float fill = rank / (float) legend.max();
        boolean open = hero.unlocked(legend);
        boolean canSpend = HeroLevel.blocked(hero, legend) == null;
        float hover = UiMotion.hover(0, 0, NODE, NODE + i, hovered);
        float denied = this.deniedAt[i] > 0L ? 1.0f - Mth.clamp((now - this.deniedAt[i]) / 450.0f, 0.0f, 1.0f) : 0.0f;
        float shake = denied > 0.0f ? Mth.sin(now / 16.0f) * 2.5f * denied : 0.0f;
        HeroGui.light(g, HeroGui.GLOW, 0.0f, 0.0f, (150.0f + 70.0f * fill) * k, 0.0f, 0xFFFFE0A0, 0.35f + 0.25f * fill + 0.1f * hover);
        HeroGui.light(g, HeroGui.RAYS, 0.0f, 0.0f, (170.0f + 110.0f * fill) * k, time * 0.12f, HeroGui.GOLD, 0.25f + 0.3f * fill);
        if (rank > 0) {
            // die erwachte Legende: ein zweiter Kranz, gegenläufig und heller
            HeroGui.light(g, HeroGui.RAYS, 0.0f, 0.0f, (128.0f + 80.0f * fill) * k, -time * 0.2f, 0xFFFFFFFF, 0.08f + 0.16f * fill);
        }
        if (canSpend) {
            float pulse = 0.5f + 0.5f * Mth.sin(time * 3.0f);
            HeroGui.light(g, HeroGui.RING, 0.0f, 0.0f, (62.0f + 8.0f * pulse) * k, 0.0f, HeroGui.GOLD, 0.3f + 0.35f * pulse + 0.2f * hover);
        }
        g.pose().pushMatrix();
        g.pose().translate(shake, 0.0f);
        g.pose().scale(k, k);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, ROSE, -48, -48, 96, 96);
        g.pose().popMatrix();
        HeroGui.emblem(g, this.font, hero.level(), shake, 0.0f, 0.74f * k * (1.0f + 0.06f * hover), Math.min(1.0f, k), 1.0f, false);
        // ein Punkt: ein Blitz mit Funken; der erste: Ringe aus Gold, Strahlen und aufsteigende Funken wie bei einer Krone
        if (this.spentAt[i] > 0L) {
            float flash = 1.0f - Mth.clamp((now - this.spentAt[i]) / 650.0f, 0.0f, 1.0f);
            if (flash > 0.0f) {
                HeroGui.light(g, HeroGui.GLOW, 0.0f, 0.0f, 110.0f, 0.0f, HeroGui.GOLD, flash);
                HeroGui.light(g, HeroGui.RING, 0.0f, 0.0f, 50.0f + 40.0f * (1.0f - flash), 0.0f, 0xFFFFFFFF, flash * 0.8f);
                for (int s = 0; s < 8; s++) {
                    float ang = s * Mth.TWO_PI / 8.0f;
                    float r = 26.0f + 24.0f * (1.0f - flash);
                    HeroGui.light(g, HeroGui.SPARKLE, Mth.cos(ang) * r, Mth.sin(ang) * r, 9.0f, (1.0f - flash) * 3.0f, 0xFFFFF4D0, flash);
                }
            }
        }
        if (this.legendAt > 0L) {
            float t = (now - this.legendAt) / 1000.0f;
            if (t < 2.4f) {
                float fade = 1.0f - t / 2.4f;
                HeroGui.light(g, HeroGui.RAYS, 0.0f, 0.0f, 160.0f + 110.0f * t, t * 1.5f, HeroGui.GOLD, 0.85f * fade);
                for (int w = 0; w < 3; w++) {
                    float wt = t - w * 0.25f;
                    if (wt > 0.0f && wt < 1.2f) {
                        HeroGui.light(g, HeroGui.RING, 0.0f, 0.0f, 60.0f + 130.0f * wt, 0.0f, HeroGui.GOLD, (1.0f - wt / 1.2f) * 0.9f);
                    }
                }
                for (int s = 0; s < 12; s++) {
                    float ang = s * Mth.TWO_PI / 12.0f;
                    float r = 30.0f + 50.0f * t;
                    HeroGui.light(g, HeroGui.SPARKLE, Mth.cos(ang) * r, Mth.sin(ang) * r - 30.0f * t, 11.0f, t * 4.0f, 0xFFFFF0B0, fade);
                }
            }
        }
        if (this.openAt[i] > 0L && now - this.openAt[i] >= 300L) {
            // eben geöffnet (Stufe 800): ein Lichtring läuft hinaus
            float opened = 1.0f - Mth.clamp((now - this.openAt[i] - 300L) / 900.0f, 0.0f, 1.0f);
            if (opened > 0.0f) {
                HeroGui.light(g, HeroGui.RING, 0.0f, 0.0f, 56.0f + 70.0f * (1.0f - opened), 0.0f, HeroGui.GOLD, opened);
                HeroGui.light(g, HeroGui.GLOW, 0.0f, 0.0f, 120.0f, 0.0f, 0xFFFFFFFF, opened * 0.5f);
            }
        }
        // unter dem Abzeichen, noch im Ring der Windrose: ab welcher Stufe sie sich öffnet, danach ihre Punkte
        if (k > 0.6f) {
            Component label = !open ? Component.translatable("gui.kingdomsatwar.tree.from_level", legend.level())
                    : Component.literal(rank + "/" + legend.max());
            int color = rank >= legend.max() ? HeroGui.GOLD : rank > 0 ? HeroGui.TEXT : open ? 0xFFE8D7A8 : 0xFFC8A45E;
            float w = this.font.width(label) * 0.62f;
            HeroGui.shade(g, shake, 23.5f, w + 8.0f, 9.0f, 0.75f);
            HeroGui.centered(g, this.font, label, 0.5f + shake, 20.5f, color, 0.62f);
        }
    }

    /** Eine Gabelung: ein Medaillon mit dem Bild des Wegs; es pulsiert, solange einer seiner Knoten einen Punkt nimmt. */
    private void drawHub(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill.Arm arm) {
        float[] h = HUB_POS.get(arm);
        float k = HeroGui.easeOutBack(HeroGui.span(this.age(), 0.25f, 0.55f));
        if (k <= 0.01f || !this.seen(h[0], h[1], 30.0f)) {
            return;
        }
        boolean spendable = false;
        if (hero.unspent() > 0) {
            for (HeroSkill skill : SKILLS) {
                if (skill.arm() == arm && !skill.legend() && HeroLevel.blocked(hero, skill) == null) {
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
    }

    /** Der Name eines Wegs auf dem Ring hinter den Gabelungen – wie ein Schild an der Straße, auf einem weichen Schatten. */
    private void drawArmName(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill.Arm arm) {
        float k = this.grown(2);
        float x = arm.dirX() * NAME_R;
        float y = arm.dirY() * NAME_R;
        if (k < 0.2f || !this.seen(x, y, 40.0f)) {
            return;
        }
        MutableComponent name = Component.translatable(arm.translationKey());
        float w = this.font.width(name) * 0.8f;
        HeroGui.shade(g, x, y, w + 16.0f, 15.0f, 0.75f * k);
        int color = ARGB.srgbLerp(hero.points(arm) > 0 ? 0.2f : 0.45f, arm.color(), 0xFFFFF0D0);
        HeroGui.centered(g, this.font, name, x, y - 3.0f, ARGB.color(Math.round(255 * k), color), 0.8f);
    }

    /**
     * Hinter dem äußersten Knoten eines Asts, den er schon sieht, sein Name (auf einem weichen Schatten, damit er vor dem Nebel lesbar
     * bleibt) – zeigt sich ein neuer Knoten, rückt der Name mit hinaus. Ein voller Ast trägt seinen Namen in Gold, mit Strahlen.
     */
    private void drawBranchLabel(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill.Branch branch, boolean full) {
        float k = this.grown(6);
        if (k < 0.3f || !seen(hero, branch)) {
            return;
        }
        float[] l = labelAt(hero, branch);
        if (!this.seen(l[0], l[1], 70.0f)) {
            return;
        }
        Component name = Component.translatable(branch.translationKey());
        int base = full ? HeroGui.GOLD : hero.points(branch) > 0 ? branch.color() : ARGB.srgbLerp(0.45f, branch.color(), HeroGui.MUTED);
        int color = ARGB.color(Math.round(255 * k), base);
        float w = this.font.width(name) * 0.8f;
        float x = l[2] > 0.0f ? l[0] : l[2] < 0.0f ? l[0] - w : l[0] - w / 2.0f;
        long since = Util.getMillis() - this.fullAt[branch.ordinal()];
        if (full) {
            float flash = this.fullAt[branch.ordinal()] > 0L && since < 2500L ? 1.0f - since / 2500.0f : 0.0f;
            HeroGui.light(g, HeroGui.RAYS, x + w / 2.0f, l[1], 70.0f + 40.0f * flash, HeroGui.seconds() * 0.2f + branch.ordinal(), HeroGui.GOLD,
                    (0.18f + 0.5f * flash) * k);
            HeroGui.light(g, HeroGui.GLOW, x + w / 2.0f, l[1], w + 40.0f, 0.0f, HeroGui.GOLD, (0.25f + 0.4f * flash) * k);
        }
        HeroGui.shade(g, x + w / 2.0f, l[1], w + 16.0f, 14.0f, 0.5f * k);
        g.pose().pushMatrix();
        g.pose().translate(x, l[1] - 3.0f);
        g.pose().scale(0.8f, 0.8f);
        g.text(this.font, name, 1, 1, ARGB.color(ARGB.alpha(color), HeroGui.SHADOW), false);
        g.text(this.font, name, 0, 0, color, false);
        g.pose().popMatrix();
    }

    /** Die Hinweise zu Mitte, Gabelungen, Namen der Wege und der Äste. */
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
            float nx = arm.dirX() * NAME_R;
            float ny = arm.dirY() * NAME_R;
            float w = this.font.width(Component.translatable(arm.translationKey())) * 0.4f + 4.0f;
            boolean onHub = Math.abs(mx - h[0]) <= 18.0f && Math.abs(my - h[1]) <= 18.0f;
            boolean onName = Math.abs(mx - nx) <= w && Math.abs(my - ny) <= 6.0f;
            if (onHub || onName) {
                g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable(arm.translationKey()).withColor(arm.color() & 0xFFFFFF)
                        .withStyle(ChatFormatting.BOLD), Component.translatable(arm.translationKey() + ".desc").withStyle(ChatFormatting.GRAY),
                        Component.translatable("gui.kingdomsatwar.tree.arm_points", hero.points(arm)).withStyle(ChatFormatting.YELLOW))),
                        mouseX, mouseY);
                return;
            }
        }
        for (HeroSkill.Branch branch : BRANCHES) {
            if (branch.trunk() || !seen(hero, branch)) {
                continue;
            }
            float[] l = labelAt(hero, branch);
            float w = this.font.width(Component.translatable(branch.translationKey())) * 0.8f;
            float x0 = l[2] > 0.0f ? l[0] : l[2] < 0.0f ? l[0] - w : l[0] - w / 2.0f;
            if (mx >= x0 - 2.0f && mx <= x0 + w + 2.0f && my >= l[1] - 5.0f && my <= l[1] + 5.0f) {
                g.setTooltipForNextFrame(this.font, this.lines(this.branchTooltip(hero, branch)), mouseX, mouseY);
                return;
            }
        }
    }

    /** Der Hinweis zu einem Ast: Name, was er bringt, seine Punkte, seine Krone (wenn er sie schon sieht) und ob er vollendet ist. */
    private List<Component> branchTooltip(HeroLevel.Hero hero, HeroSkill.Branch branch) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(branch.translationKey()).withColor(branch.color() & 0xFFFFFF).withStyle(ChatFormatting.BOLD));
        lines.add(Component.translatable(branch.translationKey() + ".desc").withStyle(ChatFormatting.GRAY));
        int capacity = 0;
        for (HeroSkill skill : NODES.get(branch)) {
            capacity += skill.max();
        }
        lines.add(Component.translatable("gui.kingdomsatwar.tree.branch_points", hero.points(branch) + "/" + capacity)
                .withStyle(ChatFormatting.YELLOW));
        HeroSkill crown = branch.crown();
        if (crown != null) {
            lines.add(hero.revealed(crown) ? Component.translatable("gui.kingdomsatwar.tree.crown_of", Component.translatable(crown.translationKey()))
                    .withStyle(hero.rank(crown) > 0 ? ChatFormatting.GOLD : ChatFormatting.DARK_AQUA)
                    : Component.translatable("gui.kingdomsatwar.tree.crown_hidden").withStyle(ChatFormatting.DARK_GRAY));
        }
        HeroSkill jewel = branch.jewel();
        if (jewel != null) {
            lines.add(hero.revealed(jewel) ? Component.translatable("gui.kingdomsatwar.tree.jewel_of", Component.translatable(jewel.translationKey()))
                    .withColor(hero.rank(jewel) > 0 ? branch.color() & 0xFFFFFF : 0x55AAAA)
                    : Component.translatable("gui.kingdomsatwar.tree.jewel_hidden").withStyle(ChatFormatting.DARK_GRAY));
        }
        if (HeroLevel.full(hero, branch)) {
            lines.add(Component.translatable("gui.kingdomsatwar.tree.full_branch").withStyle(ChatFormatting.GOLD));
        }
        return lines;
    }

    /** Oben im Feld: der Gruß, wenn eine Krone errungen oder ein Ast vollendet ist – er steigt in goldenem Licht auf und verblasst. */
    private void drawBanner(GuiGraphicsExtractor g) {
        if (this.bannerAt <= 0L || this.bannerTitle == null || this.bannerName == null) {
            return;
        }
        float t = (Util.getMillis() - this.bannerAt) / 1000.0f;
        if (t >= 3.4f) {
            return;
        }
        float alpha = t < 0.25f ? t / 0.25f : t > 2.8f ? (3.4f - t) / 0.6f : 1.0f;
        if (alpha <= 0.04f) {
            return;
        }
        float pop = HeroGui.easeOutBack(Mth.clamp(t / 0.45f, 0.0f, 1.0f));
        float cx = this.viewCX();
        float cy = this.viewY0() + 46.0f - 6.0f * (1.0f - pop);
        float w = Math.max(this.font.width(this.bannerTitle) * 1.2f, this.font.width(this.bannerName)) + 46.0f;
        HeroGui.light(g, HeroGui.RAYS, cx, cy + 4.0f, 190.0f * pop, t * 0.35f, this.bannerJewel ? this.bannerColor : HeroGui.GOLD, 0.4f * alpha);
        HeroGui.light(g, HeroGui.GLOW, cx, cy + 4.0f, w + 60.0f, 0.0f, this.bannerColor, 0.5f * alpha);
        HeroGui.shade(g, cx, cy + 4.0f, w, 36.0f, 0.85f * alpha);
        if (this.bannerJewel) {
            // der Edelstein leuchtet in der Farbe des Asts, ein Funke blitzt auf seiner Kante
            HeroGui.light(g, HeroGui.GLOW, cx, cy - 23.0f, 50.0f, 0.0f, this.bannerColor, 0.75f * alpha);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, JEWEL, Math.round(cx - 11.0f), Math.round(cy - 32.0f), 22, 18,
                    ARGB.color(Math.round(255 * alpha), ARGB.srgbLerp(0.3f, this.bannerColor, 0xFFFFFFFF) & 0xFFFFFF));
            HeroGui.light(g, HeroGui.SPARKLE, cx - 5.0f, cy - 29.0f, 10.0f, t * 2.5f, 0xFFFFFFFF, 0.9f * alpha);
        } else {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, CROWN, Math.round(cx - 15.0f), Math.round(cy - 34.0f), 30, 20, ARGB.white(alpha));
        }
        HeroGui.centered(g, this.font, this.bannerTitle, cx, cy - 6.0f, ARGB.color(Math.round(255 * alpha), 0xFFE7A0), 1.2f * pop);
        HeroGui.centered(g, this.font, this.bannerName, cx, cy + 8.0f, ARGB.color(Math.round(255 * alpha), ARGB.srgbLerp(0.2f, this.bannerColor,
                0xFFFFFFFF)), 0.9f);
    }

    /**
     * Der Ast von einem Knoten zu seinem Nachfolger: eine dunkle Rinne, die sich mit den Punkten des Vorgängers füllt; ist der
     * Nachfolger offen, leuchtet sie, und ein Funke wandert hinüber. Öffnet er sich gerade, läuft ein heller Schein den Ast entlang. In
     * einem vollen Ast ist sie golden.
     */
    private void drawLink(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill child, boolean full) {
        HeroSkill parent = child.parent();
        if (parent == null || !hero.revealed(parent)) {
            return;
        }
        int i = child.ordinal();
        float[] pts = LINK[i];
        int n = pts.length;
        if (!this.seen((pts[0] + pts[n - 2]) / 2.0f, (pts[1] + pts[n - 1]) / 2.0f,
                Math.abs(pts[0] - pts[n - 2]) / 2.0f + Math.abs(pts[1] - pts[n - 1]) / 2.0f + 10.0f)) {
            return;
        }
        float grow = this.grown(ring(child) + 1);
        if (grow <= 0.01f) {
            return;
        }
        float width = child.small() ? 2.5f : child.depth() <= 2 ? 3.5f : 3.0f;
        if (!hero.revealed(child)) {
            // verborgen: nur ein Ansatz in der Farbe des Asts, der sich im Dunkel verliert – was dahinter liegt, zeigt sich, wenn der
            // Knoten davor genug Punkte hat
            int stub = ARGB.srgbLerp(0.4f, child.color(), 0xFF2A2438);
            for (int k = 0; k < 5; k++) {
                float fade = (1.0f - k / 5.0f) * grow;
                float t0 = 0.06f * k * grow;
                float t1 = 0.06f * (k + 1) * grow;
                stroke(g, i, width + 2.0f, ARGB.color(Math.round(200 * fade), 0x0B0910), t0, t1);
                stroke(g, i, width - 1.0f, ARGB.color(Math.round(230 * fade), stub), t0, t1);
            }
            return;
        }
        // eben erst sichtbar geworden: der Ast wächst hinüber
        long revealed = this.openAt[i];
        if (revealed > 0L) {
            grow = Math.min(grow, HeroGui.easeOutCubic(Mth.clamp((Util.getMillis() - revealed) / 600.0f, 0.0f, 1.0f)));
            if (grow <= 0.01f) {
                return;
            }
        }
        boolean open = hero.unlocked(child);
        int color = full ? HeroGui.GOLD : child.color();
        float progress = Mth.clamp(hero.rank(parent) / (float) Math.max(1, child.need()), 0.0f, 1.0f);
        if (open && hero.rank(parent) > 0) {
            stroke(g, i, width + 6.0f, ARGB.color(full ? 70 : 46, color), 0.0f, grow);
        }
        stroke(g, i, width + 2.0f, 0xFF0B0910, 0.0f, grow);
        stroke(g, i, width, 0xFF2A2438, 0.0f, grow);
        int fill = full ? 0xFFFFE08A : open ? ARGB.srgbLerp(0.15f, color, 0xFFFFFFFF) : ARGB.srgbLerp(0.5f, color, 0xFF15121F);
        if (progress > 0.0f) {
            stroke(g, i, width - 1.5f, fill, 0.0f, progress * grow);
        }
        if (open && grow >= 1.0f && hero.rank(parent) > 0) {
            float t = (HeroGui.seconds() * 0.5f + i * 0.37f) % 1.0f;
            float[] at = pointAt(i, t);
            float k = Mth.sin(t * Mth.PI);
            HeroGui.light(g, HeroGui.GLOW, at[0], at[1], 12.0f, 0.0f, color, 0.9f * k);
            HeroGui.light(g, HeroGui.SPARKLE, at[0], at[1], 7.0f, 0.0f, 0xFFFFFFFF, 0.75f * k);
        }
        long since = Util.getMillis() - this.openAt[i];
        if (this.openAt[i] > 0L && since < 900L) {
            float k = since / 900.0f;
            float[] at = pointAt(i, HeroGui.easeOutCubic(k));
            HeroGui.light(g, HeroGui.GLOW, at[0], at[1], 26.0f, 0.0f, 0xFFFFFFFF, 1.0f - k);
        }
        // ein Ast, der eben voll wurde: ein goldener Schein läuft ihn entlang
        long done = Util.getMillis() - this.fullAt[child.branch().ordinal()];
        if (full && this.fullAt[child.branch().ordinal()] > 0L && done < 1400L) {
            float k = Mth.clamp((done - (child.depth() - 1) * 90.0f) / 500.0f, 0.0f, 1.0f);
            if (k > 0.0f && k < 1.0f) {
                float[] at = pointAt(i, HeroGui.easeOutCubic(k));
                HeroGui.light(g, HeroGui.GLOW, at[0], at[1], 34.0f, 0.0f, HeroGui.GOLD, 1.0f - k);
            }
        }
    }

    /**
     * Ein Knoten: Fassung je nach Art (rund, kleiner rund, Raute für die Lage, Wappen für Meisterschaften und Kronen) und Zustand, das
     * Bild, das Schloss oder der Ring in der Farbe des Asts, darunter die Punkte. Kronen tragen eine kleine Krone und einen Strahlenkranz.
     */
    private void drawNode(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill skill, boolean hovered, boolean fullBranch) {
        if (!hero.revealed(skill) || skill.legend()) {
            // (die Legende zeichnet die Mitte selbst: drawCenter)
            return;
        }
        int i = skill.ordinal();
        float[] p = POS[i];
        float cx = p[0];
        float cy = p[1];
        float size = SIZE[i];
        if (!this.seen(cx, cy, HALF * size + 40.0f)) {
            return;
        }
        int ring = ring(skill);
        float appear = HeroGui.easeOutBack(HeroGui.span(this.age(), 0.3f + ring * 0.07f, 0.6f + ring * 0.07f));
        if (this.openAt[i] > 0L) {
            // eben erst sichtbar geworden: er tritt aus dem Licht hervor, wenn der Ast bei ihm ankommt
            appear = Math.min(appear, HeroGui.easeOutBack(Mth.clamp((Util.getMillis() - this.openAt[i] - 380L) / 420.0f, 0.0f, 1.0f)));
        }
        if (appear <= 0.01f) {
            return;
        }
        int rank = hero.rank(skill);
        boolean open = hero.unlocked(skill);
        // versiegelt (seit 3.8.0): Der Knoten davor hat genug Punkte, aber die Heldenstufe reicht noch nicht – oder (eine Krone, seit
        // 3.9.0) es stecken noch zu wenige Punkte in ihrem Ast
        boolean sealed = !open && hero.reached(skill);
        boolean waiting = sealed && hero.level() >= skill.level();
        boolean full = rank >= skill.max();
        int color = skill.color();
        long now = Util.getMillis();
        float time = HeroGui.seconds();
        float pulse = 0.5f + 0.5f * Mth.sin(time * 3.0f + i);
        float hover = UiMotion.hover(Math.round(cx * 4.0f), Math.round(cy * 4.0f), NODE, NODE + i, hovered);
        float denied = this.deniedAt[i] > 0L ? 1.0f - Mth.clamp((now - this.deniedAt[i]) / 450.0f, 0.0f, 1.0f) : 0.0f;
        float shake = denied > 0.0f ? Mth.sin(now / 16.0f) * 2.5f * denied : 0.0f;
        boolean canSpend = HeroLevel.blocked(hero, skill) == null;
        float glow = size * (skill.small() ? 1.2f : 1.0f);
        if (skill.crown()) {
            // die Krone: ein Strahlenkranz – golden, wenn errungen, sonst in der Farbe des Asts
            HeroGui.light(g, HeroGui.RAYS, cx, cy, 92.0f * appear, time * 0.3f + i, full ? HeroGui.GOLD : color, full ? 0.4f : open ? 0.22f : 0.1f);
            HeroGui.light(g, HeroGui.RAYS, cx, cy, 70.0f * appear, -time * 0.2f, 0xFFFFFFFF, full ? 0.14f : 0.05f);
        } else if (skill.jewel()) {
            // das Kleinod (seit 1.0 Beta 4): ein kleinerer Strahlenkranz in der Farbe des Asts, und drei Funken, die es umkreisen
            HeroGui.light(g, HeroGui.RAYS, cx, cy, 66.0f * appear, time * 0.45f + i, color, full ? 0.34f : open ? 0.16f : 0.07f);
            if (open || full) {
                for (int k = 0; k < 3; k++) {
                    float ang = time * 1.1f + k * Mth.TWO_PI / 3.0f + i;
                    float r = 19.0f * size;
                    HeroGui.light(g, HeroGui.SPARKLE, cx + Mth.cos(ang) * r, cy + Mth.sin(ang) * r, 7.0f, time * 2.0f + k, full ? 0xFFFFFFFF : color,
                            full ? 0.85f : 0.45f);
                }
            }
        }
        if (full) {
            HeroGui.light(g, HeroGui.RAYS, cx, cy, 60.0f * glow * appear, time * 0.4f + i, HeroGui.GOLD, 0.22f);
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 52.0f * glow * appear, 0.0f, HeroGui.GOLD, 0.42f + 0.1f * pulse + 0.15f * hover);
        } else if (open && rank > 0) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 48.0f * glow * appear, 0.0f, color, 0.34f + 0.12f * pulse + 0.2f * hover);
        } else if (canSpend) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 44.0f * glow * appear, 0.0f, HeroGui.GOLD, 0.16f + 0.2f * pulse + 0.2f * hover);
        } else if (open) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 36.0f * glow * appear, 0.0f, 0xFFB8B2CC, 0.08f + 0.15f * hover);
        } else if (sealed) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 36.0f * glow * appear, 0.0f, 0xFFB8904A, 0.07f + 0.15f * hover);
        }
        if (fullBranch && !full) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 40.0f * glow, 0.0f, HeroGui.GOLD, 0.2f);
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
        String shape = skill.situation() != null ? "diamond" : skill.jewel() ? "gem" : skill.mastery() || skill.grand() || skill.crown() ? "crest"
                : "round";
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
        if (skill.situation() != null) {
            // in der Raute ist weniger Platz: das Bild etwas kleiner
            g.pose().pushMatrix();
            g.pose().scale(0.78f, 0.78f);
            g.item(skill.icon(), -8, -8);
            g.pose().popMatrix();
        } else {
            g.item(skill.icon(), -8, -8);
        }
        if (!open) {
            disc(g, 9, 0xB8100C18);
            g.blitSprite(RenderPipelines.GUI_TEXTURED, LOCK, 4, 3, 7, 9);
        } else if (rank == 0) {
            disc(g, 9, 0x48100C18);
        }
        if (skill.crown()) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, CROWN, -7, -HALF - 8, 15, 10, full ? 0xFFFFFFFF : open ? 0xFFB0AAC2 : 0xFF5E5870);
        } else if (skill.jewel()) {
            // der Edelstein über dem Kleinod: errungen in der Farbe des Asts, offen blasser, sonst dunkel
            int tint = full ? 0xFF000000 | ARGB.srgbLerp(0.2f, color, 0xFFFFFFFF) & 0xFFFFFF : open ? ARGB.srgbLerp(0.45f, color, 0xFF9A94AE)
                    : 0xFF4A4660;
            g.blitSprite(RenderPipelines.GUI_TEXTURED, JEWEL, -5, -HALF - 7, 11, 9, tint);
        }
        g.pose().popMatrix();
        if (this.spentAt[i] > 0L) {
            float flash = 1.0f - Mth.clamp((now - this.spentAt[i]) / 650.0f, 0.0f, 1.0f);
            if (flash > 0.0f) {
                int c = full ? HeroGui.GOLD : color;
                HeroGui.light(g, HeroGui.GLOW, cx, cy, 64.0f * size, 0.0f, c, flash);
                HeroGui.light(g, HeroGui.RING, cx, cy, (28.0f + 30.0f * (1.0f - flash)) * size, 0.0f, 0xFFFFFFFF, flash * 0.8f);
                for (int k = 0; k < 6; k++) {
                    float ang = k * Mth.TWO_PI / 6.0f + i;
                    float r = (10.0f + 16.0f * (1.0f - flash)) * size;
                    HeroGui.light(g, HeroGui.SPARKLE, cx + Mth.cos(ang) * r, cy + Mth.sin(ang) * r, 8.0f, (1.0f - flash) * 3.0f, 0xFFFFF4D0, flash);
                }
            }
            if (skill.jewel()) {
                // ein Kleinod ist errungen: drei Ringe in der Farbe des Asts, sechs Funken wie die Kanten eines Steins
                float t = (now - this.spentAt[i]) / 1000.0f;
                if (t < 1.6f) {
                    float k = 1.0f - t / 1.6f;
                    HeroGui.light(g, HeroGui.RAYS, cx, cy, 90.0f + 60.0f * t, t * 2.0f, color, 0.6f * k);
                    for (int w = 0; w < 3; w++) {
                        float wt = t - w * 0.2f;
                        if (wt > 0.0f && wt < 1.0f) {
                            HeroGui.light(g, HeroGui.RING, cx, cy, 34.0f + 90.0f * wt, 0.0f, color, (1.0f - wt) * 0.9f);
                        }
                    }
                    for (int s = 0; s < 6; s++) {
                        float ang = s * Mth.TWO_PI / 6.0f + i;
                        float r = 16.0f + 46.0f * t;
                        HeroGui.light(g, HeroGui.SPARKLE, cx + Mth.cos(ang) * r, cy + Mth.sin(ang) * r, 10.0f, t * 4.0f, 0xFFFFFFFF, k);
                    }
                }
            }
            if (skill.crown()) {
                // eine Krone ist errungen: Ringe aus Gold, Strahlen und Funken, die aufsteigen
                float t = (now - this.spentAt[i]) / 1000.0f;
                if (t < 2.2f) {
                    float k = 1.0f - t / 2.2f;
                    HeroGui.light(g, HeroGui.RAYS, cx, cy, 120.0f + 80.0f * t, t * 1.5f, HeroGui.GOLD, 0.8f * k);
                    for (int w = 0; w < 3; w++) {
                        float wt = t - w * 0.25f;
                        if (wt > 0.0f && wt < 1.2f) {
                            HeroGui.light(g, HeroGui.RING, cx, cy, 40.0f + 110.0f * wt, 0.0f, HeroGui.GOLD, (1.0f - wt / 1.2f) * 0.9f);
                        }
                    }
                    for (int s = 0; s < 10; s++) {
                        float ang = s * Mth.TWO_PI / 10.0f + i;
                        float r = 18.0f + 40.0f * t;
                        HeroGui.light(g, HeroGui.SPARKLE, cx + Mth.cos(ang) * r, cy + Mth.sin(ang) * r - 30.0f * t, 10.0f, t * 4.0f, 0xFFFFF0B0, k);
                    }
                }
            }
        }
        if (this.openAt[i] > 0L && now - this.openAt[i] >= 500L) {
            float opened = 1.0f - Mth.clamp((now - this.openAt[i] - 500L) / 900.0f, 0.0f, 1.0f);
            if (opened > 0.0f) {
                HeroGui.light(g, HeroGui.RING, cx, cy, (24.0f + 48.0f * (1.0f - opened)) * size, 0.0f, color, opened);
                HeroGui.light(g, HeroGui.GLOW, cx, cy, 54.0f * size, 0.0f, 0xFFFFFFFF, opened * 0.55f);
            }
        }
        if (appear > 0.6f) {
            float textScale = skill.small() ? 0.62f : 0.75f;
            if (waiting && rank == 0) {
                // eine Krone, der noch Punkte im Ast fehlen: darunter, wie viele schon drin sind
                int in = hero.points(skill.branch());
                HeroGui.centered(g, this.font, Component.literal(Math.min(in, HeroSkill.CROWN_POINTS) + "/" + HeroSkill.CROWN_POINTS), cx + 0.5f,
                        cy + HALF * size + 2.0f, 0xFFC8A45E, textScale);
            } else if (sealed && rank == 0) {
                // versiegelt: darunter die Stufe, ab der er sich öffnet
                HeroGui.centered(g, this.font, Component.translatable("gui.kingdomsatwar.tree.from_level", skill.level()), cx + 0.5f,
                        cy + HALF * size + 2.0f, 0xFFC8A45E, textScale);
            } else {
                String text = rank + "/" + skill.max();
                int textColor = full ? HeroGui.GOLD : rank > 0 ? HeroGui.TEXT : open ? HeroGui.MUTED : 0xFF5A5468;
                HeroGui.centered(g, this.font, Component.literal(text), cx + 0.5f, cy + HALF * size + 2.0f, textColor, textScale);
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ Linien

    /** Ein Punkt auf dem Ast zum Knoten {@code i}, {@code t} seiner Länge weit. */
    private static float[] pointAt(int i, float t) {
        float[] pts = LINK[i];
        float[] lengths = LINK_LEN[i];
        float total = lengths[lengths.length - 1];
        float at = Mth.clamp(t, 0.0f, 1.0f) * total;
        for (int s = 1; s < lengths.length; s++) {
            if (lengths[s] >= at || s == lengths.length - 1) {
                float l0 = lengths[s - 1];
                float k = lengths[s] > l0 ? (at - l0) / (lengths[s] - l0) : 0.0f;
                return new float[] {Mth.lerp(k, pts[s * 2 - 2], pts[s * 2]), Mth.lerp(k, pts[s * 2 - 1], pts[s * 2 + 1])};
            }
        }
        return new float[] {pts[0], pts[1]};
    }

    /** Den Ast zum Knoten {@code i} zeichnen, {@code width} breit, von {@code from} bis {@code to} (Anteile seiner Länge). */
    private static void stroke(GuiGraphicsExtractor g, int i, float width, int color, float from, float to) {
        if (to <= from || width <= 0.0f) {
            return;
        }
        float[] pts = LINK[i];
        float[] lengths = LINK_LEN[i];
        float total = lengths[lengths.length - 1];
        float a = from * total;
        float b = to * total;
        for (int s = 1; s < lengths.length; s++) {
            float l0 = lengths[s - 1];
            float l1 = lengths[s];
            if (l1 <= a || l0 >= b || l1 <= l0) {
                continue;
            }
            float k0 = Math.max(0.0f, (a - l0) / (l1 - l0));
            float k1 = Math.min(1.0f, (b - l0) / (l1 - l0));
            segment(g, Mth.lerp(k0, pts[s * 2 - 2], pts[s * 2]), Mth.lerp(k0, pts[s * 2 - 1], pts[s * 2 + 1]), Mth.lerp(k1, pts[s * 2 - 2],
                    pts[s * 2]), Mth.lerp(k1, pts[s * 2 - 1], pts[s * 2 + 1]), width, color);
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

    /**
     * Die Mitte (seit 1.0 Beta 7 die Legende): zuerst wie bisher die Heldenstufe, die verteilten Punkte und wohin die Wege führen, dann
     * die Legende – was sie bringt, ab wann sie sich öffnet und wie viele Punkte sie auf dieser Stufe fasst.
     */
    private List<Component> legendTooltip(HeroLevel.Hero hero) {
        HeroSkill legend = HeroSkill.LEGEND;
        int rank = hero.rank(legend);
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.kingdomsatwar.character.level.tip", hero.level(), HeroLevel.MAX_LEVEL).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("gui.kingdomsatwar.character.spent", hero.spent(), hero.earned()).withStyle(ChatFormatting.YELLOW));
        if (hero.level() < legend.level()) {
            // (wohin die Wege führen, braucht nur, wer noch nicht so weit ist)
            lines.add(Component.translatable("gui.kingdomsatwar.tree.root").withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.literal(" "));
        lines.add(Component.translatable(legend.translationKey()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("  " + rank + "/" + legend.max()).withStyle(ChatFormatting.YELLOW)));
        lines.add(Component.translatable("gui.kingdomsatwar.tree.legend_place").withColor(ARGB.srgbLerp(0.4f, legend.color(), HeroGui.MUTED) & 0xFFFFFF));
        lines.add(Component.translatable(legend.translationKey() + ".desc").withStyle(ChatFormatting.WHITE));
        MutableComponent now = rank > 0 ? effect(legend, rank) : null;
        MutableComponent next = rank < legend.max() ? effect(legend, rank + 1) : null;
        if (now != null) {
            lines.add(Component.translatable("gui.kingdomsatwar.character.talent.now", now).withStyle(ChatFormatting.YELLOW));
        }
        if (next != null) {
            lines.add(Component.translatable("gui.kingdomsatwar.tree.next", next).withStyle(ChatFormatting.GREEN));
        }
        if (hero.level() < legend.level()) {
            lines.add(Component.translatable("gui.kingdomsatwar.tree.sealed", legend.level(), hero.level()).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable("gui.kingdomsatwar.character.goal.experience",
                    HeroGui.number(Math.max(0, HeroLevel.total(legend.level()) - hero.experience()))).withStyle(ChatFormatting.DARK_GRAY));
            return lines;
        }
        String blocked = HeroLevel.blocked(hero, legend);
        if (blocked == null) {
            lines.add(Component.translatable("gui.kingdomsatwar.character.talent.spend").withStyle(ChatFormatting.GOLD));
        } else if (blocked.equals("full")) {
            lines.add(Component.translatable("gui.kingdomsatwar.tree.legend_full").withStyle(ChatFormatting.GOLD));
        } else if (blocked.equals("room")) {
            lines.add(Component.translatable("gui.kingdomsatwar.tree.legend_room", hero.level(), HeroSkill.legendRoom(hero.level()))
                    .withStyle(ChatFormatting.GOLD));
        } else {
            lines.add(Component.translatable("gui.kingdomsatwar.character.talent.no_points").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    /** Der Hinweis zu einem Knoten: Name und Punkte, was er tut, was er jetzt bringt und mit dem nächsten Punkt, was ihn öffnet. */
    private List<Component> tooltip(HeroLevel.Hero hero, HeroSkill skill) {
        if (skill.legend()) {
            return this.legendTooltip(hero);
        }
        List<Component> lines = new ArrayList<>();
        int rank = hero.rank(skill);
        MutableComponent name = Component.translatable(skill.translationKey());
        lines.add((skill.crown() ? name.withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD) : name.withColor(skill.color() & 0xFFFFFF)
                .withStyle(ChatFormatting.BOLD)).append(Component.literal("  " + rank + "/" + skill.max()).withStyle(ChatFormatting.YELLOW)));
        HeroSkill.Branch branch = skill.branch();
        MutableComponent where = Component.translatable(branch.trunk() ? skill.arm().translationKey() : branch.translationKey());
        String kind = skill.crown() ? "crown" : skill.jewel() ? "jewel" : skill.mastery() ? "mastery" : skill.grand() ? "grand"
                : skill.ability() != null ? "ability" : skill.situation() != null ? "situation" : null;
        if (kind != null) {
            where.append(Component.literal(" · ")).append(Component.translatable("gui.kingdomsatwar.tree." + kind));
        }
        lines.add(where.withColor(ARGB.srgbLerp(0.4f, skill.color(), HeroGui.MUTED) & 0xFFFFFF));
        HeroLevel.Talent talent = skill.talent();
        boolean base = talent != null && !skill.mastery() && !skill.grand();
        lines.add(Component.translatable(base ? talent.translationKey() + ".desc" : skill.translationKey() + ".desc").withStyle(skill.crown()
                || skill.jewel() ? ChatFormatting.WHITE : ChatFormatting.GRAY));
        if (talent != null) {
            int points = hero.points(talent);
            if (points > 0) {
                lines.add(Component.translatable("gui.kingdomsatwar.character.talent.now", CharacterScreen.effect(talent, points)).withStyle(ChatFormatting.YELLOW));
            }
            if (rank < skill.max()) {
                lines.add(Component.translatable("gui.kingdomsatwar.tree.next", CharacterScreen.effect(talent, points + 1)).withStyle(ChatFormatting.GREEN));
            }
        } else {
            MutableComponent now = rank > 0 ? effect(skill, rank) : null;
            MutableComponent next = rank < skill.max() ? effect(skill, rank + 1) : null;
            if (now != null) {
                lines.add(Component.translatable("gui.kingdomsatwar.character.talent.now", now).withStyle(ChatFormatting.YELLOW));
            }
            if (next != null) {
                lines.add(Component.translatable("gui.kingdomsatwar.tree.next", next).withStyle(ChatFormatting.GREEN));
            }
        }
        HeroSkill parent = skill.parent();
        if (skill.crown() && hero.rank(skill) == 0) {
            // eine Krone braucht dazu Punkte in ihrem Ast
            int in = hero.points(skill.branch());
            lines.add(Component.translatable("gui.kingdomsatwar.tree.crown_points", HeroSkill.CROWN_POINTS, Math.min(in, HeroSkill.CROWN_POINTS),
                    HeroSkill.CROWN_POINTS).withStyle(in >= HeroSkill.CROWN_POINTS ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        }
        if (!hero.unlocked(skill)) {
            if (parent != null && !hero.reached(skill)) {
                lines.add(Component.translatable(skill.need() == 1 ? "gui.kingdomsatwar.tree.locked_one" : "gui.kingdomsatwar.tree.locked", skill.need(), Component.translatable(parent.translationKey()),
                        hero.rank(parent), skill.need()).withStyle(ChatFormatting.RED));
            } else if (hero.level() < skill.level()) {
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
            lines.add(Component.translatable(skill.crown() ? "gui.kingdomsatwar.tree.crown_worn" : skill.jewel() ? "gui.kingdomsatwar.tree.jewel_worn"
                    : "gui.kingdomsatwar.tree.full").withStyle(ChatFormatting.GOLD));
        } else {
            lines.add(Component.translatable("gui.kingdomsatwar.character.talent.no_points").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    /**
     * Was die Punkte eines Knotens bringen ("4,5 % Wuchtschlag"; eine Fähigkeit: wie lange sie ruht; ein kleiner Knoten: um wie viel er
     * seinen Wert hebt; ein Knoten der Lage: wie viel mehr Schaden) – null, wo es nichts zu zählen gibt (Kronen, Nachtauge).
     */
    static @Nullable MutableComponent effect(HeroSkill skill, int rank) {
        String key = skill.translationKey() + ".effect";
        io.github.sirschrolli.kingdomsatwar.hero.HeroAbility ability = skill.ability();
        if (ability != null) {
            return Component.translatable("gui.kingdomsatwar.tree.ability_effect", HeroGui.decimal(ability.cooldownTicks(rank) / 20.0));
        }
        HeroSkill.Stat stat = skill.stat();
        if (stat != null) {
            return Component.translatable(key, statValue(stat, rank));
        }
        HeroSkill.Situation situation = skill.situation();
        if (situation != null) {
            return Component.translatable(key, HeroGui.decimal(rank * situation.perPoint() * 100.0));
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
            case COOKING -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.COOKING_SATURATION * 100.0),
                    HeroGui.decimal(rank * HeroSkill.COOKING_LEEWAY * 100.0));
            case SEAFARER -> Component.translatable(key, rank);
            case FORESTER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.FORESTER_SAPLING * 100.0));
            case EXECUTIONER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.EXECUTION_BONUS * 100.0));
            case WELLSPRING -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.WELLSPRING_CHANCE * 100.0));
            case TREASURE_HUNTER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.TREASURE_COIN * 100.0));
            case TREASURE_ANGLER -> Component.translatable(key, HeroGui.decimal2(rank * HeroSkill.TREASURE_LUCK));
            case CARPENTER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.CARPENTER_BONUS * 100.0));
            case HERDER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.HERDER_TWINS * 100.0));
            // seit 3.9.0
            case MANA_STRIKE -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.MANA_STRIKE_MANA));
            case RUNE_GUARD -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.RUNE_GUARD_SHARE * 100.0));
            case SPELL_POWER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.SPELL_POWER_BONUS * 100.0));
            case LIGHTNING_ROD -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.LIGHTNING_ROD_WARD * 100.0));
            case STAR_LUCK -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.STAR_LUCK_LUCK));
            case POTION_TIME -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.POTION_TIME_BONUS * 100.0));
            case HEALING_POWER -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.HEALING_POWER_BONUS * 100.0));
            case ORB_BONUS -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.ORB_BONUS_SHARE * 100.0));
            case SPELL_WARD -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.SPELL_WARD_SHARE * 100.0));
            case ARMORSMITH -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.ARMORSMITH_BONUS * 100.0));
            case GOURMET -> Component.translatable(key, HeroGui.decimal2(rank * HeroSkill.GOURMET_HEAL / 2.0));
            case ANIMAL_YIELD -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.ANIMAL_YIELD_CHANCE * 100.0));
            case GROWTH -> Component.translatable(key, rank * HeroSkill.GROWTH_TICKS);
            case MENDING_FLESH -> Component.translatable(key, HeroGui.decimal2(rank * HeroSkill.MENDING_HEAL / 2.0));
            case POISON_WARD -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.POISON_WARD_CHANCE * 100.0));
            case PACK_DAMAGE -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.PACK_DAMAGE_BONUS * 100.0));
            case PACK_ARMOR -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.PACK_ARMOR_SHARE * 100.0));
            case HUNT_TRACK -> Component.translatable(key, rank * HeroSkill.HUNT_TRACK_TICKS / 20);
            // seit 1.0 Beta 7
            case LEGEND -> Component.translatable(key, HeroGui.decimal(rank * HeroSkill.LEGEND_BONUS * 100.0));
            default -> null;
        };
    }

    /** Um wie viel ein kleiner Knoten seinen Wert hebt: Leben in Herzen, Anteile in Prozent, sonst die Zahl. */
    static String statValue(HeroSkill.Stat stat, int rank) {
        double value = rank * stat.perPoint();
        return switch (stat) {
            case HEALTH -> HeroGui.decimal(value / 2.0);
            case DAMAGE, ARMOR -> HeroGui.decimal(value);
            case TOUGHNESS, LUCK -> HeroGui.decimal2(value);
            case MANA -> String.valueOf(Math.round(value));
            default -> HeroGui.decimal(value * 100.0);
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
        int room = skill.legend() ? HeroSkill.legendRoom(hero.level()) : skill.max();
        int times = this.minecraft.hasShiftDown() ? Math.min(5, Math.min(hero.unspent(), room - hero.rank(skill))) : 1;
        for (int k = 0; k < times; k++) {
            ClientPacketDistributor.sendToServer(new HeroTalentPayload(skill.ordinal()));
        }
    }
}
