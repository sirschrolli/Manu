package io.github.sirschrolli.kingdomsatwar.entity.realm.troop;

import net.minecraft.world.phys.Vec3;

/**
 * Ein Befehl des Hauptmanns an einen seiner Leute (seit 2.0). Ohne Befehl kämpft jeder, wie er es für richtig hält.
 *
 * @param kind  was zu tun ist
 * @param place wohin
 * @param yaw   wohin er dort blickt (Grad)
 * @param until bis dahin (Spielzeit) gilt der Befehl; bei einer Salve: der Augenblick, in dem alle loslassen
 * @param wall  er steht vorn und hält den Schild
 */
public record TroopOrder(Kind kind, Vec3 place, float yaw, long until, boolean wall) {
    public enum Kind {
        /** Auf seinen Platz in der Aufstellung und ihn halten (die Aufstellung kann vorrücken). */
        FORM,
        /** An seinem Platz: gemeinsam schießen, wenn der Hauptmann es sagt. */
        VOLLEY,
        /** Um den Feind herum und von der Seite angreifen. */
        FLANK,
        /** Zurück zum Sammelpunkt. */
        RETREAT,
        /** Nur weg (Teil 10): Er rennt um sein Leben und wehrt sich nicht. */
        FLEE,
        /** Dorthin, was auch geschieht. */
        GO,
        /** Im Kreis um einen Zweikampf stehen und zusehen. */
        RING,
        /** Sturm in einer Feldschlacht: Die ganze Reihe läuft gleich schnell auf ihren Platz zu, bis sie auf den Feind trifft. */
        STORM
    }
}
