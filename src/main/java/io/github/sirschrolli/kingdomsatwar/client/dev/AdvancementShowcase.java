package io.github.sirschrolli.kingdomsatwar.client.dev;

import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.util.Deque;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.server.level.ServerPlayer;

/**
 * Die eigenen Fortschritte ({@code fortschritte}, 2.0): Ein Held hat schon einiges erreicht; das Fenster der Fortschritte
 * zeigt nur noch die sechs eigenen Reiter (Königreiche, Drachen, Held, Welten, Bosse, Abenteuer) – jeder auf seinem
 * Hintergrund.
 */
final class AdvancementShowcase {
    private AdvancementShowcase() {}

    private static final List<String> TABS = List.of("kingdoms", "dragons", "hero", "worlds", "bosses", "adventure");

    /** Was der Held der Vorführung schon geschafft hat. */
    private static final List<String> EARNED = List.of(
            "kingdoms/coin", "kingdoms/silver", "kingdoms/gold", "kingdoms/village", "kingdoms/quest", "kingdoms/blueprint",
            "kingdoms/bandit", "kingdoms/realm_warrior", "kingdoms/backpack", "kingdoms/accessory",
            "dragons/egg_fire", "dragons/hatch_fire", "dragons/egg_ice", "dragons/keeper", "dragons/ride", "dragons/horn", "dragons/armor",
            "dragons/first_boss", "dragons/boss_fire",
            "hero/heart_crystal", "hero/mana_crystal", "hero/rank_warrior", "hero/rank_knight", "hero/rank_hero",
            "worlds/nether", "worlds/end", "worlds/shadow_world", "worlds/fae_realm", "worlds/urmeer", "worlds/moon_temple",
            "bosses/miniboss", "bosses/gorrak", "bosses/crypt_king", "bosses/mage", "bosses/mage_fire", "bosses/wild", "bosses/stone_keeper",
            "bosses/fire", "bosses/ignara",
            "adventure/fishing", "adventure/waystone", "adventure/companion", "adventure/tavern", "adventure/home_cooking",
            "adventure/werewolf", "adventure/crystal_grotto", "adventure/witch_tree");

    static void advancements(Deque<Step> steps) {
        steps.add(Step.command("gamemode survival"));
        steps.add(Step.server(level -> {
            ServerPlayer player = level.getServer().getPlayerList().getPlayers().getFirst();
            for (String id : EARNED) {
                AdvancementHolder holder = level.getServer().getAdvancements().get(KingdomsAtWar.id(id));
                if (holder == null) {
                    KingdomsAtWar.LOGGER.warn("[Showcase] Fortschritt {} fehlt", id);
                    continue;
                }
                for (String criterion : holder.value().criteria().keySet()) {
                    player.getAdvancements().award(holder, criterion);
                }
            }
        }));
        steps.add(Step.waitTicks(40));
        // die Meldungen der vielen neuen Fortschritte nicht über das Fenster legen
        steps.add(Step.once(minecraft -> minecraft.gui.toastManager().clear()));
        steps.add(Step.hud(true));
        steps.add(Step.screen(minecraft -> new AdvancementsScreen(minecraft.player.connection.getAdvancements())));
        steps.add(Step.once(Showcase::parkMouse));
        for (String tab : TABS) {
            steps.add(Step.once(minecraft -> {
                var advancements = minecraft.player.connection.getAdvancements();
                AdvancementHolder root = advancements.get(KingdomsAtWar.id(tab + "/root"));
                if (root != null) {
                    advancements.setSelectedTab(root, true);
                }
                minecraft.gui.toastManager().clear();
            }));
            steps.add(Step.waitTicks(12));
            steps.add(Step.screenshot("adv_" + tab));
        }
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.hud(false));
    }
}
