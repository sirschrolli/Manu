package io.github.sirschrolli.kingdomsatwar.advancement;

import static io.github.sirschrolli.kingdomsatwar.advancement.Make.icon;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.once;
import static io.github.sirschrolli.kingdomsatwar.advancement.Make.reach;

import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Goal;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Group;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Tab;
import io.github.sirschrolli.kingdomsatwar.advancement.Catalogue.Words;
import io.github.sirschrolli.kingdomsatwar.economy.town.BuildingType;
import io.github.sirschrolli.kingdomsatwar.economy.town.Profession;
import io.github.sirschrolli.kingdomsatwar.entity.soldier.SoldierType;
import java.util.function.Supplier;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.network.chat.Component;

/** Siedlung und Heer: jeder Bau, jeder Beruf, jede Waffengattung; Krieg und Frieden, Handel und Turnier. */
final class SettlementTab {
    private static final Goal GRANTED = new Goal.Granted();

    private SettlementTab() {}

    static void fill(Tab tab) {
        growth(tab);
        buildings(tab);
        citizens(tab);
        army(tab);
        war(tab);
        trade(tab);
        knights(tab);
        together(tab);
    }

    // =====================================================================================
    // Die Siedlung
    // =====================================================================================

    private static void tier(Group group, int tier, String id, String icon, String en, String de, String enDesc, String deDesc) {
        group.add("tier_" + id, icon(icon), tier >= 5 ? AdvancementType.CHALLENGE : tier >= 3 ? AdvancementType.GOAL : AdvancementType.TASK,
                new Goal.Reach(Meters.TOWN_TIER, tier), en, de, enDesc, deDesc);
    }

    private static void growth(Tab tab) {
        Group town = tab.group("growth", icon("oak_sapling"), "A Place to Call Home", "Ein Ort zum Bleiben", "Lead your settlement from the first tent to the city",
                "Führe deine Siedlung vom ersten Zelt bis zur Stadt");
        tier(town, 1, "camp", "campfire", "Here We Stay", "Hier bleiben wir", "Found a settlement of your own", "Gründe eine eigene Siedlung");
        tier(town, 2, "hamlet", "oak_door", "Smoke from the Chimneys", "Rauch aus den Kaminen", "Let your camp grow into a hamlet",
                "Lass dein Lager zu einem Weiler wachsen");
        tier(town, 3, "village", "bell", "It Takes a Village", "Ein ganzes Dorf", "Let your settlement grow into a village", "Lass deine Siedlung zu einem Dorf wachsen");
        tier(town, 4, "market_town", "emerald", "Market Rights", "Marktrecht", "Let your settlement grow into a market town",
                "Lass deine Siedlung zu einem Marktflecken wachsen");
        tier(town, 5, "city", "gold_block", "City Air Makes You Free", "Stadtluft macht frei", "Let your settlement grow into a city",
                "Lass deine Siedlung zu einer Stadt wachsen");
        once(town, "residents_1", "bread", Meters.RESIDENTS, "Not Alone Anymore", "Nicht mehr allein", "Have a resident in your settlement",
                "Hab einen Bewohner in deiner Siedlung");
        reach(town, "residents", "bread", Meters.RESIDENTS, "Have %s residents in your settlement", "Hab %s Bewohner in deiner Siedlung", 10, "Good Neighbours",
                "Gute Nachbarn", 25, "Familiar Faces", "Jeder kennt jeden", 40, "Crowded Streets", "Volle Gassen");
        reach(town, "beds", "red_bed", Meters.BEDS, "Offer %s beds in your settlement", "Biete in deiner Siedlung %s Betten an", 10, "Room for Guests",
                "Platz für Gäste", 40, "Sweet Dreams", "Süße Träume");
        reach(town, "buildings", "bricks", Meters.BUILDINGS, "Have %s finished buildings in your settlement", "Hab %s fertige Bauten in deiner Siedlung", 3,
                "Topping Out", "Richtfest", 10, "Master Builder's Pride", "Der Stolz des Baumeisters", 25, "Built to Last", "Für die Ewigkeit gebaut");
        town.challenge("crowned", icon("golden_helmet"), new Goal.Reach(Meters.CROWNED, 1), "Long Live the Crown", "Es lebe die Krone",
                "Be crowned on the throne of your own city", "Lass dich auf dem Thron deiner eigenen Stadt krönen");
    }

