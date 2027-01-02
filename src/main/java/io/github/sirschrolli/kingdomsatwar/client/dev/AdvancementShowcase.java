package io.github.sirschrolli.kingdomsatwar.client.dev;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.sirschrolli.kingdomsatwar.KingdomsAtWar;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue;
import io.github.sirschrolli.kingdomsatwar.advancement.Collector;
import io.github.sirschrolli.kingdomsatwar.client.dev.ShowcaseRunner.Step;
import java.util.Deque;
import java.util.List;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.server.level.ServerPlayer;

/**
 * Die eigenen Fortschritte ({@code fortschritte}, 2.0): Ein Held hat schon einiges erreicht; das Fenster der Fortschritte zeigt nur die
 * eigenen Reiter, jeder auf seinem Hintergrund – die sechs gewachsenen (Königreiche, Held, Abenteuer, Welten, Bosse, Drachen) und seit
 * 1.0 Beta 17 die acht großen, dazu ein Eintrag unter dem Mauszeiger und die kleinen Hinweise oben rechts. {@code fortschritte_streifen}
 * blättert die großen Reiter ganz durch, Seite für Seite (zum Nachsehen aller Symbole).
 */
final class AdvancementShowcase {
    private AdvancementShowcase() {}

    private static final List<String> TABS = List.of("kingdoms", "hero", "adventure", "worlds", "bosses", "dragons");

    /** Was der Held der Vorführung schon geschafft hat. */
    private static final List<String> EARNED = List.of(
            "kingdoms/coin", "kingdoms/silver", "kingdoms/gold", "kingdoms/village", "kingdoms/quest", "kingdoms/blueprint",
            "kingdoms/bandit", "kingdoms/realm_warrior", "kingdoms/backpack", "kingdoms/accessory",
            "dragons/egg_fire", "dragons/hatch_fire", "dragons/egg_ice", "dragons/keeper", "dragons/ride", "dragons/horn", "dragons/armor",
            "dragons/first_boss", "dragons/boss_fire",
            "hero/heart_crystal", "hero/mana_crystal", "hero/first_talent", "hero/ability",
            "worlds/nether", "worlds/end", "worlds/shadow_world", "worlds/fae_realm", "worlds/urmeer", "worlds/moon_temple",
            "bosses/miniboss", "bosses/gorrak", "bosses/crypt_king", "bosses/mage", "bosses/mage_fire", "bosses/wild", "bosses/stone_keeper",
            "bosses/fire", "bosses/ignara",
            "adventure/fishing", "adventure/waystone", "adventure/companion", "adventure/tavern", "adventure/home_cooking",
            "adventure/werewolf", "adventure/crystal_grotto", "adventure/witch_tree");

    private static ServerPlayer hero(net.minecraft.server.level.ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().getFirst();
    }

    /** Ein Held mitten im Spiel: die ersten Gruppen fast voll, die späteren kaum begonnen. */
    private static Step progress() {
        return Step.server(level -> {
            ServerPlayer player = hero(level);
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
            for (Catalogue.Tab tab : Catalogue.tabs()) {
                int place = 0;
                for (Catalogue.Group group : tab.groups()) {
                    int share = Math.max(5, 100 - place++ * 22);
                    for (Catalogue.Entry entry : group.entries()) {
                        if (Math.floorMod(entry.id().hashCode() * 31, 100) < share) {
                            Collector.give(player, entry.id());
                        }
                    }
                }
            }
        });
    }

    private static Step select(String tab) {
        return Step.once(minecraft -> {
            var advancements = minecraft.player.connection.getAdvancements();
            AdvancementHolder root = advancements.get(KingdomsAtWar.id(tab + "/root"));
            if (root != null) {
                advancements.setSelectedTab(root, true);
            }
            minecraft.gui.toastManager().clear();
        });
    }

    /** Blättert um so viele Pixel nach unten (eine Raste des Mausrads sind sechzehn). */
    private static Step scroll(double pixels) {
        return Step.once(minecraft -> {
            if (minecraft.gui.screen() != null) {
                minecraft.gui.screen().mouseScrolled(0.0, 0.0, 0.0, -pixels / 16.0);
            }
        });
    }

