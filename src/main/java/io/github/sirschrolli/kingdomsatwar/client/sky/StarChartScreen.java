package io.github.sirschrolli.kingdomsatwar.client.sky;

import io.github.sirschrolli.kingdomsatwar.client.gui.UiMotion;
import io.github.sirschrolli.kingdomsatwar.client.hero.HeroGui;
import io.github.sirschrolli.kingdomsatwar.registry.Starlore;
import io.github.sirschrolli.kingdomsatwar.sky.Constellation;
import io.github.sirschrolli.kingdomsatwar.sky.Stargazing;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * Die Sternkarte (seit 3.6.4): ein Nachthimmel von abends (links) bis morgens (rechts), oben Norden, unten Süden – darauf alle Sternbilder
 * (seit 3.7.3 achtzehn), wo sie am höchsten stehen. Gefundene leuchten in ihrer Farbe, mit Linien, Namen und Segen; die anderen sind nur
 * blasse Punkte mit einem Fragezeichen. Die Sternbilder dieser Nacht tragen einen goldenen Stern vor dem Namen und einen sanften Schein;
 * unten steht, welche heute Nacht am Himmel stehen und welches einen in dieser Nacht gesegnet hat.
 */
public class StarChartScreen extends Screen {
    /** Abends links, morgens rechts: der Sternenwinkel am linken und rechten Rand. */
    private static final float HOUR_FROM = 104.0f;
    private static final float HOUR_TO = 256.0f;
    /** Norden oben, Süden unten: die Neigung am oberen und unteren Rand (unten mehr Platz für die Namen). */
    private static final float TILT_FROM = -56.0f;
    private static final float TILT_TO = 66.0f;
    private static final int GOLD = 0xFFF2C14E;

    private int left;
    private int top;
    private int width0;
    private int height0;
    private long openedAt;

    public StarChartScreen() {
        super(Component.translatable("gui.kingdomsatwar.star_chart.title"));
    }

    @Override
    protected void init() {
        this.width0 = Mth.clamp(this.width - 20, 280, 460);
        this.height0 = Mth.clamp(this.height - 16, 200, 300);
        this.left = (this.width - this.width0) / 2;
        this.top = (this.height - this.height0) / 2;
        if (this.openedAt == 0L) {
            this.openedAt = Util.getMillis();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- das Himmelsfeld
    private int skyX0() {
        return this.left + 14;
    }

    private int skyY0() {
        return this.top + 34;
    }

    private int skyX1() {
        return this.left + this.width0 - 14;
    }

    private int skyY1() {
        return this.top + this.height0 - 40;
    }

    /** Wo ein Sternbild auf der Karte steht (Mitte). */
    private float[] place(Constellation c) {
        float x = Mth.lerp((c.hour() - HOUR_FROM) / (HOUR_TO - HOUR_FROM), this.skyX0(), this.skyX1());
        float y = Mth.lerp((c.tilt() - TILT_FROM) / (TILT_TO - TILT_FROM), this.skyY0(), this.skyY1());
        return new float[] {x, y};
    }

    /** Wo ein Sternbild auf der Karte steht (für die Vorführung: die Maus darauf). */
    public float[] centerOf(Constellation c) {
        return this.place(c);
    }

    /** Grad im Bild in Punkte auf der Karte (so klein, dass achtzehn nebeneinander Platz haben). */
    private float scale() {
        return Math.max(0.9f, Math.min((this.skyX1() - this.skyX0()) / 270.0f, (this.skyY1() - this.skyY0()) / 131.0f));
    }

    private float age() {
        return (Util.getMillis() - this.openedAt) / 1000.0f;
    }

    // ---- Zeichnen

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        super.extractBackground(g, mouseX, mouseY, a);
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        g.blitSprite(RenderPipelines.GUI_TEXTURED, HeroGui.PANEL, this.left, this.top, this.width0, this.height0);
        int x0 = this.skyX0();
        int y0 = this.skyY0();
        int x1 = this.skyX1();
        int y1 = this.skyY1();
        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0xFF07060B);
        g.fillGradient(x0, y0, x1, y1, 0xFF0E1430, 0xFF080A18);
        g.enableScissor(x0, y0, x1, y1);
        float time = HeroGui.seconds();
        int w = x1 - x0;
        int h = y1 - y0;
        for (int i = 0; i < 140; i++) {
            float sx = x0 + (i * 137.31f % w);
            float sy = y0 + (i * 71.77f % h);
            float k = 0.18f + 0.2f * Mth.sin(time * (0.4f + i % 5 * 0.25f) + i);
            int c = i % 7 == 0 ? 0xFFE8D0 : i % 5 == 0 ? 0xC8D8FF : 0xD8D0F0;
            g.fill(Math.round(sx), Math.round(sy), Math.round(sx) + 1, Math.round(sy) + 1, ARGB.color(Math.round(255 * k), c));
        }
        // die Milchstraße: ein zarter Schimmer quer über die Karte
        for (int k = 0; k < 9; k++) {
            float t = k / 8.0f;
            HeroGui.light(g, HeroGui.GLOW, Mth.lerp(t, x0, x1), Mth.lerp(t, y1 - h * 0.2f, y0 + h * 0.25f), 90.0f, 0.0f, 0xFFB8C0FF, 0.05f);
        }
        g.disableScissor();
        UiMotion.end(g);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        UiMotion.begin(g, this.openedAt, this.width / 2.0f, this.height / 2.0f);
        try {
            if (this.minecraft.player != null) {
                Stargazing.Stargazer gazer = this.minecraft.player.getData(Starlore.STARGAZER);
                this.drawHeader(g, gazer);
                Constellation hovered = this.drawSky(g, gazer, mouseX, mouseY);
                this.drawFooter(g, gazer);
                if (hovered != null) {
                    g.setTooltipForNextFrame(this.font, this.tooltip(gazer, hovered), Optional.empty(), mouseX, mouseY);
                }
            }
            super.extractRenderState(g, mouseX, mouseY, a);
        } finally {
            UiMotion.end(g);
        }
    }