    private static void building(Group group, BuildingType type, String icon, String en, String de) {
        group.add("build_" + type.id(), icon(icon), type == BuildingType.THRONE_HALL ? AdvancementType.GOAL : AdvancementType.TASK, Words.of(en, de),
                Words.pattern("build.description", (Supplier<Component>) () -> Component.translatable("building.kingdomsatwar." + type.id())),
                new Goal.Reach(Meters.building(type), 1));
    }

    /** Was im Bauverzeichnis „Plan“ heißt, bekommt einen eigenen Satz. */
    private static void building(Group group, BuildingType type, String icon, String en, String de, String enDesc, String deDesc) {
        group.task("build_" + type.id(), icon(icon), new Goal.Reach(Meters.building(type), 1), en, de, enDesc, deDesc);
    }

    private static void buildings(Tab tab) {
        Group built = tab.group("buildings", icon("surveyors_rod"), "Stone by Stone", "Stein auf Stein", "Have every kind of building in your settlement",
                "Hab jede Art von Gebäude in deiner Siedlung");
        building(built, BuildingType.HOUSE, "oak_door", "A Roof over Every Head", "Ein Dach über dem Kopf");
        building(built, BuildingType.FIELD, "wheat", "As You Sow", "Was man sät");
        building(built, BuildingType.LUMBER_HUT, "iron_axe", "Where the Chips Fall", "Wo gehobelt wird");
        building(built, BuildingType.STOREHOUSE, "chest", "Everything in Its Place", "Alles an seinem Platz");
        building(built, BuildingType.WELL, "water_bucket", "Gossip at the Well", "Klatsch am Brunnen");
        building(built, BuildingType.HERB_GARDEN, "mint", "A Herb for Every Ill", "Gegen alles ist ein Kraut gewachsen");
        building(built, BuildingType.SMITHY, "anvil", "Hammer at Dawn", "Hammerschlag am Morgen");
        building(built, BuildingType.MINE, "iron_pickaxe", "Good Luck Below", "Glück auf!");
        building(built, BuildingType.MARKET, "emerald", "Fresh Fish, Cheap Cheese", "Frischer Fisch, billiger Käse");
        building(built, BuildingType.TAVERN, "ale", "One More Round", "Noch eine Runde");
        building(built, BuildingType.INN, "red_bed", "Vacancy", "Zimmer frei");
        building(built, BuildingType.JAIL, "iron_bars", "Bread and Water", "Bei Wasser und Brot");
        building(built, BuildingType.GLASSWORKS, "orange_stained_glass", "Hot Sand", "Heißer Sand");
        building(built, BuildingType.ROSE_GARDEN, "rose_bush", "Thorns Included", "Dornen inbegriffen");
        building(built, BuildingType.CASTLE, "stone_bricks", "Walls Around Everything", "Mauern ringsum", "Have a castle in your settlement",
                "Hab eine Burg in deiner Siedlung");
        building(built, BuildingType.TOWNHOUSE, "white_glazed_terracotta", "Three Floors Up", "Drei Stockwerke hoch");
        building(built, BuildingType.BARRACKS, "iron_helmet", "Lights Out!", "Zapfenstreich");
        building(built, BuildingType.MAP_HOUSE, "filled_map", "The World on a Table", "Die Welt auf einem Tisch");
        building(built, BuildingType.DRAGON_ROOST, "hay_block", "Room at the Top", "Ganz oben ist noch Platz");
        building(built, BuildingType.MEMORIAL, "poppy", "We Will Remember", "Wir vergessen euch nicht");
        building(built, BuildingType.HEDGE_GARDEN, "azalea_leaves", "Neatly Trimmed", "Akkurat gestutzt");
        building(built, BuildingType.THRONE_HALL, "golden_helmet", "Take a Seat", "Nimm Platz");
        building(built, BuildingType.CUSTOM, "surveyors_rod", "My Own Design", "Selbst entworfen", "Have a building made from your own blueprint in your settlement",
                "Hab in deiner Siedlung einen Bau nach deinem eigenen Bauplan");
    }

    private static void citizen(Group group, Profession profession, String icon, String en, String de) {
        group.add("citizen_" + profession.getSerializedName(), icon(icon), AdvancementType.TASK, Words.of(en, de),
                Words.pattern("citizen.description", (Supplier<Component>) () -> Component.translatable("profession.kingdomsatwar."
                        + profession.getSerializedName())), new Goal.Reach(Meters.profession(profession), 1));
    }

