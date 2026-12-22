package io.github.sirschrolli.kingdomsatwar.client.hero;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.gui.CenterStage;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.hero.HeroSkill;
import io.github.sirschrolli.kingdomsatwar.network.HeroLevelUpPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Die Aufstiegs-Szene auf dem Bildschirm des Helden (drei bis gut vier Sekunden, im oberen Drittel, das Fadenkreuz bleibt frei):
 *
 * <ol>
 *   <li>ein Lichtblitz und eine goldene Druckwelle, die nach außen läuft,</li>
 *   <li>das Abzeichen springt herein (mit Überschwingen), dahinter drehen sich zwei Strahlenkränze gegeneinander,</li>
 *   <li>die Zahl zählt bis zur neuen Stufe hoch und hüpft, Funken sprühen nach allen Seiten und fallen,</li>
 *   <li>darunter gleiten "Heldenstufe N" und der neue Talentpunkt herein (seit 3.8.0 bringt eine Stufe nur ihn – alles andere steckt im
 *       Talentbaum);</li>
 *   <li>öffnen sich mit der Stufe Knoten im Baum, die der Held schon sieht: jeder mit seinem Bild;</li>
 *   <li>alle hundert Stufen eine zweite Welle, doppelt so viele Funken und ein leuchtendes Band hinter dem Talentpunkt;</li>
 *   <li>ein weicher Schatten hinter den Zeilen und zuletzt das nächste Ziel auf dem Weg.</li>
 * </ol>
 */
public final class HeroLevelUpOverlay {
    public static final Identifier LAYER = KingdomsAtWar.id("hero_level_up");
    /** So lange läuft die Szene: mit neuen Knoten im Baum oder alle hundert Stufen länger, sonst kürzer. */
    private static final float DURATION = 4.6f;
    private static final float DURATION_SHORT = 3.4f;
    private static float duration = DURATION;
    private static final float FADE = 0.7f;
    /** So viele neue Knoten nennt die Szene höchstens. */
    private static final int MAX_OPENED = 3;

    private static long start = -1L;
    private static int from;
    private static int to;
    private static boolean milestone;
    /** Steht das nächste Ziel unter den Zeilen? (Nicht, wenn der Platz bis zur Heldenleiste fehlt.) */
    private static boolean showGoal = true;
    private static final List<Spark> SPARKS = new ArrayList<>();
    /** Ein Aufstieg, der noch wartet, bis die Bildmitte frei ist ({@link CenterStage}); −1: keiner. */
    private static int waitingFrom = -1;
    private static int waitingTo = -1;

    private record Spark(float angle, float speed, float life, float size, float spin, boolean white) {}

    private HeroLevelUpOverlay() {}

    static void onPayload(HeroLevelUpPayload payload, IPayloadContext context) {
        waitingFrom = waitingTo < 0 ? payload.from() : waitingFrom;     // noch nicht gezeigt: beide Aufstiege in einem Zug
        waitingTo = Math.max(waitingTo, payload.to());
    }

    /** Beim Verlassen der Welt: nichts wartet mehr. */
    static void clear() {
        start = -1L;
        waitingFrom = -1;
        waitingTo = -1;
    }

    /** Startet die Szene (auch für Vorführungen). */
    public static void start(int fromLevel, int toLevel) {
        from = Math.max(0, fromLevel);
        to = Math.max(from, toLevel);
        milestone = to / 100 > from / 100;
        duration = milestone || !opened().isEmpty() ? DURATION : DURATION_SHORT;
        start = Util.getMillis();
        SPARKS.clear();
        RandomSource random = RandomSource.create(start);
        int count = milestone ? 90 : 48;
        for (int i = 0; i < count; i++) {
            float angle = random.nextFloat() * Mth.TWO_PI;
            SPARKS.add(new Spark(angle, 55.0f + random.nextFloat() * (milestone ? 150.0f : 110.0f), 0.8f + random.nextFloat() * 1.1f,
                    6.0f + random.nextFloat() * 8.0f, (random.nextFloat() - 0.5f) * 6.0f, random.nextFloat() < 0.35f));
        }
        HeroHud.ping();
    }

