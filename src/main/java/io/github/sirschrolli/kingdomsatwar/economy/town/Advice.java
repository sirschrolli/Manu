package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Idle;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import org.jspecify.annotations.Nullable;

/**
 * Der Rat des Vogts (seit 1.0 Beta 17): was der Siedlung am meisten fehlt und was man dagegen tun kann – das Dringendste zuerst. Er steht
 * im Stadtfenster unter der Übersicht. Vorher musste man selbst herausfinden, warum niemand baute oder arbeitete.
 *
 * <p>Er rät nie zu etwas, das (noch) nicht geht – keinen Bergmann, solange die Siedlung keine Mine bauen darf, niemanden anzuheuern, für
 * den es kein Bett gibt –, und wer ihm folgt, kommt vom Lager bis zur Stadt und zum Thronsaal (Spieltest {@code town_advice_path}).
 */
public final class Advice {
    /** Mehr Ratschläge auf einmal helfen niemandem. */
    public static final int MOST = 6;
    /** Solange es nicht mehr Dringendes gibt, steht am Ende, was als Nächstes dran wäre. */
    private static final int ROOM_FOR_NEXT = 3;

    private Advice() {}

    private static Component text(String id, Object... args) {
        return Component.translatable("advice.kingdomsatwar." + id, args);
    }

    private static Component name(Profession profession) {
        return Component.translatable(profession.translationKey());
    }

    private static Component name(BuildingType type) {
        return Component.translatable(type.translationKey());
    }

    /** Darf die Siedlung diesen Bau schon errichten? */
    private static boolean allowed(Town town, BuildingType type) {
        return type.tier().ordinal() <= town.tier().ordinal();
    }

    /** Wie viele davon es gibt – die Baustellen mitgezählt. */
    private static int countWithSites(Town town, BuildingType type) {
        int n = town.count(type);
        for (Town.Project p : town.projects()) {
            if (p.type == type && p.kind() == Town.Kind.BUILD) {
                n++;
            }
        }
        return n;
    }

    /** Was die Siedlung gerade braucht, das Wichtigste zuerst. {@code pantry}: Nährwert im Lager. */
    public static List<Component> of(ServerLevel level, Town town, int pantry) {
        List<Component> out = new ArrayList<>();
        int residents = town.residents().size();
        ReignState.Rule rule = Reign.rule(level.getServer(), town.id());
        if (TownLife.alarm(level, town)) {
            out.add(text("alarm"));
        }
        if (rule.rising()) {
            out.add(text("uprising"));
        }
        if (town.count(Profession.BUILDER) == 0) {
            out.add(text("no_builder"));
        }
        boolean stores = TownStorage.exists(level, town);
        if (!stores) {
            out.add(text("no_storage", TownStorage.BANNER_RADIUS));
        }
        int hungry = 0;
        int full = 0;
        int noTree = 0;
        for (Town.Resident r : town.residents()) {
            if (level.getEntity(r.entity()) instanceof CitizenEntity citizen) {
                if (citizen.isHungry()) {
                    hungry++;
                }
                Idle idle = citizen.idle();
                if (idle == Idle.FULL) {
                    full++;
                } else if (idle == Idle.NO_TREE) {
                    noTree++;
                }
            }
        }
        // Essen: erst der Hunger, dann der drohende
        int days = TownFood.days(pantry, TownLife.eaters(level, town), TownLife.meal(town));
        if (stores && residents > 0 && (hungry > 0 || days < 2)) {
            food(town, hungry, out);
        }
        waiting(level, town, out);
        if (full > 0) {
            out.add(text("full", name(BuildingType.STOREHOUSE)));
        }
        int homeless = TownLife.homeless(town);
        if (homeless > 0 && town.tier() != TownTier.CAMP && countWithSites(town, home(town)) == town.count(home(town))) {
            out.add(text(homeless == 1 ? "homeless_one" : "homeless", homeless, name(home(town))));
        }
        for (Town.Resident r : town.residents()) {
            BuildingType workplace = r.profession().workplace();
            if (workplace != null && r.work().isEmpty()) {
                out.add(allowed(town, workplace) ? text("no_workplace", r.name(), name(r.profession()), name(workplace))
                        : text("no_workplace_yet", r.name(), name(r.profession()), name(workplace), Component.translatable(workplace.tier().translationKey())));
                break;
            }
        }
        for (Town.Building b : town.buildings()) {
            Upkeep.State state = Upkeep.state(level, town, b);
            if (state.damaged() && town.project(b.origin()) == null) {
                out.add(text("damaged", TownManager.name(b), state.missing()));
                break;
            }
        }
        if (noTree > 0) {
            out.add(text("no_tree"));
        }
        if (!rule.rising() && rule.mood() < TownLife.GLUM && residents > 0) {
            out.add(text("glum"));
        }
        if (out.size() < ROOM_FOR_NEXT && town.count(Profession.BUILDER) > 0) {
            out.add(next(town, days));
        }
        return out.size() > MOST ? List.copyOf(out.subList(0, MOST)) : out;
    }

