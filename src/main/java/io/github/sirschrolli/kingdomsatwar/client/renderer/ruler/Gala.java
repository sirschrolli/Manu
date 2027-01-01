package io.github.sirschrolli.kingdomsatwar.client.renderer.ruler;

import io.github.sirschrolli.kingdomsatwar.war.Realm;
import io.github.sirschrolli.kingdomsatwar.war.RulerHead;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Die Herrscher im Festkleid (auf dem Hofball, seit 2.0): dasselbe Gesicht, dasselbe Haar und derselbe Bart wie auf ihrem Thron, soweit der Kleiderschrank der Leute sie kennt, dazu die Farben
 * ihres Reichs. Wer sie begleitet, trägt dieselben Farben, hat aber ein Gesicht wie andere Leute auch.
 */
record Gala(Realm realm, TroopLook look, String skin, String hair, String eye, boolean own) {
    /** Was man von einem Herrscher auch ohne Rüstung wiedererkennt. */
    private record Person(String face, String hair, @Nullable String beard, String skin, String colour, String eye) {}

    /** Die vier großen Herrscher (ihre Erben sehen aus wie andere Herrscher). */
    private static final Map<String, Person> GREAT = Map.of(
            "eisenmark", new Person("m7", "long", "long", "fair", "grey", "blue"),
            "rabenstein", new Person("f2", "long", null, "pale", "black", "amber"),
            "dornfels", new Person("m1", "curls", "stache", "tan", "chestnut", "brown"),
            "silberau", new Person("m8", "long", null, "pale", "white", "green"));
    /** Gesichter, die nur Herrscher haben, und welches aus dem Kleiderschrank ihnen am nächsten kommt. */
    private static final Map<String, String> FACES = Map.of("m4", "m8", "m5", "m7", "m9", "m2", "f3", "f1", "f4", "f2", "f5", "f1");
    private static final Map<String, String> HAIR = Map.of("braids", "tail", "bun", "tail");

    /** {@code garb}: Kennung des Herrschers und dahinter „|r“ (er selbst) oder „|c“ (wer ihn begleitet). */
    static Gala of(String garb, String role, boolean female, int number, @Nullable String tool, String moves) {
        int bar = garb.lastIndexOf('|');
        RulerHead head = RulerHead.byKey(garb.substring(0, Math.max(0, bar)));
        if (garb.endsWith("|r")) {
            Person who = GREAT.get(head.realm().id());
            if (!head.great() || who == null) {
                LordTraits traits = LordTraits.of(head);
                who = new Person(traits.face(), traits.hair(), traits.beard(), traits.color("skin"), traits.color("hair"), traits.color("eye"));
            }
            String beard = who.beard != null && !TroopData.BEARD.contains(who.beard) ? "full" : who.beard;
            return new Gala(head.realm(), TroopLook.dignitary(role, female, number, FACES.getOrDefault(who.face, who.face), HAIR.getOrDefault(who.hair, who.hair), beard, tool, moves), who.skin, who.colour,
                    who.eye, true);
        }
        TroopLook look = TroopLook.civil(role, female, garb.hashCode(), tool, false, moves);
        List<String> people = TroopData.PEOPLE.get(look.people());
        return new Gala(head.realm(), look, people.get(0), people.get(1), people.get(2), false);
    }

    void dress(TroopRenderState state) {
        state.gear = TroopTextures.festive(this.realm, "gear");
        state.badges = TroopTextures.festive(this.realm, "civil");
        state.folk = this.own ? TroopTextures.noble(this.skin, this.hair, this.eye) : TroopTextures.folk(this.look.people());
    }
}
