// Krieg und Reiche: Soldaten, Heerlager, Reiche, Burgen, Belagerung, Turnier, Kopfgeld, Piraten.
//
// Was andere Themen benutzen können (Fragen und Nachrichten über core/bus.js, damit niemand diesen Ordner importieren muss):
//   ask("army", { player }, 0)            wie viele Soldaten er hat
//   ask("owner", { entity })              wem ein Soldat dient
//   on("recruited", …), on("soldier_kill", …)
import "./army/men.js";
import "./army/orders.js";
import "./army/windows.js";
import "./army/mercenaries.js";
import "./army/follow.js";
import "./army/surgeon.js";
import "./army/loans.js";
import "./camp/camp.js";
