package io.github.sirschrolli.kingdomsatwar.rules;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.group.Lobby;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Freigang für die Luft: Ein eigener Server wirft jeden hinaus, der gut vier Sekunden in der Luft ist, ohne zu fallen („Fliegen ist auf
 * diesem Server nicht aktiviert“) – es sei denn, in seinen Einstellungen steht {@code allow-flight=true}. Im Einzelspieler gilt das nie.
 * Hält die Mod selbst jemanden in der Luft, zählt der Server deshalb nicht mit:
 * <ul>
 *     <li>im Warteraum und beim Intro danach ({@link Lobby#safe}): Wer mitten in der Luft wiederkommt, steht dort still;</li>
 *     <li>solange die Schwerkraft (fast) aufgehoben ist: Schwebe- und Hebekristalle, Schrollis Zeitstopp. Das Spiel selbst zählt dabei
 *     weiter und wirft einen in dem Augenblick hinaus, in dem die Schwerkraft wiederkehrt – etwa oben am Ende einer Hebesäule;</li>
 *     <li>wenn ihn eben etwas gestoßen hat (Wirbelwinde, Fontänen, die Griffe der Bosse).</li>
 * </ul>
 * Fliegende Reittiere melden sich selbst ({@code isFlyingVehicle}), und das Gleiten mit Schwingen erlaubt das Spiel ohnehin.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class AirPass {
    /** Unter so wenig Schwerkraft (der Hälfte der üblichen) schwebt man. */
    public static final double LIGHT = 0.04;

    private AirPass() {}

    /** Der Spieler tickt, bevor der Server nachsieht, wie lange er schon in der Luft ist. */
    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.connection != null && excused(player)) {
            player.connection.resetFlyingTicks();
        }
    }

    /** Hält gerade die Mod ihn (oder worauf er sitzt) in der Luft? */
    public static boolean excused(ServerPlayer player) {
        Entity root = player.getRootVehicle();
        return Lobby.safe(player) || root.getGravity() < LIGHT || root.needsSync;
    }
}
