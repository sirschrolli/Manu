package io.github.sirschrolli.kingdomsatwar.client.kitchen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

/** Was auf jeder Bühne gleich aussieht (2.0): das Messrohr der Punkte, die Leiste der Zeit, der Garkreis, Sterne und die Worte, die aufsteigen. */
final class StageUi {
    private StageUi() {}

    /** Die Farben der Güte: grau, grün, golden, violett. */
    static int quality(float points) {
        return points >= 90.0f ? 0xFFF07CFF : points >= 70.0f ? 0xFFFFB640 : points >= 45.0f ? 0xFF7CDC6C : 0xFFC8C8C8;
    }

    /** Das Messrohr mit der Mitte bei {@code x}, {@code y}: so gut lief es bisher (0–1), mit den Marken gut, köstlich und meisterhaft. */
    static void meter(GuiGraphicsExtractor g, Font font, float x, float y, float value) {
        StageArt.UI_METER.at(g, x, y);
        float v = Mth.clamp(value, 0.0f, 1.0f);
        int color = quality(v * 100.0f);
        column(g, x, y, v, color);
        for (int mark : new int[] {45, 70, 90}) {
            float my = y + 46.0f - 92.0f * mark / 100.0f;
            line(g, x - 4.5f, my, x + 4.5f, my + 0.5f, 0xB0FFFFFF);
        }
        g.centeredText(font, Component.literal(Integer.toString(Math.round(v * 100.0f))), Math.round(x), Math.round(y + 56), 0xFFF0DCB4);
    }

    /** Dasselbe Rohr als Anzeige (Tempo, Druck): der Stand und das grüne Feld, in dem er bleiben soll. */
    static void gauge(GuiGraphicsExtractor g, float x, float y, float value, float zone, float half, boolean right) {
        StageArt.UI_METER.at(g, x, y);
        float lo = Mth.clamp(zone - half, 0.0f, 1.0f);
        float hi = Mth.clamp(zone + half, 0.0f, 1.0f);
        line(g, x - 4.5f, y + 46.0f - 92.0f * hi, x + 4.5f, y + 46.0f - 92.0f * lo, right ? 0xD070DC70 : 0x9058A858);
        float my = y + 46.0f - 92.0f * Mth.clamp(value, 0.0f, 1.0f);
        line(g, x - 6.5f, my - 1.5f, x + 6.5f, my + 1.5f, 0xFF20140C);
        line(g, x - 6.0f, my - 1.0f, x + 6.0f, my + 1.0f, right ? 0xFFFFF2C0 : 0xFFFFC070);
    }

    private static void column(GuiGraphicsExtractor g, float x, float y, float v, int color) {
        float top = y + 46.0f - 92.0f * v;
        line(g, x - 4.5f, top, x + 4.5f, y + 46.0f, color);
        line(g, x - 4.5f, top, x - 2.5f, y + 46.0f, ARGB.color(90, 255, 255, 255));
        line(g, x + 2.5f, top, x + 4.5f, y + 46.0f, ARGB.color(70, 0, 0, 0));
    }

    /** Ein Rechteck auf halbe Punkte genau. */
    static void line(GuiGraphicsExtractor g, float x0, float y0, float x1, float y1, int argb) {
        g.pose().pushMatrix();
        g.pose().scale(0.5f, 0.5f);
        g.fill(Math.round(x0 * 2), Math.round(y0 * 2), Math.max(Math.round(x0 * 2) + 1, Math.round(x1 * 2)), Math.max(Math.round(y0 * 2) + 1, Math.round(y1 * 2)), argb);
        g.pose().popMatrix();
    }

    /** Die Leiste der Zeit (Mitte bei {@code x}, {@code y}): wie viel noch übrig ist (0–1). */
    static void time(GuiGraphicsExtractor g, float x, float y, float left) {
        StageArt.UI_TIME.at(g, x, y);
        float v = Mth.clamp(left, 0.0f, 1.0f);
        line(g, x - 92.0f, y - 1.0f, x - 92.0f + 184.0f * v, y + 1.0f, v < 0.2f ? 0xFFF08048 : 0xFFF0C868);
    }

    /** Ein Stern nach Punkten: golden, silbern, bronzen oder leer; {@code active}: Der pulsiert gerade. */
    static void star(GuiGraphicsExtractor g, float x, float y, int points, boolean active, float time) {
        StageSprite star = points >= 90 ? StageArt.UI_STAR_GOLD : points >= 60 ? StageArt.UI_STAR_SILVER : points > 0 ? StageArt.UI_STAR_BRONZE : StageArt.UI_STAR_EMPTY;
        float scale = active ? 0.62f + 0.06f * Mth.sin(time * 7.0f) : 0.55f;
        star.at(g, x, y, scale, 0.0f, points < 0 && !active ? 0xB0FFFFFF : 0xFFFFFFFF);
    }

    /** Der Garkreis um eine Stelle: so weit ist es (0–1,2), und wo es genau richtig ist. */
    static void ring(GuiGraphicsExtractor g, float x, float y, float scale, float done, float zone, float half) {
        for (int i = 0; i < 24; i++) {
            float at = (i + 0.5f) / 24.0f * 1.2f;
            boolean golden = Math.abs(at - zone) <= half;
            int color;
            if (at <= done) {
                color = golden ? 0xFFFFD24A : at < zone ? 0xFFF4DCB8 : 0xFFD8482C;
            } else {
                color = golden ? 0xC0C89A28 : 0x90201410;
            }
            StageArt.UI_RING.at(g, x, y, scale, (i + 0.5f) * Mth.TWO_PI / 24.0f, color);
        }
    }

    /** Ein Wort, das nach oben steigt und verblasst ({@code age}: Sekunden). */
    static void rise(GuiGraphicsExtractor g, Font font, Component text, float x, float y, int color, float age) {
        float life = 0.9f;
        if (age >= life) {
            return;
        }
        int alpha = Math.round(255 * Mth.clamp((life - age) / 0.45f, 0.0f, 1.0f));
        if (alpha < 8) {
            return;
        }
        g.centeredText(font, text, Math.round(x), Math.round(y - age * 14.0f), ARGB.color(alpha, color));
    }

    /** Weich von 0 nach 1 zwischen {@code lo} und {@code hi}. */
    static float smooth(float lo, float hi, float v) {
        float t = Mth.clamp((v - lo) / (hi - lo), 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }

    static int white(float alpha) {
        return ARGB.color(Math.round(255 * Mth.clamp(alpha, 0.0f, 1.0f)), 255, 255, 255);
    }
}
