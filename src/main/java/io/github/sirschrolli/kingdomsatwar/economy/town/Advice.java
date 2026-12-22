package io.github.sirschrolli.kingdomsatwar.economy.town;

import io.github.sirschrolli.kingdomsatwar.economy.citizen.CitizenEntity;
import io.github.sirschrolli.kingdomsatwar.economy.citizen.Idle;
import io.github.sirschrolli.kingdomsatwar.war.Reign;
import io.github.sirschrolli.kingdomsatwar.war.ReignState;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * Der Rat des Vogts (seit 1.0 Beta 18): was der Siedlung am meisten fehlt und was man dagegen tun kann – das Dringendste zuerst. Er steht
 * im Stadtfenster unter der Übersicht. Vorher musste man selbst herausfinden, warum niemand baute oder arbeitete.
 */
public final class Advice {
    /** Mehr Ratschläge auf einmal helfen niemandem. */
    public static final int MOST = 6;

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
        List<net.minecraft.core.BlockPos> stores = TownStorage.containers(level, town);
        if (stores.isEmpty()) {
            out.add(text("no_storage", TownStorage.BANNER_RADIUS));
        }
        // Essen: erst der Hunger, dann der drohende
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
        int farmers = TownLife.employed(town, Profession.FARMER);
        int days = TownFood.days(pantry, TownLife.eaters(level, town), TownLife.meal(town));
        if (!stores.isEmpty()) {
            if (hungry > 0) {
                out.add(text(farmers > 0 ? "hungry" : "hungry_no_farmer", hungry, name(BuildingType.FIELD), name(Profession.FARMER)));
            } else if (residents > 0 && days < 2) {
                out.add(text(farmers > 0 ? "food_low" : "food_low_no_farmer", name(BuildingType.FIELD), name(Profession.FARMER)));
            }
        }
        // die Baustelle wartet
        if (!town.projects().isEmpty() && town.count(Profession.BUILDER) > 0) {
            Town.Project project = town.projects().getFirst();
            if (project.waiting != null || project.waitingItem != null) {
                TownView.Lack lack = TownView.lack(level, town, project);
                Component what = lack.any() ? lack.describe() : project.waiting != null ? Component.translatable(project.waiting.translationKey())
                        : new net.minecraft.world.item.ItemStack(project.waitingItem).getHoverName();
                Profession helper = project.waiting == null ? null : project.waiting == Material.WOOD ? Profession.LUMBERJACK : Profession.MINER;
                if (helper != null && TownLife.employed(town, helper) == 0) {
                    out.add(text("waiting_helper", TownManager.name(project), what, name(helper)));
                } else {
                    out.add(text("waiting", TownManager.name(project), what));
                }
            }
        }
        if (full > 0) {
            out.add(text("full", name(BuildingType.STOREHOUSE)));
        }
        int homeless = TownLife.homeless(town);
        if (homeless > (town.tier() == TownTier.CAMP ? Town.CAMP_BEDS - 1 : 0) && town.freeBeds() <= 0 || homeless > 0 && town.tier() != TownTier.CAMP) {
            out.add(text(homeless == 1 ? "homeless_one" : "homeless", homeless, name(BuildingType.HOUSE)));
        }
        // wer keine Werkstatt hat
        for (Town.Resident r : town.residents()) {
            BuildingType workplace = r.profession().workplace();
            if (workplace != null && r.work().isEmpty()) {
                out.add(text("no_workplace", r.name(), name(r.profession()), name(workplace)));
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
        // eine Werkstatt steht leer
        for (Profession profession : Profession.values()) {
            BuildingType workplace = profession.workplace();
            if (workplace != null && TownManager.freeWorkplace(town, profession) != null) {
                out.add(text("vacancy", name(workplace), name(profession)));
                break;
            }
        }
        if (town.projects().isEmpty() && town.count(Profession.BUILDER) > 0) {
            out.add(next(town));
        }
        return out.size() > MOST ? List.copyOf(out.subList(0, MOST)) : out;
    }

    /** Alles läuft: Was wäre das Nächste? Erst das Nötige, dann Platz für die nächste Stufe, zuletzt die Krone. */
    private static Component next(Town town) {
        if (town.count(BuildingType.STOREHOUSE) == 0) {
            return text("next_build", name(BuildingType.STOREHOUSE));
        }
        if (town.count(BuildingType.FIELD) == 0) {
            return text("next_build", name(BuildingType.FIELD));
        }
        if (town.count(BuildingType.LUMBER_HUT) == 0) {
            return text("next_build", name(BuildingType.LUMBER_HUT));
        }
        TownTier tier = town.tier();
        for (BuildingType type : new BuildingType[] {BuildingType.WELL, BuildingType.SMITHY, BuildingType.MINE, BuildingType.TAVERN,
                BuildingType.MARKET}) {
            if (type.tier().ordinal() <= tier.ordinal() && town.count(type) == 0) {
                return text("next_build", name(type));
            }
        }
        if (tier != TownTier.CITY) {
            int more = tier.next().residents() - town.residents().size();
            BuildingType home = tier.ordinal() >= BuildingType.TOWNHOUSE.tier().ordinal() ? BuildingType.TOWNHOUSE : BuildingType.HOUSE;
            return text(town.freeBeds() < more ? "next_homes" : "next_hire", more, Component.translatable(tier.next().translationKey()), name(home));
        }
        return text(town.count(BuildingType.THRONE_HALL) == 0 ? "next_build" : "all_well", name(BuildingType.THRONE_HALL));
    }
}
