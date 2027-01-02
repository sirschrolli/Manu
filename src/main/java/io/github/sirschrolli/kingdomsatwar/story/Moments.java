package io.github.sirschrolli.kingdomsatwar.story;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.economy.town.Town;
import io.github.sirschrolli.kingdomsatwar.economy.town.TownTier;
import io.github.sirschrolli.kingdomsatwar.economy.town.Towns;
import io.github.sirschrolli.kingdomsatwar.fae.FaeGate;
import io.github.sirschrolli.kingdomsatwar.hero.HeroLevel;
import io.github.sirschrolli.kingdomsatwar.mirror.MirrorRealm;
import io.github.sirschrolli.kingdomsatwar.network.ChapterCardPayload;
import io.github.sirschrolli.kingdomsatwar.network.ModNetwork;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerBiomes;
import io.github.sirschrolli.kingdomsatwar.urmeer.UrmeerDimension;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Besondere Augenblicke, zu denen der Erzähler etwas sagt (seit 1.0 Beta 17): zum ersten Mal in einer anderen Welt, die eigene Siedlung
 * wächst, ein Drache schlüpft, der Mond geht rot auf … Die Zeilen heißen wie in {@code tools/audio/lines_mehr.py}. Jede kommt je Spieler
 * nur einmal ({@link #once}); nur was wirklich drängt – ein Überfall, der Blutmond, ein Ausbruch –, sagt er jedes Mal ({@link #always}).
 * Wer das nicht mag, schaltet es in den Einstellungen ab ({@code narratorMoments}); die Geschichte erzählt er trotzdem.
 */
@EventBusSubscriber(modid = KingdomsAtWar.MODID)
public final class Moments {
    /** Alle Augenblicke (für den Spieltest: Zu jedem gibt es einen Text und eine Aufnahme). */
    public static final List<String> ALL = List.of("circle_early", "gate_dragons", "gate_void", "gate_creator", "first_shard", "town_founded",
            "town_village", "town_market", "town_city", "castle_taken", "raid", "world_nether", "world_end", "world_fae", "world_urmeer",
            "urmeer_abyss", "world_mirror", "blood_moon", "eclipse", "wild_hunt", "eruption", "dungeon", "first_death", "hatched", "first_flight", "vampire",
            "hero_100", "hero_500", "hero_1000");

    private static final Map<ResourceKey<Level>, String> WORLDS = Map.of(Level.NETHER, "world_nether", Level.END, "world_end",
            FaeGate.FAE_REALM, "world_fae", UrmeerDimension.LEVEL, "world_urmeer", MirrorRealm.LEVEL, "world_mirror");

    /** Fortschritte, die einen Augenblick bedeuten (ihr Name ohne Namensraum; ein Stern am Ende steht für alles, was so beginnt). */
    private static final Map<String, String> BY_ADVANCEMENT = Map.of("dragons/hatch_*", "hatched", "dragons/ride", "first_flight",
            "adventure/griffin_flight", "first_flight", "hero/vampire", "vampire", "adventure/dungeon", "dungeon");

    /** Ereignisse in der Welt: Sie werden seit 2.0 nicht mehr angekündigt ({@link io.github.sirschrolli.kingdomsatwar.world.Tidings}). */
    private static final java.util.Set<String> EVENTS = java.util.Set.of("blood_moon", "eclipse", "wild_hunt", "eruption");

    private Moments() {}

    /** Zum ersten Mal: Der Erzähler spricht, und der Spieler hört die Zeile nie wieder von selbst. */
    public static boolean once(ServerPlayer player, String moment) {
        if (silent(moment) || !Story.tellOnce(player, moment)) {
            return false;
        }
        always(player, moment);
        return true;
    }

    /** Jedes Mal. */
    public static void always(ServerPlayer player, String moment) {
        if (!silent(moment)) {
            ModNetwork.send(player, new ChapterCardPayload(ChapterCardPayload.MOMENT, -1, moment));
        }
    }

    private static boolean silent(String moment) {
        return EVENTS.contains(moment) && !io.github.sirschrolli.kingdomsatwar.world.Tidings.told();
    }

    /** Der Augenblick zu einem Fortschritt der Mod ({@code null}: keiner). */
    public static @Nullable String byAdvancement(String path) {
        for (Map.Entry<String, String> entry : BY_ADVANCEMENT.entrySet()) {
            String key = entry.getKey();
            if (key.endsWith("*") ? path.startsWith(key.substring(0, key.length() - 1)) : path.equals(key)) {
                return entry.getValue();
            }
        }
        return null;
    }

    /** Die Stufen der Siedlung, die der Erzähler feiert ({@code null}: Lager und Weiler). */
    public static @Nullable String byTier(TownTier tier) {
        return switch (tier) {
            case VILLAGE -> "town_village";
            case MARKET_TOWN -> "town_market";
            case CITY -> "town_city";
            default -> null;
        };
    }

    /** Die Heldenstufen, die der Erzähler feiert ({@code null}: noch keine). */
    public static @Nullable String byHeroLevel(int level) {
        return level >= 1000 ? "hero_1000" : level >= 500 ? "hero_500" : level >= 100 ? "hero_100" : null;
    }

    @SubscribeEvent
    static void onAdvancement(AdvancementEvent.AdvancementEarnEvent event) {
        Identifier id = event.getAdvancement().id();
        if (event.getEntity() instanceof ServerPlayer player && id.getNamespace().equals(KingdomsAtWar.MODID)) {
            String moment = byAdvancement(id.getPath());
            if (moment != null) {
                once(player, moment);
            }
        }
    }

    /** Nach dem ersten Tod (nicht nach der Rückkehr aus dem End). */
    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !event.isEndConquered()) {
            once(player, "first_death");
        }
    }

    /** Alle zwei Sekunden: eine neue Welt, eine gewachsene Siedlung, eine große Heldenstufe? */
    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 40 != 27 || player.isSpectator()) {
            return;
        }
        String world = WORLDS.get(player.level().dimension());
        if (world != null) {
            once(player, world);
        }
        if (player.level().dimension() == UrmeerDimension.LEVEL && player.getY() < UrmeerBiomes.MIDNIGHT) {
            once(player, "urmeer_abyss");
        }
        Town town = Towns.of(player.level().getServer()).ruledBy(player.getUUID());
        String tier = town == null ? null : byTier(town.tier());
        if (tier != null) {
            once(player, tier);
        }
        String hero = byHeroLevel(HeroLevel.of(player).level());
        if (hero != null) {
            once(player, hero);
        }
    }
}
