// Krieg und Reiche: Soldaten, Heerlager, Reiche, Burgen, Belagerung, Turnier, Kopfgeld, Piraten.
//
// Was andere Themen benutzen können (Fragen und Nachrichten über core/bus.js, damit niemand diesen Ordner importieren muss):
//   ask("army", { player }, 0)            wie viele Soldaten er hat
//   ask("owner", { entity })              wem ein Soldat dient
//   ask("conquered", { realm }, false)    ist die Burg dieses Reichs erobert?
//   on("recruited", …), on("soldier_kill", …)
//   on("castle_taken", { player, realm, castle }), on("realm_treaty", { player, realm, treaty }), on("raid", { phase, won, players })
import "./fuse.js";
import "./army/men.js";
import "./army/orders.js";
import "./army/windows.js";
import "./army/mercenaries.js";
import "./army/villageguards.js";
import "./army/follow.js";
import "./army/surgeon.js";
import "./army/loans.js";
import "./army/glance.js";
import "./camp/camp.js";
import "./realm/flag.js";
import "./realm/warriors.js";
import "./realm/lordfight.js";
import "./realm/castle.js";
import "./realm/envoy.js";
import "./realm/land.js";
import "./realm/lordwindows.js";
import "./realm/reign.js";
import "./realm/towers.js";
import "./realm/raids.js";
import "./plans/wars.js";
import "./realm/watch.js";
import "./realm/storm.js";
import "./realm/villages.js";
import "./realm/captives.js";
import "./realm/map.js";
import "./siege/index.js";
import "./tourney/index.js";
import "./bounty/index.js";
import "./admin.js";