    private void drawHeader(GuiGraphicsExtractor g, Stargazing.Stargazer gazer) {
        int x = this.left + 16;
        int y = this.top + 12;
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(1.3f, 1.3f);
        g.text(this.font, this.title, 1, 1, HeroGui.SHADOW, false);
        g.text(this.font, this.title, 0, 0, 0xFFFFE7A0, false);
        g.pose().popMatrix();
        Component count = Component.translatable("gui.kingdomsatwar.star_chart.count", gazer.count(), Constellation.values().length);
        int cx = this.left + this.width0 - 16 - this.font.width(count);
        HeroGui.text(g, this.font, count, cx, y + 3, gazer.count() == Constellation.values().length ? GOLD : HeroGui.MUTED);
    }

    /** Die Sternbilder auf der Karte; gibt das unter der Maus zurück. */
    private @Nullable Constellation drawSky(GuiGraphicsExtractor g, Stargazing.Stargazer gazer, int mouseX, int mouseY) {
        float s = this.scale();
        float time = HeroGui.seconds();
        float grow = HeroGui.easeOutCubic(Mth.clamp(this.age() / 0.6f, 0.0f, 1.0f));
        Constellation hovered = null;
        // die Stunden am unteren Rand
        int y1 = this.skyY1();
        for (int hour : new int[] {20, 22, 0, 2, 4}) {
            float angle = Math.floorMod(hour - 12, 24) * 15.0f;
            float x = Mth.lerp((angle - HOUR_FROM) / (HOUR_TO - HOUR_FROM), this.skyX0(), this.skyX1());
            g.fill(Math.round(x), y1 - 3, Math.round(x) + 1, y1, 0x60B8C0FF);
            Component label = Component.translatable("gui.kingdomsatwar.star_chart.hour", hour);
            HeroGui.centered(g, this.font, label, x, y1 + 3, HeroGui.MUTED, 0.75f);
        }
        g.enableScissor(this.skyX0(), this.skyY0(), this.skyX1(), this.skyY1());
        // die Himmelsrichtungen am linken Rand
        g.pose().pushMatrix();
        g.pose().translate(this.skyX0() + 4, this.skyY0() + 4);
        g.pose().scale(0.7f, 0.7f);
        g.text(this.font, Component.translatable("gui.kingdomsatwar.star_chart.north"), 0, 0, 0xFF5E6A9A, false);
        g.text(this.font, Component.translatable("gui.kingdomsatwar.star_chart.south"), 0,
                Math.round((this.skyY1() - this.skyY0() - 8 - 9 * 0.7f) / 0.7f), 0xFF5E6A9A, false);
        g.pose().popMatrix();
        int sky = ConstellationSky.tonight();
        for (Constellation c : Constellation.values()) {
            float[] at = this.place(c);
            boolean known = gazer.has(c);
            boolean up = (sky & c.bit()) != 0;
            float[][] stars = c.stars();
            float minX = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE;
            float minY = Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            float[][] pts = new float[stars.length][];
            for (int i = 0; i < stars.length; i++) {
                pts[i] = new float[] {at[0] + stars[i][0] * s * grow, at[1] - stars[i][1] * s * grow};
                minX = Math.min(minX, pts[i][0]);
                maxX = Math.max(maxX, pts[i][0]);
                minY = Math.min(minY, pts[i][1]);
                maxY = Math.max(maxY, pts[i][1]);
            }
            boolean over = mouseX >= minX - 6 && mouseX <= maxX + 6 && mouseY >= minY - 6 && mouseY <= maxY + 6;
            if (over) {
                hovered = c;
            }
            float lit = over ? 1.0f : 0.0f;
            if (up) {
                // heute Nacht am Himmel: ein sanft pulsierender Schein hinter dem ganzen Bild
                float pulse = 0.5f + 0.5f * Mth.sin(time * 2.2f + c.ordinal());
                HeroGui.light(g, HeroGui.GLOW, (minX + maxX) / 2.0f, (minY + maxY) / 2.0f, 34.0f + (maxX - minX) * 1.6f, 0.0f,
                        known ? c.color() : 0xFFE8DCB0, 0.14f + 0.1f * pulse);
            }
            if (known) {
                HeroGui.light(g, HeroGui.GLOW, at[0], at[1], 70.0f * s, 0.0f, c.color(), 0.1f + 0.08f * lit);
                for (int[] line : c.lines()) {
                    this.line(g, pts[line[0]][0], pts[line[0]][1], pts[line[1]][0], pts[line[1]][1], ARGB.color(Math.round(150 + 80 * lit),
                            c.color()));
                }
            }
            for (int i = 0; i < pts.length; i++) {
                float twinkle = 0.75f + 0.25f * Mth.sin(time * 2.0f + i * 1.7f + c.ordinal());
                if (known) {
                    HeroGui.light(g, HeroGui.GLOW, pts[i][0], pts[i][1], (i % 3 == 0 ? 11.0f : 8.0f), 0.0f, c.color(), 0.55f * twinkle);
                    g.fill(Math.round(pts[i][0]) - 1, Math.round(pts[i][1]), Math.round(pts[i][0]) + 2, Math.round(pts[i][1]) + 1, 0xFFFFFFFF);
                    g.fill(Math.round(pts[i][0]), Math.round(pts[i][1]) - 1, Math.round(pts[i][0]) + 1, Math.round(pts[i][1]) + 2, 0xFFFFFFFF);
                } else {
                    // unbekannt: ein blasser Punkt mit einem Hauch Schein – man sieht, dass dort etwas ist
                    HeroGui.light(g, HeroGui.GLOW, pts[i][0], pts[i][1], 7.0f, 0.0f, 0xFFB8C0E8, (over ? 0.4f : 0.22f) * twinkle);
                    g.fill(Math.round(pts[i][0]), Math.round(pts[i][1]), Math.round(pts[i][0]) + 1, Math.round(pts[i][1]) + 1,
                            ARGB.color(Math.round((over ? 240 : 185) * twinkle), 0xD8D8F0));
                }
            }
            // der Name darunter (unbekannt: ein Fragezeichen); vor denen dieser Nacht ein goldener Stern
            Component name = known ? c.displayName() : Component.literal("?");
            if (up) {
                name = Component.literal("✦ ").withColor(GOLD).append(name);
            }
            HeroGui.centered(g, this.font, name, at[0], maxY + 4, known ? ARGB.color(255, c.color()) : up ? 0xFFD8D0E8 : 0xFF8A84A6, 0.75f);
        }
        g.disableScissor();
        return hovered;
    }

