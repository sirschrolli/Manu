package io.github.sirschrolli.kingdomsatwar.entity;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Was der Reiter eines fliegenden Reittiers gerade drückt (seit 2.5.3). Auf dem Client sind das die Tasten des Spielers; auf dem
 * Server springt ein Spieler nie ({@link Player#isJumping()} bleibt dort falsch) – dort zählt die Eingabe, die sein Client zuletzt
 * gemeldet hat. Nur so weiß auch der Server, wann ein Drache oder Greif abhebt (sonst flöge er nur auf dem Client, und ein Server
 * ohne „allow-flight“ würfe den Reiter nach vier Sekunden in der Luft hinaus).
 */
public final class RiderInput {
    private RiderInput() {}

    /** Hält der Reiter die Sprungtaste? */
    public static boolean jumping(Player rider) {
        return rider instanceof ServerPlayer server ? server.getLastClientInput().jump() : rider.isJumping();
    }
}
