package io.github.sirschrolli.kingdomsatwar.client.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.gui.UiTheme;
import io.github.sirschrolli.kingdomsatwar.economy.Coins;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.network.HeroTalentPayload;
import java.util.ArrayList;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Der Talentbaum (seit 3.6.2) – ein einziger großer Baum im dunkelgoldenen Stil des Charakterfensters. Unten die Wurzel mit dem
 * Abzeichen des Helden auf einem Stamm; aus ihm wachsen zwei Hauptäste, links der Kampf, rechts das Handwerk (an ihren Gabelungen
 * steht, wie viele Punkte frei sind), aus denen die neun Äste in einer gewölbten Krone; oben über jedem Ast sein Name. Runde Fassungen
 * für die Talente, achteckige Wappen für die Meisterschaften; verschlossene Knoten sind dunkles Eisen mit einem Schloss, offene Silber,
 * Knoten mit Punkten tragen einen Ring in der Farbe ihres Asts, volle sind golden.
 *
 * <p>Beim Öffnen wächst der Baum von der Wurzel aus nach oben. Die Äste füllen sich mit den Punkten des Vorgängers – ist der nächste
 * Knoten offen, leuchten sie, und ein Funke wandert hinüber. Ein Klick steckt einen Punkt hinein (mit Umschalt fünf), ein neuer Punkt
 * blitzt auf, ein Knoten, der sich öffnet, schickt einen Lichtring aus; was nicht geht, schüttelt den Kopf. Mit gedrückter Maus
 * verschiebt man den Baum, das Mausrad zoomt; „Ganzer Baum“ zeigt wieder alles. Unten führt ein Knopf zurück zum Charakter, ein
 * anderer verteilt den ganzen Baum neu (gegen Silber).
 */
public class TalentTreeScreen extends Screen implements UiTheme.HeroStyle {
    // ---------------------------------------------------------------- der Baum (Einheiten des Baums; die Wurzel bei 0, oben ist minus)
    private static final float COL = 32.0f;
    private static final float GAP = 36.0f;
    private static final float LIMB_GAP = 26.0f;
    private static final float LIMB_Y = -58.0f;
    private static final float Y1 = -112.0f;
    private static final float STEP = 54.0f;
    private static final float DOME = 34.0f;
    private static final float TRUNK = 66.0f;
    private static final int NODE = 28;
    private static final int HALF = NODE / 2;
    // ---------------------------------------------------------------- das Fenster
    private static final int HEADER = 42;
    private static final int FOOTER = 36;
    private static final float MAX_ZOOM = 1.6f;
    private static final Identifier LOCK = KingdomsAtWar.id("hero/tree/lock");

    /** Wo jeder Knoten steht, wo die Äste ihre Mitte und ihren Namen haben, die Gabelungen und der Umriss des Baums. */
    private static final Map<HeroSkill, float[]> POS = new EnumMap<>(HeroSkill.class);
    private static final Map<HeroSkill.Branch, float[]> BRANCH = new EnumMap<>(HeroSkill.Branch.class);
    private static final Map<HeroLevel.Pot, float[]> LIMB = new EnumMap<>(HeroLevel.Pot.class);
    private static final float[] BOUNDS = new float[4];

