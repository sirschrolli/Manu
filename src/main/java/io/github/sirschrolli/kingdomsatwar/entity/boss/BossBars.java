package io.github.sirschrolli.kingdomsatwar.entity.boss;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Die Bossleisten (seit 3.3.2): Eine Bossleiste sieht nur, wer beim Kampf ist – in derselben Welt, höchstens {@link #RANGE} Blöcke vom
 * Boss (senkrecht {@link #HEIGHT}), und am Leben. Wer stirbt, sich wegteleportiert, die Welt wechselt oder sich entfernt, dem
 * verschwindet sie sofort (früher sah sie jeder, der den Boss von weitem sehen konnte, und nach dem Tod oder einem Sprung blieb sie
 * manchmal stehen). Die Bosse melden ihre Leiste hier an, sobald jemand sie sieht ({@link #seen}); zweimal je Sekunde wird geprüft, wer
 * sie sehen soll.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class BossBars {
    /** So weit (waagrecht) sieht man die Leiste eines Bosses. */
    public static final double RANGE = 64.0;
    /** So weit darüber oder darunter. */
    public static final double HEIGHT = 40.0;

    /** Jede angemeldete Leiste und ihr Boss (schwach gehalten: Ist der Boss fort, ist es auch der Eintrag). */
    private static final Map<ServerBossEvent, Entity> OWNERS = new WeakHashMap<>();

    private BossBars() {}

    /** Gehört dieser Spieler zum Kampf mit dem Boss? */
    public static boolean near(Entity boss, ServerPlayer player) {
        if (player.isRemoved() || !player.isAlive() || player.level() != boss.level() || boss.isRemoved()) {
            return false;
        }
        double dx = player.getX() - boss.getX();
        double dz = player.getZ() - boss.getZ();
        return dx * dx + dz * dz <= RANGE * RANGE && Math.abs(player.getY() - boss.getY()) <= HEIGHT;
    }

    /** Ein Spieler sieht den Boss (statt {@code bar.addPlayer}): Die Leiste ist angemeldet, und er bekommt sie, wenn er nah genug ist. */
    public static void seen(ServerBossEvent bar, Entity boss, ServerPlayer player) {
        OWNERS.put(bar, boss);
        if (near(boss, player)) {
            bar.addPlayer(player);
        }
    }

    /** Wer die Leiste sehen soll: die Fernen, Toten und Fortgegangenen fort, die Nahen dazu. */
    public static void sync(ServerBossEvent bar, Entity boss) {
        for (ServerPlayer player : List.copyOf(bar.getPlayers())) {
            if (!near(boss, player)) {
                bar.removePlayer(player);
            }
        }
        if (boss.isRemoved() || !(boss.level() instanceof ServerLevel level)) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (near(boss, player) && !bar.getPlayers().contains(player)) {
                bar.addPlayer(player);
            }
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 != 0 || OWNERS.isEmpty()) {
            return;
        }
        for (Map.Entry<ServerBossEvent, Entity> entry : new ArrayList<>(OWNERS.entrySet())) {
            ServerBossEvent bar = entry.getKey();
            Entity boss = entry.getValue();
            if (bar == null || boss == null) {
                continue;
            }
            sync(bar, boss);
            if (boss.isRemoved()) {
                bar.removeAllPlayers();
                OWNERS.remove(bar);
            }
        }
    }
}
