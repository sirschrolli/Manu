// Die Siedlung: Städte und Dörfer, Bürger, Baumeister, Händler, Herberge, Karawanen.
//
// Für andere Themen (vor allem war/):
//   import { … } from "../town/api.js";
//     townAt(dimensionId, ort), ownTown(playerId), ruled(playerId), rules(town, playerId)     Siedlungen finden, wer dort etwas zu sagen hat
//     radius(town), contains(town, dimensionId, ort), tier(town)                              Grenzen und Stufe
//     stock(town), take(town, baustoff, einheiten), countItem, takeItem, store                Lager (Baustoffe: 0 Holz, 1 Stein, 2 Metall)
//     people(town), citizensOf(town), spawnCitizen(town, beruf), dismiss(town, bürger)        Bürger
//     buildings(town, "barracks"), spotIn(town, bau, "work")                                  Gebäude und ihre Stellen
//     garrison.count = town => …, garrison.defend = (town, angreifer) => …                    war/ meldet hier seine Wachen an
//     town.rule.fiefs                                                                         Zahl der Lehensdörfer (trägt war/ ein)
//   Nachrichten (core/bus.js): town_founded, town_building, town_moved, town_disbanded, recruited, crowned, feat; hört auf: town_alarm { town },
//   reputation { player, amount }, person_placed (Dorfbewohner), survey (Vermessungsstab). Fragen: town, crown, reputation, owner, may_break, meter.
import "./api.js";
import "./founding.js";
import "./citizens.js";
import "./life.js";
import "./reign.js";
import "./jobs/builder.js";
import "./jobs/farmer.js";
import "./jobs/lumberjack.js";
import "./jobs/miner.js";
import "./jobs/shops.js";
import "./windows.js";
import "./blueprint.js";
import "./coronation.js";
import "./admin.js";
import "./tick.js";
import "./wares.js";
import "./villagers.js";
import "./keepers.js";
import "./traders.js";
import "./umbrer.js";
import "./merfolk.js";
import "./inn.js";
import "./travelers.js";
import "./stall.js";
import "./maptable.js";
import "./architect.js";