    private static void citizens(Tab tab) {
        Group folk = tab.group("citizens", icon("bread"), "Many Hands", "Viele Hände", "Have a citizen of every trade in your settlement",
                "Hab Bewohner aller Berufe in deiner Siedlung");
        citizen(folk, Profession.BUILDER, "oak_planks", "Block by Block", "Block für Block");
        citizen(folk, Profession.FARMER, "wheat", "Up with the Rooster", "Mit den Hühnern auf");
        citizen(folk, Profession.LUMBERJACK, "oak_log", "Timber Tunes", "Holz vor der Hütte");
        citizen(folk, Profession.MINER, "coal", "Coal Dust and Songs", "Der Steiger kommt");
        citizen(folk, Profession.SMITH, "anvil", "Strike While It's Hot", "Solange es heiß ist");
        citizen(folk, Profession.MERCHANT, "emerald", "Special Price for You", "Für dich zum Sonderpreis");
        citizen(folk, Profession.INNKEEPER, "mead", "The First One's on the House", "Der Erste geht aufs Haus");
        citizen(folk, Profession.CARTOGRAPHER, "compass", "Here Be Dragons", "Hier gibt es Drachen");
        citizen(folk, Profession.GLASSBLOWER, "glass", "Deep Breath", "Tief Luft holen");
        citizen(folk, Profession.DRAGON_KEEPER, "brush", "Behind the Ears, Too", "Auch hinter den Ohren");
    }

    // =====================================================================================
    // Das Heer
    // =====================================================================================

    private static void soldier(Group group, SoldierType type, String icon) {
        group.add("soldier_" + type.id(), icon(icon), AdvancementType.TASK,
                Words.pattern("soldier.title", (Supplier<Component>) () -> Component.translatable(type.translationKey())), Words.pattern("soldier.description"),
                GRANTED);
    }

    private static void army(Tab tab) {
        Group army = tab.group("army", icon("iron_sword"), "Under One Banner", "Unter einem Banner", "Lead soldiers of every kind",
                "Führe Soldaten jeder Waffengattung an");
        soldier(army, SoldierType.SWORDSMAN, "iron_sword");
        soldier(army, SoldierType.ARCHER, "bow");
        soldier(army, SoldierType.SPEARMAN, "iron_spear");
        soldier(army, SoldierType.CROSSBOWMAN, "crossbow");
        soldier(army, SoldierType.SHIELDBEARER, "shield");
        soldier(army, SoldierType.KNIGHT, "iron_chestplate");
        soldier(army, SoldierType.MAN_AT_ARMS, "steel_halberd");
        soldier(army, SoldierType.LANCER, "saddle");
        soldier(army, SoldierType.CAPTAIN, "white_banner");
        soldier(army, SoldierType.ENGINEER, "ballista_bolt");
        soldier(army, SoldierType.FIELD_SURGEON, "bandage");
        army.task("rank_1", icon("iron_ingot"), GRANTED, "Battle-Tested", "Bewährt im Kampf", "Lead a soldier with the rank of veteran",
                "Führe einen Soldaten im Rang eines Veteranen an");
        army.goal("rank_2", icon("gold_ingot"), GRANTED, "The Elite", "Die Besten der Besten", "Lead a soldier with the rank of elite",
                "Führe einen Soldaten im Rang der Elite an");
        army.goal("rank_3", icon("diamond"), GRANTED, "Master of Arms", "Waffenmeister", "Lead a soldier with the rank of master",
                "Führe einen Soldaten im Rang eines Meisters an");
        army.challenge("rank_4", icon("nether_star"), GRANTED, "Songs Will Be Sung", "Man wird Lieder singen", "Lead a soldier who has become a legend",
                "Führe einen Soldaten an, der zur Legende wurde");
        once(army, "size_1", "iron_helmet", Meters.ARMY, "Your First Follower", "Der erste Getreue", "Command a soldier", "Befehlige einen Soldaten");
        reach(army, "size", "iron_helmet", Meters.ARMY, "Command %s soldiers at the same time", "Befehlige %s Soldaten zugleich", 5, "Bodyguard", "Leibwache", 12,
                "Company", "Kompanie", 24, "Army Commander", "Heerführer");
    }

