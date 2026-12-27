package io.github.sirschrolli.kingdomsatwar.smithing;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * Der Takt am Schmiedeamboss (seit 2.2): fünf Schläge. Über die Leiste wandert ein Zeiger hin und her, für jeden Schlag liegt
 * die Zone an einer anderen Stelle – trifft man ihre Mitte, ist der Schlag {@linkplain #PERFECT meisterhaft} (zwei Punkte), sonst
 * in der Zone {@linkplain #GOOD gut} (einer), daneben {@linkplain #MISS verfehlt}. Mit jedem Schlag wird der Zeiger schneller und
 * die Zone schmaler. Aus den Punkten (höchstens zehn) folgt die {@link ForgeQuality Güte}.
 *
 * <p>Seit 1.1 wandert der Zeiger gemächlicher, und die goldene Mitte ist doppelt so breit: Vorher blieben beim fünften Schlag zu beiden
 * Seiten dreizehn Millisekunden Spielraum, und ein mittlerer Spieler schaffte ein legendäres Stück in einem von dreihundert Versuchen.
 * Jetzt sind es gut vier von zehn, ein geübter schafft neun (mit nachgestellten Spielern gerechnet).
 */
public final class ForgeRhythm {
    public static final int STRIKES = 5;
    public static final int MISS = 0;
    public static final int GOOD = 1;
    public static final int PERFECT = 2;
    /** Höchstens so viele Punkte. */
    public static final int MAX_POINTS = STRIKES * PERFECT;

    private ForgeRhythm() {}

    /** Wo die Zone für den Schlag {@code strike} liegt (0–1 auf der Leiste), aus dem Samen der Sitzung. */
    public static float zone(long seed, int strike) {
        RandomSource random = RandomSource.create(seed * 31L + strike * 977L);
        return 0.18f + random.nextFloat() * 0.64f;
    }

    /** Halbe Breite der Zone (gut). */
    public static float goodHalf(int strike) {
        return 0.13f - strike * 0.007f;
    }

    /** Halbe Breite der Mitte (meisterhaft). */
    public static float perfectHalf(int strike) {
        return 0.068f - strike * 0.002f;
    }

    /** Wie schnell der Zeiger wandert (Leisten je Sekunde). */
    public static float speed(int strike) {
        return 0.6f + strike * 0.1f;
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
