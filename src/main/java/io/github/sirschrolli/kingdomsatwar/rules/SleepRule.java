package io.github.sirschrolli.kingdomsatwar.rules;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Schlafen im Mehrspieler (seit 1.0 Beta 11, beim Testen gewünscht): Die Nacht – und im Vampir-Modus der Tag im Sarg – ist
 * vorbei, wenn die <b>Hälfte</b> der Spieler schläft (aufgerundet, mindestens einer; Zuschauer zählen nicht). Dafür steht die
 * Spielregel {@code players_sleeping_percentage} in jeder Welt einmal auf {@value #PERCENT} – beim ersten Start mit dieser
 * Version, auch in schon bestehenden Welten. Wer sie danach umstellt, behält seine Wahl.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class SleepRule {
    /** So viel Prozent der Spieler müssen schlafen. */
    public static final int PERCENT = 50;

    private SleepRule() {}

    /** Stellt den Schlaf-Anteil einmal je Welt auf die Hälfte (und merkt sich das an der Oberwelt). */
    public static void settle(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        if (overworld.getData(ModAttachments.SLEEP_RULE_SET)) {
            return;
        }
        server.getGameRules().set(GameRules.PLAYERS_SLEEPING_PERCENTAGE, PERCENT, server);
        overworld.setData(ModAttachments.SLEEP_RULE_SET, true);
        KingdomsAtWar.LOGGER.info("[Welt] Schlafen: es reicht, wenn {} % der Spieler schlafen", PERCENT);
    }

    @SubscribeEvent
    static void onServerStarted(ServerStartedEvent event) {
        settle(event.getServer());
    }
}