    private static void war(Tab tab) {
        Group war = tab.group("war_and_peace", icon("trebuchet"), "War and Peace", "Krieg und Frieden", "Win every kind of quarrel",
                "Gewinne jede Art von Streit");
        once(war, "castles_1", "stone_bricks", Meters.CASTLES, "The Gate Falls", "Das Tor fällt", "Conquer a castle of the realms", "Erobere eine Burg der Reiche");
        reach(war, "castles", "stone_bricks", Meters.CASTLES, "Hold %s conquered castles of the realms", "Halte %s eroberte Burgen der Reiche", 3, "Conqueror",
                "Eroberer", 6, "Lord of Many Realms", "Herr vieler Reiche");
        reach(war, "bounties", "wanted_poster", Meter.tally("kingdoms/bounty"), "Collect the reward for %s wanted criminals",
                "Kassiere das Kopfgeld für %s Gesuchte", 5, "Bounty Collector", "Steckbriefsammler", 25, "Terror of the Outlaws", "Schrecken der Gesetzlosen");
        reach(war, "prisoners", "shackles", Meter.tally("kingdoms/jailer"), "Put %s bandits behind bars", "Bring %s Banditen hinter Gitter", 5, "Full Cells",
                "Volle Zellen", 25, "Warden of the Realm", "Kerkermeister des Reichs");
        reach(war, "levies", "goat_horn", Meter.tally("kingdoms/levy"), "Call up the levy of your vassal villages %s times",
                "Ruf %s Mal den Heerbann deiner Lehensdörfer", 3, "The Call Goes Out", "Der Ruf ergeht", 10, "They Always Come", "Sie kommen immer");
        // Überfälle auf Dörfer (die von Minecraft) gibt es in der Mod nicht: ihre Dorfbewohner belegen keine Betten. Reiche schicken Heerhaufen.
        once(war, "warband_1", "red_banner", Meter.tally("war/warband"), "Not on My Watch", "Nicht mit mir",
                "Beat back a war band that a hostile realm sends against your settlement", "Schlag einen Heerhaufen zurück, den ein feindliches Reich gegen deine Siedlung schickt");
        reach(war, "warband", "red_banner", Meter.tally("war/warband"), "Beat back %s war bands", "Schlag %s Heerhaufen zurück", 5, "Nobody Gets Through",
                "Hier kommt keiner durch", 15, "Unconquered", "Uneinnehmbar");
    }

    // =====================================================================================
    // Handel, Turnier und Gemeinschaft
    // =====================================================================================

    private static void trade(Tab tab) {
        Group trade = tab.group("trade", icon("gold_coin"), "Good Business", "Gute Geschäfte", "Become the richest merchant of the kingdoms",
                "Werde der reichste Händler der Königreiche");
        reach(trade, "trades", "emerald", Meters.TRADES, "Trade %s times", "Treib %s Mal Handel", 5, "Deal!", "Abgemacht!", 50, "Regular Customer", "Stammkunde", 250,
                "Shrewd Trader", "Gewiefter Händler", 1_000, "Merchant Prince", "Handelsfürst");
        reach(trade, "market", "barrel", Meter.tally("kingdoms/market_day"), "Sell something at your market stall %s times",
                "Verkaufe %s Mal etwas an deinem Marktstand", 10, "Come Closer, Come Closer!", "Nur hereinspaziert!", 100, "Best Stall on the Square",
                "Der beste Stand am Platz");
        reach(trade, "caravans", "wagon", Meter.tally("kingdoms/caravan"), "Send %s caravans on their way", "Schick %s Karawanen auf den Weg", 5, "On the Trade Road",
                "Auf der Handelsstraße", 25, "Lord of the Trade Roads", "Herr der Handelsstraßen");
        reach(trade, "coins", "gold_coin", Meters.COINS, "Carry coins worth %s bronze", "Trag Münzen im Wert von %s Bronze bei dir", 81, "A Heavy Purse",
                "Ein schwerer Beutel", 1_000, "Well Off", "Gut betucht", 10_000, "Swimming in Gold", "Im Gold schwimmen");
    }