    /** Eine zarte Linie zwischen zwei Sternen (aus kleinen Punkten, an den Enden gekürzt). */
    private void line(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int color) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 4.0f) {
            return;
        }
        int steps = Math.round(len);
        for (int k = 2; k <= steps - 2; k++) {
            float t = k / (float) steps;
            int px = Math.round(x0 + dx * t);
            int py = Math.round(y0 + dy * t);
            g.fill(px, py, px + 1, py + 1, ARGB.color(Math.round(ARGB.alpha(color) * 0.55f), color));
        }
    }

    /**
     * Unten: Hat ihn heute Nacht schon ein Sternbild gesegnet, steht das oben und darunter, welche am Himmel stehen; sonst oben, welche am
     * Himmel stehen, und darunter, wie man sie findet.
     */
    private void drawFooter(GuiGraphicsExtractor g, Stargazing.Stargazer gazer) {
        long night = Stargazing.night(this.minecraft.level);
        Constellation tonight = gazer.blessedBy(night);
        Component sky = this.skyLine(gazer);
        Component first = tonight != null
                ? Component.translatable("gui.kingdomsatwar.star_chart.tonight", tonight.displayName(),
                        Component.translatable(tonight.blessing().value().getDescriptionId())).withColor(tonight.color())
                : sky;
        HeroGui.centered(g, this.font, first, this.left + this.width0 / 2.0f, this.top + this.height0 - 26, HeroGui.TEXT, 0.85f);
        Component second = tonight != null ? sky : Component.translatable("gui.kingdomsatwar.star_chart.hint");
        List<FormattedCharSequence> split = this.font.split(second, Math.round((this.width0 - 40) / 0.7f));
        if (!split.isEmpty()) {
            g.pose().pushMatrix();
            g.pose().translate(this.left + this.width0 / 2.0f, this.top + this.height0 - 15);
            g.pose().scale(0.7f, 0.7f);
            g.text(this.font, split.getFirst(), -this.font.width(split.getFirst()) / 2, 0, HeroGui.MUTED, false);
            g.pose().popMatrix();
        }
    }

    /** „Heute Nacht am Himmel: Wal und ein unbekanntes Sternbild“ – oder: heute Nacht keins. */
    private Component skyLine(Stargazing.Stargazer gazer) {
        List<Constellation> up = Stargazing.of(ConstellationSky.tonight());
        if (up.isEmpty()) {
            return Component.translatable("gui.kingdomsatwar.star_chart.sky_none").withStyle(ChatFormatting.GRAY);
        }
        if (up.size() > 1 && up.stream().noneMatch(gazer::has)) {
            return Component.translatable("gui.kingdomsatwar.star_chart.sky_two_unknown");
        }
        List<Component> names = new ArrayList<>();
        for (Constellation c : up) {
            names.add(gazer.has(c) ? c.displayName().withColor(c.color())
                    : Component.translatable("gui.kingdomsatwar.star_chart.sky_unknown").withColor(0xFFD8D0E8));
        }
        return names.size() == 1 ? Component.translatable("gui.kingdomsatwar.star_chart.sky_one", names.getFirst())
                : Component.translatable("gui.kingdomsatwar.star_chart.sky_two", names.get(0), names.get(1));
    }

    private List<Component> tooltip(Stargazing.Stargazer gazer, Constellation c) {
        List<Component> lines = new ArrayList<>();
        boolean known = gazer.has(c);
        lines.add(known ? c.displayName().withColor(c.color()) : Component.translatable("gui.kingdomsatwar.star_chart.unknown")
                .withStyle(ChatFormatting.GRAY));
        if (known) {
            lines.add(Component.translatable("gui.kingdomsatwar.constellation.blessing",
                    Component.translatable(c.blessing().value().getDescriptionId())).withStyle(ChatFormatting.BLUE));
        }
        lines.add(Component.translatable("gui.kingdomsatwar.star_chart.best", c.bestHour()).withStyle(ChatFormatting.GRAY));
        boolean up = (ConstellationSky.tonight() & c.bit()) != 0;
        lines.add(up ? Component.translatable("gui.kingdomsatwar.star_chart.up").withColor(GOLD)
                : Component.translatable("gui.kingdomsatwar.star_chart.down").withStyle(ChatFormatting.DARK_GRAY));
        if (!known) {
            lines.add(Component.translatable("gui.kingdomsatwar.star_chart.find").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
        return lines;
    }
}