    /** Die Knoten, die sich mit dieser Stufe öffnen und die der Held schon sieht (das Verborgene bleibt verborgen). */
    private static List<HeroSkill> opened() {
        Minecraft mc = Minecraft.getInstance();
        List<HeroSkill> out = new ArrayList<>();
        if (mc.player == null) {
            return out;
        }
        HeroLevel.Hero hero = HeroLevel.of(mc.player);
        for (HeroSkill skill : HeroSkill.values()) {
            if (skill.level() > from && skill.level() <= to && hero.reached(skill)) {
                out.add(skill);
            }
        }
        return out;
    }

    /** Läuft die Szene gerade? */
    public static boolean active() {
        return start >= 0L && (Util.getMillis() - start) / 1000.0f < duration;
    }

    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (waitingTo >= 0 && !CenterStage.holdsLevelUp()) {
            int first = waitingFrom;
            int last = waitingTo;
            clear();
            start(first, last);
        }
        if (start < 0L) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        float t = (Util.getMillis() - start) / 1000.0f;
        if (t >= duration || mc.player == null) {
            start = -1L;
            return;
        }
        if (mc.gui.hud.isHidden()) {
            return;
        }
        Font font = mc.font;
        List<HeroSkill> opened = opened();
        HeroLevel.Hero hero = HeroLevel.of(mc.player);
        float cx = g.guiWidth() / 2.0f;
        float base = milestone ? 1.6f : 1.4f;
        // viele Zeilen: die Szene rückt nach oben, damit sie nicht in die Herzen und die Statuszeile darüber läuft; reicht auch das
        // nicht (kleine Fenster), entfällt das nächste Ziel (die Heldenleiste steht seit 2.0 oben links)
        float floor = g.guiHeight() - Math.max(mc.gui.hud.leftHeight, 62) - 12.0f;
        showGoal = true;
        float below = 24.0f * base + 12.0f + linesHeight(opened, hero);
        if (floor - below < 30.0f) {
            showGoal = false;
            below = 24.0f * base + 12.0f + linesHeight(opened, hero);
        }
        float cy = Math.max(30.0f, Math.min(Math.max(46.0f, g.guiHeight() * 0.3f), floor - below));
        float out = 1.0f - HeroGui.span(t, duration - FADE, duration);
        int color = HeroGui.levelColor();

        // ein weicher dunkler Grund hinter den Zeilen (seit 1.12): vor hellem Himmel blieb die Schrift sonst blass
        float textTop = cy + 24.0f * base + 12.0f;
        float blockBottom = textTop + linesHeight(opened, hero);
        float shadeIn = HeroGui.easeOutCubic(HeroGui.span(t, 0.35f, 0.8f));
        HeroGui.shade(g, cx, (textTop + blockBottom) / 2.0f + 2.0f, Math.min(g.guiWidth() * 0.95f, 340.0f), blockBottom - textTop + 46.0f,
                0.62f * shadeIn * out);

        // Lichtblitz und Druckwellen
        float flash = 1.0f - HeroGui.span(t, 0.0f, 0.4f);
        HeroGui.light(g, HeroGui.GLOW, cx, cy, 120.0f + 220.0f * HeroGui.easeOutCubic(HeroGui.span(t, 0.0f, 0.4f)), 0.0f, color, 0.85f * flash);
        wave(g, cx, cy, t, 0.06f, 0.95f, 300.0f, color);
        if (milestone) {
            wave(g, cx, cy, t, 0.4f, 1.45f, 420.0f, 0xFFFFFFFF);
            wave(g, cx, cy, t, 0.75f, 1.9f, 360.0f, color);
        }