    /** Klickt auf den Reiter an dieser Stelle (acht liegen oben am Fenster, die übrigen unten). */
    private static Step click(int place) {
        return Step.once(minecraft -> {
            Screen screen = minecraft.gui.screen();
            if (screen != null) {
                double x = (screen.width - 252) / 2.0 + 32.0 * (place % 8) + 14.0;
                double y = (screen.height - 140) / 2.0 + (place < 8 ? -12.0 : 150.0);
                screen.mouseClicked(new MouseButtonEvent(x, y, new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0)), false);
            }
        });
    }

    /** Die Maus auf das Symbol in dieser Spalte und Reihe (oben im Reiter; über jeder Gruppe liegt eine halbe Reihe für ihren Namen). */
    private static Step hover(int column, double row) {
        return Step.once(minecraft -> {
            double scale = minecraft.getWindow().getGuiScale();
            double x = minecraft.getWindow().getGuiScaledWidth() / 2.0 - 117.0 + 5.0 + 28.0 * column + 15.0;
            double y = minecraft.getWindow().getGuiScaledHeight() / 2.0 - 52.0 + 27.0 * row + 13.0;
            try {
                for (String name : new String[] {"xpos", "ypos"}) {
                    java.lang.reflect.Field field = minecraft.mouseHandler.getClass().getDeclaredField(name);
                    field.setAccessible(true);
                    field.setDouble(minecraft.mouseHandler, (name.equals("xpos") ? x : y) * scale);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** Wie lange das Fenster zum Aufgehen braucht (fünfmal, die Zeiten stehen im Log). */
    private static void stopwatch(Minecraft minecraft) {
        StringBuilder times = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            long start = System.nanoTime();
            minecraft.gui.setScreen(new AdvancementsScreen(minecraft.player.connection.getAdvancements()));
            times.append((System.nanoTime() - start) / 1_000_000).append(" ms ");
        }
        KingdomsAtWar.LOGGER.info("[Showcase] Fenster der Fortschritte geht auf in: {}", times);
    }

    private static void open(Deque<Step> steps) {
        steps.add(Step.command("gamemode survival"));
        steps.add(progress());
        steps.add(Step.waitTicks(40));
        // die Meldungen der vielen neuen Fortschritte nicht über das Fenster legen
        steps.add(Step.once(minecraft -> minecraft.gui.toastManager().clear()));
        steps.add(Step.hud(true));
        steps.add(Step.once(AdvancementShowcase::stopwatch));
        steps.add(Step.once(Showcase::parkMouse));
    }

    private static void close(Deque<Step> steps) {
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.hud(false));
    }

    static void advancements(Deque<Step> steps) {
        open(steps);
        for (String tab : TABS) {
            steps.add(select(tab));
            steps.add(Step.waitTicks(8));
            steps.add(Step.screenshot("adv_" + tab));
        }
        for (Catalogue.Tab tab : Catalogue.tabs()) {
            steps.add(select(tab.id()));
            steps.add(Step.waitTicks(8));
            steps.add(Step.screenshot("adv_" + tab.id()));
            steps.add(scroll(16 * 14));
            steps.add(Step.waitTicks(4));
            steps.add(Step.screenshot("adv_" + tab.id() + "_2"));
        }
        // wie von Hand: schließen, wieder öffnen, Reiter anklicken (einen davon zweimal), blättern – und bei offenem Fenster etwas erreichen
        steps.add(Step.screen(minecraft -> null));
        steps.add(Step.waitTicks(10));
        steps.add(Step.screen(minecraft -> new AdvancementsScreen(minecraft.player.connection.getAdvancements())));
        int clicks = 0;
        for (int place : new int[] {6, 10, 1, 13, 6}) {
            steps.add(click(place));
            steps.add(Step.waitTicks(4));
            steps.add(scroll(16 * 6));
            steps.add(Step.waitTicks(4));
            steps.add(Step.screenshot("adv_klick_" + ++clicks));
        }
        toast(steps, "adv_klick_neu", 1, 22);
        // unter dem Mauszeiger: ein Eintrag und der Kopf einer Gruppe mit seinem Balken
        steps.add(Step.screen(minecraft -> new AdvancementsScreen(minecraft.player.connection.getAdvancements())));
        for (String tab : List.of("bestiary", "armoury", "kitchen")) {
            steps.add(select(tab));
            steps.add(hover(3, 0.5));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("adv_" + tab + "_eintrag"));
            steps.add(hover(1, 0.5));
            steps.add(Step.waitTicks(20));
            steps.add(Step.screenshot("adv_" + tab + "_gruppe"));
        }
        steps.add(Step.once(Showcase::parkMouse));
        steps.add(Step.screen(minecraft -> null));
        // die Hinweise oben rechts: einer, drei zugleich, viele – und einer, der seine große Meldung behält
        toast(steps, "adv_hinweis_1", 1, 22);
        toast(steps, "adv_hinweis_3", 3, 60);
        toast(steps, "adv_hinweis_viele", 9, 170);
        steps.add(Step.command("gamemode spectator"));
        steps.add(Step.hud(false));
    }

    /** Gibt dem Helden so viele Einträge, die ihm noch fehlen, und hält den Hinweis nach so vielen Ticks im Bild fest. */
    private static void toast(Deque<Step> steps, String name, int count, int after) {
        steps.add(Step.once(minecraft -> minecraft.gui.toastManager().clear()));
        steps.add(Step.server(level -> {
            ServerPlayer player = hero(level);
            int given = 0;
            for (Catalogue.Tab tab : Catalogue.tabs()) {
                for (Catalogue.Group group : tab.groups()) {
                    for (Catalogue.Entry entry : group.entries()) {
                        if (given < count && entry.type() == net.minecraft.advancements.AdvancementType.TASK && !Collector.has(player, entry.id())) {
                            Collector.give(player, entry.id());
                            given++;
                        }
                    }
                }
            }
        }));
        steps.add(Step.waitTicks(after));
        steps.add(Step.screenshot(name, true));
        steps.add(Step.waitTicks(20));
    }

    /** Jede Seite der großen Reiter, eine Fensterhöhe nach der anderen. */
    static void strips(Deque<Step> steps) {
        open(steps);
        for (Catalogue.Tab tab : Catalogue.tabs()) {
            steps.add(select(tab.id()));
            steps.add(Step.waitTicks(4));
            double rows = 1.5;
            for (Catalogue.Group group : tab.groups()) {
                rows += Math.max(1, (group.entries().size() + 5) / 6) + 0.5;
            }
            int pages = (int) Math.ceil(rows * 27.0 / 112.0);
            for (int page = 0; page < pages; page++) {
                steps.add(Step.screenshot("streifen_%s_%02d".formatted(tab.id(), page)));
                steps.add(scroll(112));
                steps.add(Step.waitTicks(2));
            }
        }
        close(steps);
    }
}
