package io.github.sirschrolli.kingdomsatwar.war.captain;

import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Die Eigenart eines Hauptmanns (Teil 10): Sie steckt schon in seinem Beinamen („Wulfram der Fuchs“) und bestimmt, wie er seine Leute führt. */
public enum Quirk {
    /** Der Wall: Seine Reihe steht dicht, wer darin steht, steckt weniger ein. */
    WALL("wall"),
    /** Der Fuchs: Er greift nie von vorn an. */
    FOX("fox"),
    /** Die Fackel: Seine Schützen schießen mit Feuer. */
    TORCH("torch"),
    /** Der Bär: hart im Nehmen und immer vorneweg. */
    BEAR("bear"),
    /** Das Falkenauge: eine Salve nach der anderen. */
    HAWK("hawk"),
    /** Der Hundemeister: Zwei Kriegshunde weichen ihm nicht von der Seite. */
    HOUNDS("hounds"),
    /** Der Eiserne: Solange er steht, flieht keiner seiner Leute. */
    IRON("iron"),
    /** Der Feldscher: Hinter seiner Reihe werden Wunden verbunden. */
    LEECH("leech"),
    /** Die Klinge: Er fordert zum Zweikampf, seine Leute bilden den Kreis. */
    DUEL("duel"),
    /** Der Rufer: Bläst er ins Horn, kommt Verstärkung. */
    HORN("horn");

    private final String id;

    Quirk(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    /** Der Beiname: „der Fuchs“, „die Füchsin“. */
    public Component epithet(boolean female) {
        return Component.translatable("captain.kingdomsatwar.quirk." + this.id + (female ? ".her" : ".his"));
    }

    /** Was er damit anstellt, in einem Satz. */
    public Component description() {
        return Component.translatable("captain.kingdomsatwar.quirk." + this.id + ".desc");
    }

    public static @Nullable Quirk byId(String id) {
        for (Quirk quirk : values()) {
            if (quirk.id.equals(id)) {
                return quirk;
            }
        }
        return null;
    }
}
