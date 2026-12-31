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
    /** Die Tasten des Spielers an diesem Bildschirm (der Client trägt das beim Start ein; auf einem Server ohne Bildschirm bleibt es leer). */
    public static java.util.function.Function<Player, net.minecraft.world.entity.player.Input> screen = player -> net.minecraft.world.entity.player.Input.EMPTY;

    private RiderInput() {}

    /** Alles, was der Reiter gerade drückt. */
    public static net.minecraft.world.entity.player.Input keys(Player rider) {
        return rider instanceof ServerPlayer server ? server.getLastClientInput() : screen.apply(rider);
    }

    /** Hält der Reiter die Sprungtaste? */
    public static boolean jumping(Player rider) {
        return rider instanceof ServerPlayer server ? server.getLastClientInput().jump() : rider.isJumping();
    }
}
