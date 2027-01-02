package io.github.sirschrolli.kingdomsatwar.advancement;

import io.github.sirschrolli.kingdomsatwar.registry.ModAttachments;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;

/**
 * Strichliste eines Spielers (seit 1.0 Beta 17): wie oft er etwas getan hat, das Minecraft nicht zählt – geschmiedet, gebraut, einem
 * Freund aufgeholfen. Gezählt wird nur, wofür es im {@link Catalogue} auch etwas zu erreichen gibt. Überlebt den Tod.
 */
public final class Tally {
    /** Was gezählt wird – ergibt sich aus dem Verzeichnis. */
    private static final class Counted {
        static final Set<String> KEYS = keys();

        private static Set<String> keys() {
            Set<String> keys = new HashSet<>();
            for (Meter meter : Catalogue.index().meters.keySet()) {
                if (meter.id().startsWith("tally/")) {
                    keys.add(meter.id().substring("tally/".length()));
                }
            }
            return Set.copyOf(keys);
        }
    }

    private Tally() {}

    public static int of(ServerPlayer player, String key) {
        return player.getData(ModAttachments.TALLY).getOrDefault(key, 0);
    }

    /** Ein Strich mehr. */
    public static void add(ServerPlayer player, String key) {
        add(player, key, 1);
    }

    public static void add(ServerPlayer player, String key, int amount) {
        if (amount <= 0 || !Counted.KEYS.contains(key)) {
            return;
        }
        Map<String, Integer> next = new HashMap<>(player.getData(ModAttachments.TALLY));
        next.merge(key, amount, (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
        player.setData(ModAttachments.TALLY, Map.copyOf(next));
    }

    /** Der größte Wert bisher (für Rekorde). */
    public static void best(ServerPlayer player, String key, int value) {
        if (value > of(player, key)) {
            add(player, key, value - of(player, key));
        }
    }
}