        // das Abzeichen springt herein, die Zahl zählt hoch und hüpft
        float appear = HeroGui.span(t, 0.05f, 0.65f);
        float scale = base * (0.25f + 0.75f * HeroGui.easeOutBack(appear)) * (1.0f - 0.12f * (1.0f - out));
        float alpha = HeroGui.span(t, 0.05f, 0.25f) * out;
        float count = HeroGui.easeOutCubic(HeroGui.span(t, 0.35f, 1.0f));
        int shown = Math.round(Mth.lerp(count, (float) from, (float) to));
        float pop = t > 1.0f ? 1.0f + 0.45f * (1.0f - HeroGui.easeOutCubic(HeroGui.span(t, 1.0f, 1.35f))) : 1.0f;
        float lift = -12.0f * (1.0f - out);
        HeroGui.emblem(g, font, shown, cx, cy + lift, scale, alpha, pop, true);
        if (t > 1.0f && t < 1.45f) {
            HeroGui.light(g, HeroGui.GLOW, cx, cy + lift, 90.0f * scale, 0.0f, 0xFFFFFFFF, 0.5f * (1.0f - HeroGui.span(t, 1.0f, 1.45f)));
        }

        // Funken: sprühen nach außen, werden langsamer, fallen und funkeln
        for (Spark spark : SPARKS) {
            float age = t - 0.12f;
            if (age <= 0.0f || age > spark.life()) {
                continue;
            }
            float k = age / spark.life();
            float distance = spark.speed() * (1.0f - (float) Math.exp(-age * 2.4f)) / 2.4f * 2.0f;
            float sx = cx + Mth.cos(spark.angle()) * distance;
            float sy = cy + Mth.sin(spark.angle()) * distance + 38.0f * age * age;
            float twinkle = 0.6f + 0.4f * Mth.sin(age * 22.0f + spark.angle() * 7.0f);
            HeroGui.light(g, HeroGui.SPARKLE, sx, sy, spark.size() * (1.0f - 0.5f * k), spark.spin() * age,
                    spark.white() ? 0xFFFFFFFF : color, (1.0f - k) * twinkle * out);
        }

