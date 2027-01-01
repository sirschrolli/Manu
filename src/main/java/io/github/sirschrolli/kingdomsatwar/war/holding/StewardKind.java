package io.github.sirschrolli.kingdomsatwar.war.holding;

import net.minecraft.util.Mth;

/**
 * Wer eine eroberte Burg für ihren neuen Herrn verwaltet (seit 2.0, Teil 10): vier Leute mit je einer Stärke und einer Schwäche – und der alte Herrscher, wenn er begnadigt wurde. Der
 * kennt Land und Leute wie kein anderer, aber ob er seinen Schwur hält, hängt von seinem Wesen ab.
 */
public enum StewardKind {
    /** Holt mehr aus dem Land heraus, und das spüren die Leute. */
    MERCHANT("merchant", 1.45f, -1, 3),
    /** Hält die Burg fest in der Hand: billigere und mehr Burgmannen, selten ein Aufstand. */
    KNIGHT("knight", 1.0f, -1, 3),
    /** Einer von ihnen: Die Leute mögen ihn, aber er drückt beide Augen zu. */
    ELDER("elder", 0.8f, 3, 1),
    /** Bessert jeden Tag die Mauern aus. */
    BUILDER("builder", 1.0f, 0, 2),
    /** Der alte Herrscher selbst. */
    LORD("lord", 1.7f, 1, 0);

    private static final StewardKind[] VALUES = values();

    private final String id;
    private final float yield;
    private final int mood;
    private final int wage;

    StewardKind(String id, float yield, int mood, int wage) {
        this.id = id;
        this.yield = yield;
        this.mood = mood;
        this.wage = wage;
    }

    public String id() {
        return this.id;
    }

    /** Wie viel er aus dem Land holt (1: wie gewöhnlich). */
    public float yield() {
        return this.yield;
    }

    /** Was er jeden Tag mit der Stimmung macht. */
    public int mood() {
        return this.mood;
    }

    /** Sein Lohn am Tag (Bronze). */
    public int wage() {
        return this.wage;
    }

    public static StewardKind byNumber(int number) {
        return VALUES[Mth.clamp(number, 0, VALUES.length - 1)];
    }
}
