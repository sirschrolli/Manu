package io.github.sirschrolli.kingdomsatwar.smithing;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * Der Takt am Schmiedeamboss (seit 2.2): fünf Schläge. Über die Leiste wandert ein Zeiger hin und her, für jeden Schlag liegt
 * die Zone an einer anderen Stelle – trifft man ihre Mitte, ist der Schlag {@linkplain #PERFECT meisterhaft} (zwei Punkte), sonst
 * in der Zone {@linkplain #GOOD gut} (einer), daneben {@linkplain #MISS verfehlt}. Mit jedem Schlag wird der Zeiger schneller und
 * die Zone schmaler. Aus den Punkten (höchstens zehn) folgt die {@link ForgeQuality Güte}.
 *
 * <p>Seit 1.1.2 (gewünscht: „der Balken wird nicht kleiner und es ist viel zu leicht“) schrumpft die Zone mit jedem Schlag sichtbar, und der
 * Zeiger läuft jedes Mal deutlich schneller: Beim ersten Schlag bleiben für die goldene Mitte zu beiden Seiten 88 Millisekunden, beim
 * fünften noch 18. Legendär wird ein Stück einem geübten Schmied in einem von fünf Versuchen, einem mittleren in einem von dreißig; in 1.1
 * waren es neun und vier von zehn (mit nachgestellten Spielern gerechnet: Sie treffen den Augenblick auf 30 und auf 55 Millisekunden genau).
 */
public final class ForgeRhythm {
    public static final int STRIKES = 5;
    public static final int MISS = 0;
    public static final int GOOD = 1;
    public static final int PERFECT = 2;
    /** Höchstens so viele Punkte. */
    public static final int MAX_POINTS = STRIKES * PERFECT;

    /** Je Schlag: wie schnell der Zeiger wandert (Leisten je Sekunde), halbe Breite der Zone und der goldenen Mitte. */
    private static final float[] SPEED = {0.66f, 0.79f, 0.93f, 1.08f, 1.25f};
    private static final float[] GOOD_HALF = {0.125f, 0.106f, 0.088f, 0.072f, 0.057f};
    private static final float[] PERFECT_HALF = {0.058f, 0.048f, 0.038f, 0.029f, 0.022f};

    private ForgeRhythm() {}

    private static float of(float[] table, int strike) {
        return table[Mth.clamp(strike, 0, table.length - 1)];
    }

    /** Wo die Zone für den Schlag {@code strike} liegt (0–1 auf der Leiste), aus dem Samen der Sitzung. */
    public static float zone(long seed, int strike) {
        RandomSource random = RandomSource.create(seed * 31L + strike * 977L);
        return 0.18f + random.nextFloat() * 0.64f;
    }

    /** Halbe Breite der Zone (gut). */
    public static float goodHalf(int strike) {
        return of(GOOD_HALF, strike);
    }

    /** Halbe Breite der Mitte (meisterhaft). */
    public static float perfectHalf(int strike) {
        return of(PERFECT_HALF, strike);
    }

    /** Wie schnell der Zeiger wandert (Leisten je Sekunde). */
    public static float speed(int strike) {
        return of(SPEED, strike);
    }

    /** Wo der Zeiger nach {@code seconds} steht: von links nach rechts und zurück. */
    public static float marker(float seconds, int strike) {
        float travel = seconds * speed(strike);
        float phase = travel - 2.0f * Mth.floor(travel / 2.0f);
        return phase <= 1.0f ? phase : 2.0f - phase;
    }

    /** Wie gut ein Schlag mit dem Zeiger bei {@code marker} trifft. */
    public static int rating(float marker, float zone, int strike) {
        return rating(marker, zone, strike, 1.0f);
    }

    /** Wie oben, die Zone {@code widen}-mal so breit (Schmiedekunst, {@link #widen}). */
    public static int rating(float marker, float zone, int strike, float widen) {
        float off = Math.abs(marker - zone);
        return off <= perfectHalf(strike) * widen ? PERFECT : off <= goodHalf(strike) * widen ? GOOD : MISS;
    }

    /** Schmiedekunst (Talentbaum, seit 3.6.2): um welchen Faktor die Zonen dieses Schmieds breiter sind (je Punkt 3 %). */
    public static float widen(net.minecraft.world.entity.player.Player player) {
        int rank = io.github.sirschrolli.kingdomsatwar.hero.HeroLevel.of(player).rank(io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.SMITHING);
        return 1.0f + io.github.sirschrolli.kingdomsatwar.hero.HeroSkill.SMITH_ZONE * rank;
    }

    /** Die Güte aus den Punkten aller fünf Schläge. */
    public static ForgeQuality tier(int points) {
        if (points >= MAX_POINTS) {
            return ForgeQuality.LEGENDARY;
        }
        if (points >= 8) {
            return ForgeQuality.MASTER;
        }
        if (points >= 6) {
            return ForgeQuality.FINE;
        }
        if (points >= 4) {
            return ForgeQuality.SOLID;
        }
        return ForgeQuality.NONE;
    }
}