    /** Das Essen wird knapp: Was hilft auf Dauer – ein Bauer für das leere Feld, ein (weiteres) Feld oder nur etwas Vorrat? */
    private static void food(Town town, int hungry, List<Component> out) {
        Component field = name(BuildingType.FIELD);
        if (hungry > 0) {
            out.add(hungry == 1 ? text("hungry_one") : text("hungry", hungry));
        }
        if (TownManager.freeWorkplace(town, Profession.FARMER) != null) {
            if (town.freeBeds() > 0) {
                out.add(text("food_farmer"));
            }
        } else if (countWithSites(town, BuildingType.FIELD) == town.count(BuildingType.FIELD)) {
            out.add(text(town.count(BuildingType.FIELD) == 0 ? "food_no_field" : "food_field", field));
        } else if (hungry == 0) {
            out.add(text("food_low"));
        }
    }

    /** Die Baustelle, die gerade dran ist, wartet auf etwas. */
    private static void waiting(ServerLevel level, Town town, List<Component> out) {
        Town.Project project = town.projects().isEmpty() || town.count(Profession.BUILDER) == 0 ? null : town.projects().getFirst();
        if (project == null || project.waiting == null && project.waitingItem == null) {
            return;
        }
        Component stray = stray(level, town, project);
        if (stray != null) {
            out.add(stray);
        }
        TownView.Lack lack = TownView.lack(level, town, project);
        Component what = lack.any() ? lack.describe() : project.waiting != null ? Component.translatable(project.waiting.translationKey())
                : new net.minecraft.world.item.ItemStack(project.waitingItem).getHoverName();
        Profession helper = project.waiting == null ? null : project.waiting == Material.WOOD ? Profession.LUMBERJACK : Profession.MINER;
        BuildingType hut = helper == null ? null : helper.workplace();
        if (hut != null && TownLife.employed(town, helper) == 0 && allowed(town, hut)) {
            out.add(text("waiting_helper", TownManager.name(project), what, name(helper)));
        } else {
            out.add(text("waiting", TownManager.name(project), what));
        }
    }

    /** Liegt, worauf die Baustelle wartet, in einer Truhe, die nicht zum Lager gehört? Dann sagt das hier, in welcher ({@code null}: nein). */
    public static @Nullable Component stray(ServerLevel level, Town town, Town.Project project) {
        net.minecraft.core.BlockPos chest = TownStorage.stray(level, town, project.waiting, project.waitingItem);
        if (chest == null) {
            return null;
        }
        Component what = project.waitingItem != null ? new net.minecraft.world.item.ItemStack(project.waitingItem).getHoverName()
                : Component.translatable(project.waiting.translationKey());
        return text("stray", TownLife.distance(town.banner(), chest), TownLife.direction(town.banner(), chest), what, TownStorage.BANNER_RADIUS);
    }

    /** Das Haus, das man in dieser Stufe für neue Bewohner baut. */
    private static BuildingType home(Town town) {
        return allowed(town, BuildingType.TOWNHOUSE) ? BuildingType.TOWNHOUSE : BuildingType.HOUSE;
    }

