package io.github.sirschrolli.kingdomsatwar.world.ambience;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.network.RainAheadPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Kurz bevor es regnet, wird es still (seit 2.0): Nur der Server weiß, wann das Wetter umschlägt; eine gute halbe Minute vorher sagt er es den
 * Spielern in der Oberwelt, und dort verstummen Vögel und Grillen ({@code client/ambience/BiomeAmbience}).
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class RainAhead {
    /** So viele Ticks vorher. */
    public static final int NOTICE = 700;
    private static boolean announced;

    private RainAhead() {}

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 0) {
            return;
        }
        ServerLevel level = event.getServer().overworld();
        var weather = level.getWeatherData();
        int ahead = ahead(weather.isRaining(), weather.getClearWeatherTime(), weather.getRainTime());
        if (ahead >= 0 == announced) {
            return;     // nichts Neues
        }
        announced = ahead >= 0;
        if (announced || !weather.isRaining()) {
            for (ServerPlayer player : level.players()) {
                ModNetwork.send(player, new RainAheadPayload(ahead));
            }
        }
    }

    /**
     * In wie vielen Ticks es zu regnen anfängt; {@code -1}: nicht so bald (oder es regnet schon).
     *
     * @param clear so lange bleibt es auf jeden Fall schön
     * @param rain  so lange, bis der Regen umschlägt
     */
    public static int ahead(boolean raining, int clear, int rain) {
        return raining || clear > 0 || rain <= 0 || rain > NOTICE ? -1 : rain;
    }
}