    private static void knights(Tab tab) {
        Group lists = tab.group("lists", icon("knight_lance"), "Knights and Lists", "Ritterspiele", "Win every contest of the knights",
                "Gewinne jeden Wettstreit der Ritter");
        reach(lists, "jousts", "knight_lance", Meter.tally("kingdoms/joust"), "Win %s jousts", "Gewinne %s Tjoste", 5, "Steady in the Saddle",
                "Fest im Sattel", 25, "Knight in Shining Armour", "Ritter ohne Fehl und Tadel");
        reach(lists, "tourneys", "gold_ingot", Meter.tally("kingdoms/tourney"), "Win %s tournaments", "Gewinne %s Turniere", 3, "Crowd Favourite",
                "Liebling der Menge", 10, "Undefeated", "Ungeschlagen");
        reach(lists, "unhorsed", "saddle", Meter.tally("kingdoms/unhorse"), "Knock %s riders out of the saddle", "Hebe %s Reiter aus dem Sattel", 5,
                "Hard Landing", "Harte Landung", 25, "Nobody Stays Mounted", "Keiner bleibt oben");
        reach(lists, "bullseyes", "throwing_knife", Meter.tally("kingdoms/bullseye"), "Hit a creature with a throwing knife from 20 blocks away, %s times in total",
                "Triff insgesamt %s Mal ein Wesen mit einem Wurfmesser aus 20 Blöcken Entfernung", 10, "Steady Aim", "Sichere Hand", 50, "Never Misses",
                "Wirft nie daneben");
    }

    private static void together(Tab tab) {
        Group group = tab.group("together", icon("cake"), "Stronger Together", "Gemeinsam stark", "Do everything that takes friends. The page can be completed without it",
                "Mach alles, wozu es Freunde braucht. Die Seite ist auch ohne sie vollständig").withOthers();
        group.task("group", icon("oak_sign"), new Goal.Reach(Meters.GROUP, 2), "Not Alone on the Road", "Nicht allein unterwegs",
                "Form a group with another player", "Bilde mit einem anderen Spieler eine Gruppe");
        group.goal("group_full", icon("lodestone"), new Goal.Reach(Meters.GROUP, 4), "Round Table", "Tafelrunde",
                "Be part of a group of four or more players", "Sei Teil einer Gruppe von vier oder mehr Spielern");
        group.task("group_quest", icon("writable_book"), GRANTED, "Shared Burden", "Geteilte Arbeit", "Take on a quest together with your group",
                "Nimm einen Auftrag zusammen mit deiner Gruppe an");
        group.task("rescued", icon("golden_apple"), GRANTED, "Saved by a Friend", "Von Freunden gerettet", "Be helped up by a member of your group",
                "Lass dir von einem Gefährten aufhelfen");
        once(group, "rescues_1", "totem_of_undying", Meter.tally("group/helped"), "Give Me Your Hand", "Gib mir deine Hand", "Help a fallen friend up",
                "Hilf einem gestürzten Gefährten auf");
        reach(group, "rescues", "totem_of_undying", Meter.tally("group/helped"), "Help a fallen friend up %s times", "Hilf %s Mal einem gestürzten Gefährten auf", 10,
                "Guardian Angel", "Schutzengel", 50, "Nobody Gets Left Behind", "Niemand bleibt zurück");
        once(group, "combos_1", "blaze_powder", Meter.tally("group/combo"), "In Step", "Im Gleichschritt",
                "Take part in a combo strike of your group", "Sei bei einem Kombo-Schlag deiner Gruppe dabei");
        reach(group, "combos", "blaze_powder", Meter.tally("group/combo"), "Take part in %s combo strikes of your group",
                "Sei bei %s Kombo-Schlägen deiner Gruppe dabei", 25,
                "Blind Trust", "Blindes Verständnis", 100, "One Will, Many Blades", "Ein Wille, viele Klingen");
        group.task("lent_troops", icon("iron_helmet"), GRANTED, "Reinforcements", "Verstärkung naht", "Lend soldiers to a member of your group",
                "Leih einem Gefährten Soldaten");
        group.goal("group_boss", icon("dragon_shield"), GRANTED, "Many Against One", "Viele gegen einen", "Defeat a boss together with another player",
                "Besiege zusammen mit einem anderen Spieler einen Boss");
        reach(group, "letters", "feather", Meter.tally("adventure/pigeon_send"), "Send other players %s letters or parcels by carrier pigeon",
                "Schick anderen Spielern %s Briefe oder Bündel mit der Brieftaube", 5, "Pen Pal", "Brieffreund", 25, "Postmaster", "Postmeister");
        group.goal("co_ruler", icon("gemstone_crown"), new Goal.Reach(Meters.CO_RULERS, 1), "Shared Throne", "Geteilter Thron",
                "Rule a settlement together with another player", "Regiere eine Siedlung zusammen mit einem anderen Spieler");
        group.goal("vassal", icon("map"), new Goal.Reach(Meters.VASSALS, 1), "On Bended Knee", "Auf Knien", "Let another player swear fealty to you",
                "Lass dir von einem anderen Spieler die Treue schwören");
    }
}
