// Gefangenschaft: Ein eigener Soldat, den ein Krieger eines Reichs niederstreckt, ist manchmal nicht tot, sondern gefangen – mit Namen, Rang und allem, was er
// bei sich trug. Beim Gesandten des Reichs löst ihn sein Herr aus (envoy.js); mehr als sechs hält kein Kerker, dann sind die ältesten verloren.
import { chance } from "../../core/vec.js";
import { everyone } from "../../core/everyone.js";
import { t, tell } from "../../core/text.js";
import { nameOf } from "../army/men.js";
import { lastRites } from "../army/wounds.js";
import { fighterOf } from "../fighter.js";
import { CAPTURE, MAX_PRISONERS } from "./diplomacy.js";
import { fullName } from "./realms.js";
import { isConquered, prisoners, save } from "./state.js";

/** Das Reich nimmt den Mann gefangen. (Sein Ross gehört nun dem Herrn, steed.js: Käme er frei und wüsste noch davon, holte er es sich unter ihm weg.) */
export function imprison(me, realm) {
  const { n, e, p, at, d, h, tent, st, os, ...man } = me, cell = prisoners(realm.id, me.o);
  cell.push(man);
  while (cell.length > MAX_PRISONERS) cell.shift();
  save();
  const lord = everyone().find(player => player.id === me.o);
  if (lord) tell(lord, "§6", t("diplomacy.kingdomsatwar.captured", nameOf(me), fullName(realm)));
}
lastRites.push((f, event) => {
  const { me } = f, by = fighterOf(event.damageSource?.damagingEntity);
  if (!me?.n || me.lv || !by?.w || by.w.lord || isConquered(by.realm.id) || !chance(CAPTURE)) return false;
  imprison(me, by.realm);
  return true;
});
