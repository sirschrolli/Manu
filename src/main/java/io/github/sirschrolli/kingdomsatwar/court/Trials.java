package io.github.sirschrolli.kingdomsatwar.court;

import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Worüber der Graf zu Gericht sitzt (seit 2.0): Kläger, Angeklagter und drei Zeugen, von denen er zwei hören kann. Zwei Zeugen führen zur Wahrheit; einer redet jemandem nach dem Mund, und wer
 * hinhört, merkt es ihm an. Die Texte stehen in {@code datagen/CourtLang} ({@code court.kingdomsatwar.trial.<id>…}).
 */
public final class Trials {
    /** So viele Zeugen kann er hören, ehe er urteilt. */
    public static final int QUESTIONS = 2;

    /** Die Urteile. */
    public static final int FINE = 0;
    public static final int JAIL = 1;
    public static final int MERCY = 2;
    public static final int ACQUIT = 3;
    /** So viel bringt eine Geldbuße. */
    public static final int FINE_COINS = 12;

    /** Jemand vor Gericht: sein Beruf und ob es eine Frau ist. */
    public record Who(String trade, boolean female) {}

    /**
     * @param guilty ob der Angeklagte es war
     * @param need er tat es aus Not: Härte nimmt man dem Grafen übel, Gnade rechnet man ihm hoch an
     */
    public record Trial(String id, boolean guilty, boolean need, Who accuser, Who accused, List<Who> witnesses) {}

    /** Was ein Urteil bewirkt. */
    record Effect(boolean right, int coins, int mood, int fame) {}

    public static final List<Trial> ALL = new ArrayList<>();

    private static Who m(String trade) {
        return new Who(trade, false);
    }

    private static Who f(String trade) {
        return new Who(trade, true);
    }

    private static void trial(String id, boolean guilty, boolean need, Who accuser, Who accused, Who... witnesses) {
        ALL.add(new Trial(id, guilty, need, accuser, accused, List.of(witnesses)));
    }

    static {
        trial("hens", false, false, f("farmer"), m("peasant"), m("mercenary"), m("baker"), m("farmer"));
        trial("haystack", false, false, m("farmer"), f("smith"), m("shepherd"), f("innkeeper"), m("peasant"));
        trial("scales", true, false, f("innkeeper"), m("merchant"), m("smith"), f("baker"), m("peddler"));
        trial("deer", true, true, m("lumberjack"), m("peasant"), f("peasant"), m("innkeeper"), m("butcher"));
        trial("ring", false, false, f("steward_merchant"), f("innkeeper"), m("herbalist"), f("child"), f("baker"));
        trial("brawl", false, false, m("mercenary"), m("smith"), f("innkeeper"), m("peddler"), m("fisher"));
        trial("stone", true, false, m("farmer"), f("farmer"), m("mason"), f("shepherd"), m("peasant"));
        trial("coins", false, false, m("innkeeper"), f("peddler"), m("scribe"), f("fisher"), m("butcher"));
        trial("horse", true, false, m("merchant"), m("drover"), m("smith"), f("peddler"), m("wanderer"));
        trial("soup", false, false, m("innkeeper"), f("baker"), m("child"), m("fisher"), m("baker"));
    }

    private Trials() {}

    public static @Nullable Trial of(String id) {
        for (Trial trial : ALL) {
            if (trial.id.equals(id)) {
                return trial;
            }
        }
        return null;
    }

    /** Was aus diesem Urteil wird. */
    static Effect judge(Trial trial, int verdict) {
        if (!trial.guilty) {
            return switch (verdict) {
                case ACQUIT -> new Effect(true, 0, 5, 1);
                case MERCY -> new Effect(false, 0, -1, 0);
                case FINE -> new Effect(false, 0, -4, 0);
                default -> new Effect(false, 0, -7, -1);
            };
        }
        if (trial.need) {
            return switch (verdict) {
                case MERCY -> new Effect(true, 0, 6, 1);
                case FINE -> new Effect(true, 4, -1, 0);
                case ACQUIT -> new Effect(false, 0, 1, 0);
                default -> new Effect(false, 0, -6, 0);
            };
        }
        return switch (verdict) {
            case FINE -> new Effect(true, FINE_COINS, 4, 1);
            case JAIL -> new Effect(true, 0, 3, 1);
            case MERCY -> new Effect(true, 0, 1, 0);
            default -> new Effect(false, 0, -4, 0);
        };
    }
}