        // Texte darunter: die Stufe …
        float in1 = HeroGui.easeOutCubic(HeroGui.span(t, 0.45f, 0.85f));
        if (in1 > 0.0f) {
            Component title = Component.translatable("hero.kingdomsatwar.level_up.title", to);
            HeroGui.centered(g, font, title, cx, textTop + 8.0f * (1.0f - in1), ARGB.color(Math.round(255 * in1 * out), 0xFFE7A0), 2.0f);
        }
        // … und der neue Talentpunkt (alle hundert Stufen vor einem leuchtenden Band)
        float in2 = HeroGui.easeOutBack(HeroGui.span(t, 0.8f, 1.2f));
        int points = HeroLevel.pointsFor(to) - HeroLevel.pointsFor(from);
        if (in2 > 0.0f && points > 0) {
            Component line = Component.translatable(points == 1 ? "hero.kingdomsatwar.level_up.point" : "hero.kingdomsatwar.level_up.points", points,
                    Component.keybind("key.kingdomsatwar.character").copy().withStyle(ChatFormatting.GOLD));
            float s = milestone ? 1.2f : 1.0f;
            if (milestone) {
                float a = Mth.clamp(in2, 0.0f, 1.0f) * out;
                float bandW = (font.width(line) * s + 90.0f) * Mth.clamp(in2, 0.0f, 1.2f);
                float mid = textTop + 24.0f + 4.5f * s;
                HeroGui.lightRect(g, HeroGui.GLOW, cx, mid, bandW, 24.0f, color, 0.75f * a);
                HeroGui.lightRect(g, HeroGui.GLOW, cx, mid - 9.0f * s, bandW * 1.15f, 2.5f, 0xFFF2C14E, 0.85f * a);
                HeroGui.lightRect(g, HeroGui.GLOW, cx, mid + 9.0f * s, bandW * 1.15f, 2.5f, 0xFFF2C14E, 0.85f * a);
            }
            HeroGui.centered(g, font, line, cx, textTop + 24.0f, ARGB.color(Math.round(255 * Mth.clamp(in2, 0.0f, 1.0f) * out), 0xEDE3C8),
                    s * (0.85f + 0.15f * in2));
        }
        // darunter: was sich im Baum öffnet, jeder Knoten mit seinem Bild
        float y = textTop + 40.0f;
        for (int i = 0; i < Math.min(MAX_OPENED, opened.size()); i++) {
            HeroSkill skill = opened.get(i);
            float in = HeroGui.easeOutBack(HeroGui.span(t, 1.25f + 0.12f * i, 1.7f + 0.12f * i));
            if (in > 0.0f) {
                float a = Mth.clamp(in, 0.0f, 1.0f) * out;
                Component line = Component.translatable("hero.kingdomsatwar.level_up.opened", Component.translatable(skill.translationKey()));
                float w = font.width(line);
                HeroGui.light(g, HeroGui.GLOW, cx - w / 2.0f - 10.0f, y + 6.0f, 34.0f, 0.0f, skill.color(), 0.5f * a);
                g.pose().pushMatrix();
                g.pose().translate(cx - w / 2.0f - 18.0f, y - 2.0f);
                g.item(skill.icon(), 0, 0);
                g.pose().popMatrix();
                HeroGui.centered(g, font, line, cx + 2.0f, y + 2.0f, ARGB.color(Math.round(255 * a), skill.color() & 0xFFFFFF), 1.0f);
            }
            y += 16.0f;
        }
        // zuletzt: das nächste Ziel auf dem Weg (seit 1.12)
        HeroGoals.Goal goal = showGoal ? nextGoal(hero) : null;
        if (goal != null) {
            float in = HeroGui.easeOutCubic(HeroGui.span(t, 1.9f, 2.35f));
            if (in > 0.0f) {
                float a = in * out;
                Component line = Component.translatable("hero.kingdomsatwar.level_up.goal", goal.label(), goal.level());
                float w = font.width(line) * 0.85f;
                float gy = y + 4.0f + 5.0f * (1.0f - in);
                int ix = Math.round(cx - w / 2.0f - 7.0f);
                int iy = Math.round(gy - 1.0f);
                net.minecraft.world.item.ItemStack icon = goal.icon();
                if (icon != null) {
                    g.pose().pushMatrix();
                    g.pose().translate(ix - 1.0f, iy - 1.0f);
                    g.pose().scale(0.6875f, 0.6875f);
                    g.item(icon, 0, 0);
                    g.pose().popMatrix();
                } else {
                    g.blitSprite(RenderPipelines.GUI_TEXTURED, TalentTreeScreen.LOCK, ix, iy, 9, 9, ARGB.white(a));
                }
                HeroGui.centered(g, font, line, cx + 5.0f, gy, ARGB.color(Math.round(230 * a), 0xC9C0DC), 0.85f);
            }
        }
    }

    /** Das nächste Ziel über der neuen Stufe. */
    private static HeroGoals.@org.jspecify.annotations.Nullable Goal nextGoal(HeroLevel.Hero hero) {
        for (int gate : HeroGoals.gates()) {
            if (gate > to) {
                return HeroGoals.at(hero, gate);
            }
        }
        return null;
    }

    /** Wie hoch der Textblock unter dem Abzeichen wird (für den Schatten dahinter) – dieselbe Rechnung wie beim Zeichnen. */
    private static float linesHeight(List<HeroSkill> opened, HeroLevel.Hero hero) {
        float y = 40.0f + 16.0f * Math.min(MAX_OPENED, opened.size());
        if (showGoal && nextGoal(hero) != null) {
            y += 12.0f;
        }
        return y;
    }

    /** Eine Druckwelle: ein Lichtring, der zwischen {@code from} und {@code to} Sekunden auf {@code size} anwächst und verblasst. */
    private static void wave(GuiGraphicsExtractor g, float cx, float cy, float t, float from, float to, float size, int color) {
        float p = HeroGui.span(t, from, to);
        if (p <= 0.0f || p >= 1.0f) {
            return;
        }
        HeroGui.light(g, HeroGui.RING, cx, cy, 30.0f + size * HeroGui.easeOutCubic(p), 0.0f, color, 0.9f * (1.0f - p) * (1.0f - p));
    }
}