    static {
        List<HeroSkill.Branch> order = HeroSkill.Branch.ordered();
        float[] centers = new float[order.size()];
        float x = 0.0f;
        for (int i = 0; i < order.size(); i++) {
            centers[i] = x + COL / 2.0f;
            x += COL + GAP;
            if (i + 1 < order.size() && order.get(i).pot() != order.get(i + 1).pot()) {
                x += LIMB_GAP;
            }
        }
        float shift = -(x - GAP) / 2.0f;
        float half = 1.0f;
        for (int i = 0; i < centers.length; i++) {
            centers[i] += shift;
            half = Math.max(half, Math.abs(centers[i]));
        }
        float minX = 0.0f;
        float maxX = 0.0f;
        float minY = 0.0f;
        for (int i = 0; i < order.size(); i++) {
            HeroSkill.Branch branch = order.get(i);
            float cx = centers[i];
            float k = cx / half;
            float lift = -DOME * (1.0f - k * k);
            float top = Y1 - 2.0f * STEP + lift;
            BRANCH.put(branch, new float[] {cx, (Y1 + top) / 2.0f, top - HALF - 13.0f});
            for (HeroSkill skill : HeroSkill.values()) {
                if (skill.branch() == branch) {
                    float px = cx + skill.side() * COL / 2.0f;
                    float py = Y1 - (skill.depth() - 1) * STEP + lift;
                    POS.put(skill, new float[] {px, py});
                    minX = Math.min(minX, px);
                    maxX = Math.max(maxX, px);
                }
            }
            minY = Math.min(minY, top - HALF - 22.0f);
        }
        for (HeroLevel.Pot pot : HeroLevel.Pot.values()) {
            float sum = 0.0f;
            int n = 0;
            for (int i = 0; i < order.size(); i++) {
                if (order.get(i).pot() == pot) {
                    sum += centers[i];
                    n++;
                }
            }
            LIMB.put(pot, new float[] {sum / Math.max(1, n) * 0.72f, LIMB_Y});
        }
        BOUNDS[0] = minX - HALF - 14.0f;
        BOUNDS[1] = maxX + HALF + 14.0f;
        BOUNDS[2] = minY;
        BOUNDS[3] = TRUNK + 8.0f;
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
        this.width0 = Mth.clamp(this.width - 16, 300, 780);
        this.height0 = Mth.clamp(this.height - 12, 210, 430);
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
                this.camX = at[0];
                this.camY = at[1];
            } else {
                this.fitView();
            }
            this.targetZoom = this.zoom;
        } else {
            this.clampCamera();
        }
        int by = this.top + this.height0 - 30;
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
            this.targetZoom = this.fitZoom();
            this.anchored = false;
            this.camX = (BOUNDS[0] + BOUNDS[1]) / 2.0f;
            this.camY = (BOUNDS[2] + BOUNDS[3]) / 2.0f;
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

    /** Der Zoom, bei dem der ganze Baum ins Fenster passt. */
    private float fitZoom() {
        float w = this.viewX1() - this.viewX0() - 12.0f;
        float h = this.viewY1() - this.viewY0() - 10.0f;
        return Mth.clamp(Math.min(w / (BOUNDS[1] - BOUNDS[0]), h / (BOUNDS[3] - BOUNDS[2])), 0.3f, 1.2f);
    }

    private void fitView() {
        this.zoom = this.fitZoom();
        this.targetZoom = this.zoom;
        this.camX = (BOUNDS[0] + BOUNDS[1]) / 2.0f;
        this.camY = (BOUNDS[2] + BOUNDS[3]) / 2.0f;
    }

    private float minZoom() {
        return Math.min(this.fitZoom() * 0.9f, 1.0f);
    }

    private void clampCamera() {
        this.camX = Mth.clamp(this.camX, BOUNDS[0], BOUNDS[1]);
        this.camY = Mth.clamp(this.camY, BOUNDS[2], BOUNDS[3]);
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
        int cost = HeroLevel.resetCostAll(hero);
        int spent = hero.spent(HeroLevel.Pot.COMBAT) + hero.spent(HeroLevel.Pot.CRAFT);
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

    /** Wie weit der Baum beim Öffnen gewachsen ist – für die Stufe {@code level} (0 Wurzel, 1 Hauptäste, 2–4 die Knoten). */
    private float grown(int level) {
        return HeroGui.easeOutCubic(HeroGui.span(this.age(), 0.05f + level * 0.16f, 0.32f + level * 0.16f));
    }

    // ------------------------------------------------------------------------------------------------ Zeichnen

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, this.left, this.top, this.width0, this.height0);
        g.fillGradient(this.left + 10, this.top + 10, this.left + this.width0 - 10, this.top + 56, 0x1AE2B24A, 0x00E2B24A);
        // das Feld des Baums: ein Nachthimmel, unten dunkler (der Boden), oben ein Hauch Licht
        int x0 = this.viewX0();
        int y0 = this.viewY0();
        int x1 = this.viewX1();
        int y1 = this.viewY1();
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF07060B);
        g.fillGradient(x0, y0, x1, y1, 0xFF15112A, 0xFF0D0A16);
        g.enableScissor(x0, y0, x1, y1);
        float time = HeroGui.seconds();
        int w = x1 - x0;
        int h = y1 - y0;
        for (int i = 0; i < 70; i++) {
            float sx = x0 + (i * 137.31f % w);
            float sy = y0 + (i * 71.77f % (h * 0.8f));
            float k = 0.25f + 0.25f * Mth.sin(time * (0.6f + i % 5 * 0.3f) + i);
            g.fill(Math.round(sx), Math.round(sy), Math.round(sx) + 1, Math.round(sy) + 1, ARGB.color(Math.round(255 * k), 0xD8D0F0));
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

    /** Kopf: „Talentbaum“ und wie er wächst; rechts die freien Punkte beider Töpfe (ein Stern pulsiert, solange welche frei sind). */
    private void drawHeader(GuiGraphicsExtractor g, HeroLevel.Hero hero, int mouseX, int mouseY) {
        int x = this.left + 16;
        int y = this.top + 12;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1.35f, 1.35f);
        Component title = Component.translatable("gui.kingdomsatwar.tree.title");
        g.text(this.font, title, 1, 1, HeroGui.SHADOW, false);
        g.text(this.font, title, 0, 0, 0xFFFFE7A0, false);
        g.pose().popMatrix();
        HeroGui.text(g, this.font, Component.translatable("gui.kingdomsatwar.tree.subtitle"), x, y + 16, HeroGui.MUTED);
        int right = this.left + this.width0 - 18;
        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 4.5f);
        int row = 0;
        for (HeroLevel.Pot pot : HeroLevel.Pot.values()) {
            boolean craft = pot == HeroLevel.Pot.CRAFT;
            int unspent = hero.unspent(pot);
            Component points = unspent > 0 ? Component.translatable(craft ? "gui.kingdomsatwar.character.craft_points" : "gui.kingdomsatwar.character.points",
                    unspent) : Component.translatable(craft ? "gui.kingdomsatwar.character.craft_points.none" : "gui.kingdomsatwar.character.points.none");
            int ly = y + row * 12;
            int px = right - this.font.width(points) - 11;
            HeroGui.text(g, this.font, points, px, ly, unspent > 0 ? HeroGui.GOOD : HeroGui.MUTED);
            if (unspent > 0) {
                HeroGui.light(g, HeroGui.GLOW, right - 3.5f, ly + 3.5f, 18.0f, 0.0f, HeroGui.GOLD, 0.25f + 0.35f * pulse);
                g.text(this.font, "★", right - 7, ly, ARGB.color(Math.round(170 + 85 * pulse), 0xFFE7A0), false);
            }
            if (mouseX >= px && mouseX < right + 2 && mouseY >= ly - 1 && mouseY < ly + 10) {
                g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable("gui.kingdomsatwar.character.spent", hero.spent(pot),
                        hero.earned(pot)).withStyle(ChatFormatting.GOLD), Component.translatable(craft ? "gui.kingdomsatwar.character.points.hint_craft"
                        : "gui.kingdomsatwar.character.points.hint").withStyle(ChatFormatting.GRAY))), mouseX, mouseY);
            }
            row++;
        }
    }

    /** Unten zwischen den Knöpfen: wie es geht. */
    private void drawFooterHint(GuiGraphicsExtractor g) {
        int hx = this.left + 12 + 100 + 8;
        int hw = this.width0 - (12 + 100 + 8) - (12 + this.resetW + 6 + this.wholeW + 8);
        if (hw < 60) {
            return;
        }
        List<FormattedCharSequence> hint = this.font.split(Component.translatable("gui.kingdomsatwar.tree.hint"), Math.round(hw / 0.75f));
        int hy = this.top + this.height0 - 29 + (hint.size() > 1 ? 0 : 5);
        for (int k = 0; k < Math.min(2, hint.size()); k++) {
            g.pose().pushMatrix();
            g.pose().translate(hx + hw / 2.0f, hy + k * 10);
            g.pose().scale(0.75f, 0.75f);
            g.text(this.font, hint.get(k), -this.font.width(hint.get(k)) / 2, 0, HeroGui.MUTED, false);
            g.pose().popMatrix();
        }
    }

    /** Der Baum im Feld: Stamm, Hauptäste, Äste, Knoten, Namen – verschoben und gezoomt. */
    private void drawTree(GuiGraphicsExtractor g, HeroLevel.Hero hero, int mouseX, int mouseY) {
        boolean overView = this.inView(mouseX, mouseY);
        float mx = this.treeX(mouseX);
        float my = this.treeY(mouseY);
        HeroSkill hovered = null;
        if (this.devHover != null) {
            hovered = this.devHover;
        } else if (overView && !this.dragging) {
            hovered = this.nodeAt(mx, my);
        }
        g.enableScissor(this.viewX0(), this.viewY0(), this.viewX1(), this.viewY1());
        g.pose().pushMatrix();
        g.pose().translate(this.viewCX(), this.viewCY());
        g.pose().scale(this.zoom, this.zoom);
        g.pose().translate(-this.camX, -this.camY);
        // der Schein der Krone: hinter jedem Ast ein Hauch seiner Farbe
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            float[] b = BRANCH.get(branch);
            float k = this.grown(3);
            HeroGui.light(g, HeroGui.GLOW, b[0], b[1], 170.0f, 0.0f, branch.color(), (hero.points(branch) > 0 ? 0.16f : 0.08f) * k);
        }
        this.drawTrunk(g, hero);
        // die Hauptäste: von der Wurzel zu den Gabelungen
        for (HeroLevel.Pot pot : HeroLevel.Pot.values()) {
            float[] l = LIMB.get(pot);
            boolean used = hero.spent(pot) > 0;
            float grow = this.grown(1);
            curve(g, 0.0f, -10.0f, l[0], l[1], 8.0f, 0xFF120D0A, 0.0f, grow);
            curve(g, 0.0f, -10.0f, l[0], l[1], 6.0f, 0xFF4E3828, 0.0f, grow);
            curve(g, 0.0f, -10.0f, l[0], l[1], 2.0f, used ? 0xFFB98A46 : 0xFF6A4E36, 0.0f, grow);
        }
        // von den Gabelungen zu den Ästen
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            HeroSkill start = this.start(branch);
            float[] l = LIMB.get(branch.pot());
            float[] p = POS.get(start);
            boolean used = hero.points(branch) > 0;
            float grow = this.grown(2);
            curve(g, l[0], l[1], p[0], p[1] + HALF + 9.0f, 5.5f, 0xFF120D0A, 0.0f, grow);
            curve(g, l[0], l[1], p[0], p[1] + HALF + 9.0f, 3.5f, 0xFF3A2C28, 0.0f, grow);
            curve(g, l[0], l[1], p[0], p[1] + HALF + 9.0f, 1.5f, used ? branch.color() : ARGB.srgbLerp(0.55f, branch.color(), 0xFF15121F), 0.0f, grow);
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
        // die Gabelungen und die Wurzel
        for (HeroLevel.Pot pot : HeroLevel.Pot.values()) {
            this.drawLimb(g, hero, pot);
        }
        this.drawRoot(g, hero);
        // über jedem Ast sein Name
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            float[] b = BRANCH.get(branch);
            float k = this.grown(4);
            if (k < 0.3f) {
                continue;
            }
            // (wie viele Punkte darin stecken, sagt der Hinweis – die Namen allein passen nebeneinander)
            int color = hero.points(branch) > 0 ? branch.color() : ARGB.srgbLerp(0.45f, branch.color(), HeroGui.MUTED);
            HeroGui.centered(g, this.font, Component.translatable(branch.translationKey()), b[0], b[2], ARGB.color(Math.round(255 * k), color), 0.8f);
        }
        g.pose().popMatrix();
        g.disableScissor();
        // Hinweise (in Fensterkoordinaten)
        if (hovered != null) {
            int tx = mouseX;
            int ty = mouseY;
            if (hovered == this.devHover) {
                float[] p = POS.get(hovered);
                tx = Math.round(this.viewCX() + (p[0] - this.camX) * this.zoom) + 10;
                ty = Math.round(this.viewCY() + (p[1] - this.camY) * this.zoom) - 10;
            }
            g.setTooltipForNextFrame(this.font, this.lines(this.tooltip(hero, hovered)), tx, ty);
        } else if (overView && !this.dragging) {
            this.rootTooltips(g, hero, mx, my, mouseX, mouseY);
        }
    }

    private HeroSkill start(HeroSkill.Branch branch) {
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.branch() == branch && skill.parent() == null) {
                return skill;
            }
        }
        throw new IllegalStateException(branch.name());
    }

    private @Nullable HeroSkill nodeAt(float x, float y) {
        for (HeroSkill skill : HeroSkill.values()) {
            float[] p = POS.get(skill);
            if (Math.abs(x - p[0]) <= HALF && Math.abs(y - p[1]) <= HALF) {
                return skill;
            }
        }
        return null;
    }

    /** Der Stamm unter der Wurzel: nach unten breiter, Rinde mit Licht von links, unten Wurzeln, die sich in den Boden krallen. */
    private void drawTrunk(GuiGraphicsExtractor g, HeroLevel.Hero hero) {
        float k = this.grown(0);
        if (k <= 0.01f) {
            return;
        }
        HeroGui.shade(g, 0.0f, TRUNK + 2.0f, 130.0f, 22.0f, 0.8f * k);
        int bottom = Math.round(TRUNK);
        int topY = Math.round(bottom - (bottom + 6) * k);
        for (int y = topY; y < bottom; y++) {
            float t = (y + 6.0f) / (bottom + 6.0f);
            float w = 14.0f + 14.0f * t * t + 4.0f * Mth.sin(y * 0.35f) * 0.15f;
            int half = Math.round(w / 2.0f);
            g.fill(-half - 1, y, half + 1, y + 1, 0xFF120D0A);
            g.fill(-half, y, half, y + 1, 0xFF4E3828);
            g.fill(-half, y, -half + Math.max(2, half / 2), y + 1, 0xFF6A4C36);
            g.fill(half - 2, y, half, y + 1, 0xFF33241A);
            // Rindenfurchen
            if ((y * 7) % 11 < 2) {
                g.fill(-half / 3, y, -half / 3 + 1, y + 1, 0xFF2A1E16);
            }
            if ((y * 5 + 3) % 13 < 2) {
                g.fill(half / 3, y, half / 3 + 1, y + 1, 0xFF2A1E16);
            }
        }
        // Wurzeln
        float r = HeroGui.easeOutCubic(HeroGui.span(this.age(), 0.15f, 0.5f));
        for (int side = -1; side <= 1; side += 2) {
            curveFlat(g, side * 12.0f, TRUNK - 6.0f, side * 46.0f, TRUNK + 2.0f, 4.0f, 0xFF120D0A, r);
            curveFlat(g, side * 12.0f, TRUNK - 6.0f, side * 46.0f, TRUNK + 2.0f, 2.0f, 0xFF4E3828, r);
            curveFlat(g, side * 6.0f, TRUNK - 3.0f, side * 26.0f, TRUNK + 5.0f, 3.0f, 0xFF120D0A, r);
            curveFlat(g, side * 6.0f, TRUNK - 3.0f, side * 26.0f, TRUNK + 5.0f, 1.5f, 0xFF4E3828, r);
        }
    }

    /** Die Wurzel: das Abzeichen des Helden mit seiner Stufe, Strahlen dahinter. */
    private void drawRoot(GuiGraphicsExtractor g, HeroLevel.Hero hero) {
        float k = HeroGui.easeOutBack(HeroGui.span(this.age(), 0.0f, 0.35f));
        if (k <= 0.01f) {
            return;
        }
        HeroGui.emblem(g, this.font, hero.rank(), hero.level(), 0.0f, 0.0f, 0.78f * k, Math.min(1.0f, k), 1.0f, true);
    }

    /** Eine Gabelung: ein goldenes Medaillon mit Schwert oder Spitzhacke, darunter, wie viele Punkte frei sind. */
    private void drawLimb(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroLevel.Pot pot) {
        float[] l = LIMB.get(pot);
        float k = HeroGui.easeOutBack(HeroGui.span(this.age(), 0.25f, 0.55f));
        if (k <= 0.01f) {
            return;
        }
        int unspent = hero.unspent(pot);
        float pulse = 0.5f + 0.5f * Mth.sin(HeroGui.seconds() * 3.0f + pot.ordinal());
        HeroGui.light(g, HeroGui.GLOW, l[0], l[1], 54.0f, 0.0f, unspent > 0 ? HeroGui.GOLD : 0xFFB8B2CC, (unspent > 0 ? 0.3f + 0.15f * pulse : 0.15f) * k);
        g.pose().pushMatrix();
        g.pose().translate(l[0], l[1]);
        g.pose().scale(1.15f * k, 1.15f * k);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, KingdomsAtWar.id("hero/tree/node_round_full"), -HALF, -HALF, NODE, NODE);
        g.item(new ItemStack(pot == HeroLevel.Pot.COMBAT ? Items.IRON_SWORD : Items.IRON_PICKAXE), -8, -8);
        g.pose().popMatrix();
        Component label = Component.translatable(pot.translationKey());
        if (unspent > 0) {
            label = label.copy().append(Component.literal(" · " + unspent + " ★"));
        }
        HeroGui.centered(g, this.font, label, l[0], l[1] + HALF + 5.0f, unspent > 0 ? HeroGui.GOOD : HeroGui.MUTED, 0.75f);
    }

    /** Die Hinweise zu Wurzel und Gabelungen. */
    private void rootTooltips(GuiGraphicsExtractor g, HeroLevel.Hero hero, float mx, float my, int mouseX, int mouseY) {
        if (mx * mx + my * my <= 20.0f * 20.0f) {
            g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable("gui.kingdomsatwar.character.level", hero.level())
                    .withStyle(ChatFormatting.GOLD), Component.translatable(hero.rank().translationKey()).withColor(hero.rank().color() & 0xFFFFFF),
                    Component.translatable("gui.kingdomsatwar.tree.root").withStyle(ChatFormatting.GRAY))), mouseX, mouseY);
            return;
        }
        for (HeroLevel.Pot pot : HeroLevel.Pot.values()) {
            float[] l = LIMB.get(pot);
            if (Math.abs(mx - l[0]) <= HALF + 2 && Math.abs(my - l[1]) <= HALF + 2) {
                boolean craft = pot == HeroLevel.Pot.CRAFT;
                g.setTooltipForNextFrame(this.font, this.lines(List.of(Component.translatable(craft ? "gui.kingdomsatwar.character.tab.craft"
                        : "gui.kingdomsatwar.character.tab.combat").withStyle(ChatFormatting.GOLD), Component.translatable(
                        "gui.kingdomsatwar.character.spent", hero.spent(pot), hero.earned(pot)).withStyle(ChatFormatting.YELLOW),
                        Component.translatable(craft ? "gui.kingdomsatwar.character.points.hint_craft" : "gui.kingdomsatwar.character.points.hint")
                                .withStyle(ChatFormatting.GRAY))), mouseX, mouseY);
                return;
            }
        }
        for (HeroSkill.Branch branch : HeroSkill.Branch.values()) {
            float[] b = BRANCH.get(branch);
            if (Math.abs(mx - b[0]) <= 34.0f && Math.abs(my - b[2]) <= 7.0f) {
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
        if (parent == null) {
            return;
        }
        float grow = this.grown(child.depth() + 1);
        if (grow <= 0.01f) {
            return;
        }
        float[] a = POS.get(parent);
        float[] b = POS.get(child);
        float x0 = a[0];
        float y0 = a[1] - HALF + 1.0f;
        float x1 = b[0];
        float y1 = b[1] + HALF + 9.0f;
        boolean open = hero.unlocked(child);
        int color = child.color();
        float progress = Mth.clamp(hero.rank(parent) / (float) Math.max(1, child.need()), 0.0f, 1.0f);
        float width = child.depth() == 2 ? 3.5f : 3.0f;
        curve(g, x0, y0, x1, y1, width + 2.0f, 0xFF0B0910, 0.0f, grow);
        curve(g, x0, y0, x1, y1, width, 0xFF2A2438, 0.0f, grow);
        int fill = open ? ARGB.srgbLerp(0.15f, color, 0xFFFFFFFF) : ARGB.srgbLerp(0.5f, color, 0xFF15121F);
        if (progress > 0.0f) {
            curve(g, x0, y0, x1, y1, width - 1.5f, fill, 0.0f, progress * grow);
        }
        if (open && grow >= 1.0f) {
            float[] mid = point(x0, y0, x1, y1, 0.5f);
            HeroGui.lightRect(g, HeroGui.GLOW, mid[0], mid[1], Math.abs(x1 - x0) + 12.0f, Math.abs(y1 - y0) + 10.0f, color, 0.2f);
            if (hero.rank(parent) > 0) {
                float t = (HeroGui.seconds() * 0.5f + child.ordinal() * 0.37f) % 1.0f;
                float[] at = point(x0, y0, x1, y1, t);
                float k = Mth.sin(t * Mth.PI);
                HeroGui.light(g, HeroGui.GLOW, at[0], at[1], 12.0f, 0.0f, color, 0.9f * k);
                HeroGui.light(g, HeroGui.SPARKLE, at[0], at[1], 7.0f, 0.0f, 0xFFFFFFFF, 0.75f * k);
            }
        }
        long since = Util.getMillis() - this.openAt[child.ordinal()];
        if (this.openAt[child.ordinal()] > 0L && since < 900L) {
            float k = since / 900.0f;
            float[] at = point(x0, y0, x1, y1, HeroGui.easeOutCubic(k));
            HeroGui.light(g, HeroGui.GLOW, at[0], at[1], 26.0f, 0.0f, 0xFFFFFFFF, 1.0f - k);
        }
    }

    /** Ein Knoten: Fassung je nach Zustand, das Bild, das Schloss oder der Ring in der Farbe des Asts, darunter die Punkte. */
    private void drawNode(GuiGraphicsExtractor g, HeroLevel.Hero hero, HeroSkill skill, boolean hovered) {
        int i = skill.ordinal();
        float[] p = POS.get(skill);
        float cx = p[0];
        float cy = p[1];
        float appear = HeroGui.easeOutBack(HeroGui.span(this.age(), 0.3f + skill.depth() * 0.16f, 0.6f + skill.depth() * 0.16f));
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
        float hover = UiMotion.hover(Math.round(cx * 4.0f), Math.round(cy * 4.0f), NODE, NODE + i, hovered);
        float denied = this.deniedAt[i] > 0L ? 1.0f - Mth.clamp((now - this.deniedAt[i]) / 450.0f, 0.0f, 1.0f) : 0.0f;
        float shake = denied > 0.0f ? Mth.sin(now / 16.0f) * 2.5f * denied : 0.0f;
        boolean canSpend = HeroLevel.blocked(hero, skill) == null;
        if (full) {
            HeroGui.light(g, HeroGui.RAYS, cx, cy, 58.0f * appear, time * 0.4f + i, HeroGui.GOLD, 0.2f);
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 50.0f * appear, 0.0f, HeroGui.GOLD, 0.4f + 0.1f * pulse + 0.15f * hover);
        } else if (open && rank > 0) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 46.0f * appear, 0.0f, color, 0.3f + 0.12f * pulse + 0.2f * hover);
        } else if (canSpend) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 42.0f * appear, 0.0f, HeroGui.GOLD, 0.14f + 0.18f * pulse + 0.2f * hover);
        } else if (open) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy, 36.0f * appear, 0.0f, 0xFFB8B2CC, 0.08f + 0.15f * hover);
        }
        if (skill == this.focus) {
            float since = (now - this.openedAt) / 1000.0f - 0.8f;
            if (since > 0.0f && since < 2.4f) {
                float k = (since % 0.8f) / 0.8f;
                HeroGui.light(g, HeroGui.RING, cx, cy, 30.0f + 34.0f * k, 0.0f, HeroGui.GOLD, (1.0f - k) * 0.9f);
            }
        }
        String shape = skill.mastery() ? "crest" : "round";
        String state = !open ? "locked" : full ? "full" : "open";
        g.pose().pushMatrix();
        g.pose().translate(cx + shake, cy);
        float scale = appear * (1.0f + 0.1f * hover);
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
        } else if (rank == 0) {
            disc(g, 9, 0x48100C18);
        }
        if (!open) {
            g.blitSprite(RenderPipelines.GUI_TEXTURED, LOCK, 4, 3, 7, 9);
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
            String text = rank + "/" + skill.max();
            int textColor = full ? HeroGui.GOLD : rank > 0 ? HeroGui.TEXT : open ? HeroGui.MUTED : 0xFF5A5468;
            HeroGui.centered(g, this.font, Component.literal(text), cx + 0.5f, cy + HALF + 2.0f, textColor, 0.75f);
        }
    }

    // ------------------------------------------------------------------------------------------------ Linien

    /** Ein Punkt auf dem geschwungenen Ast von (x0, y0) nach (x1, y1) – oben und unten senkrecht, dazwischen ein weicher Bogen. */
    private static float[] point(float x0, float y0, float x1, float y1, float t) {
        float dy = y1 - y0;
        float ax = x0;
        float ay = y0 + dy * 0.5f;
        float bx = x1;
        float by = y1 - dy * 0.5f;
        float u = 1.0f - t;
        float x = u * u * u * x0 + 3.0f * u * u * t * ax + 3.0f * u * t * t * bx + t * t * t * x1;
        float y = u * u * u * y0 + 3.0f * u * u * t * ay + 3.0f * u * t * t * by + t * t * t * y1;
        return new float[] {x, y};
    }

    /** Den geschwungenen Ast zeichnen, {@code width} breit, von {@code from} bis {@code to} (Anteile seiner Länge). */
    private static void curve(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float width, int color, float from, float to) {
        if (to <= from || width <= 0.0f) {
            return;
        }
        int steps = 18;
        float[] lengths = new float[steps + 1];
        float[][] pts = new float[steps + 1][];
        float total = 0.0f;
        for (int s = 0; s <= steps; s++) {
            pts[s] = point(x0, y0, x1, y1, s / (float) steps);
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
            float sx = Mth.lerp(k0, pts[s - 1][0], pts[s][0]);
            float sy = Mth.lerp(k0, pts[s - 1][1], pts[s][1]);
            float ex = Mth.lerp(k1, pts[s - 1][0], pts[s][0]);
            float ey = Mth.lerp(k1, pts[s - 1][1], pts[s][1]);
            segment(g, sx, sy, ex, ey, width, color);
        }
    }

    /** Wie {@link #curve}, aber flach liegend (für die Wurzeln: erst waagerecht, dann nach unten). */
    private static void curveFlat(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, float width, int color, float to) {
        int steps = 12;
        float px = x0;
        float py = y0;
        for (int s = 1; s <= Math.round(steps * Mth.clamp(to, 0.0f, 1.0f)); s++) {
            float t = s / (float) steps;
            float x = Mth.lerp(t, x0, x1);
            float y = y0 + (y1 - y0) * t * t;
            segment(g, px, py, x, y, width * (1.0f - 0.55f * t), color);
            px = x;
            py = y;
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
        lines.add(Component.translatable(skill.branch().translationKey()).withColor(ARGB.srgbLerp(0.4f, skill.color(), HeroGui.MUTED) & 0xFFFFFF)
                .append(Component.literal(" · ")).append(Component.translatable(skill.pot() == HeroLevel.Pot.CRAFT ? "gui.kingdomsatwar.tree.costs_craft"
                        : "gui.kingdomsatwar.tree.costs_talent")));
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
            lines.add(Component.translatable(skill.pot() == HeroLevel.Pot.CRAFT ? "gui.kingdomsatwar.character.talent.no_craft"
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
                HeroSkill skill = this.nodeAt(this.treeX(event.x()), this.treeY(event.y()));
                if (skill != null) {
                    this.spend(HeroLevel.of(player), skill);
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
        int times = this.minecraft.hasShiftDown() ? Math.min(5, Math.min(hero.unspent(skill.pot()), skill.max() - hero.rank(skill))) : 1;
        for (int k = 0; k < times; k++) {
            ClientPacketDistributor.sendToServer(new HeroTalentPayload(skill.ordinal()));
        }
    }
}