    /** Was zuerst jeder Siedlung fehlt, in dieser Reihenfolge (sobald die Stufe es erlaubt). */
    private static final List<BuildingType> FIRST = List.of(BuildingType.STOREHOUSE, BuildingType.FIELD, BuildingType.LUMBER_HUT, BuildingType.WELL,
            BuildingType.SMITHY, BuildingType.MINE, BuildingType.TAVERN, BuildingType.MARKET);
    /** Wovon eine Siedlung mehrere brauchen kann, wenn es an Arbeit fehlt. */
    private static final List<BuildingType> MORE = List.of(BuildingType.FIELD, BuildingType.LUMBER_HUT, BuildingType.MINE, BuildingType.MARKET);

    /**
     * Alles läuft: Was wäre das Nächste? Erst eine leere Werkstatt besetzen, dann das Nötige bauen, dann Betten, Arbeit und Leute für die
     * nächste Stufe, zuletzt der Thronsaal.
     */
    private static Component next(Town town, int foodDays) {
        Profession vacant = TownLife.vacancy(town, foodDays);
        boolean bed = town.freeBeds() > 0;
        if (vacant != null && vacant != Profession.BUILDER && bed) {
            return text("vacancy", name(java.util.Objects.requireNonNull(vacant.workplace())), name(vacant));
        }
        for (BuildingType type : FIRST) {
            if (allowed(town, type) && countWithSites(town, type) == 0) {
                return text("next_build", name(type));
            }
        }
        TownTier tier = town.tier();
        if (tier == TownTier.CITY) {
            return countWithSites(town, BuildingType.THRONE_HALL) == 0 ? text("next_build", name(BuildingType.THRONE_HALL)) : text("all_well");
        }
        int more = tier.next().residents() - town.residents().size();
        Component stage = Component.translatable(tier.next().translationKey());
        if (!bed) {
            // (steht das Haus schon als Baustelle da, wird es ja bald frei)
            return countWithSites(town, home(town)) > town.count(home(town)) ? text("next_wait", more, stage) : text("next_homes", more, stage, name(home(town)));
        }
        if (vacant != null) {
            return text("next_hire", more, stage, name(vacant));
        }
        BuildingType workshop = workshop(town);
        return workshop == null ? text("next_wait", more, stage) : text("next_work", more, stage, name(workshop));
    }

    /** Eine Werkstatt für noch jemanden: erst eine, die es noch gar nicht gibt, sonst die, von der es am wenigsten gibt ({@code null}: eine ist im Bau). */
    private static @Nullable BuildingType workshop(Town town) {
        for (Town.Project p : town.projects()) {
            if (p.type.jobs() > 0 && p.kind() == Town.Kind.BUILD) {
                return null;
            }
        }
        for (BuildingType type : BuildingType.values()) {
            // (einen Drachenhorst baut, wer Drachen hat – dazu muss der Rat niemanden drängen)
            if (type.jobs() > 0 && type != BuildingType.DRAGON_ROOST && allowed(town, type) && town.count(type) == 0) {
                return type;
            }
        }
        BuildingType best = BuildingType.FIELD;
        for (BuildingType type : MORE) {
            if (allowed(town, type) && town.count(type) < town.count(best)) {
                best = type;
            }
        }
        return best;
    }

    /** Die Kennung eines Rats (für Tests). */
    public static String id(Component advice) {
        return advice.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                ? t.getKey().substring("advice.kingdomsatwar.".length()) : "";
    }

    /** Alle Kennungen (für den Test, dass es zu jeder einen Text gibt). */
    public static final List<String> IDS = List.of("alarm", "uprising", "no_builder", "no_storage", "hungry_one", "hungry", "food_farmer", "food_no_field", "food_field",
            "food_low", "waiting", "waiting_helper", "full", "homeless_one", "homeless", "no_workplace", "no_workplace_yet", "damaged", "no_tree", "glum",
            "vacancy", "next_build", "next_homes", "next_wait", "next_hire", "next_work", "all_well");
}
