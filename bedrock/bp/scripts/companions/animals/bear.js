// Der Bär (Bear, wie der Eisbär): friedlich – außer man kommt einer Mutter mit Jungem zu nahe. Wer ein Junges schlägt, hat alle Bären gegen sich.
import { creature } from "../creatures.js";
import { everyone } from "../../core/everyone.js";
import { dist } from "../../core/vec.js";
import { isYoung } from "../pets.js";
import { outrage } from "../targets.js";
import { likeTheOthers } from "./herd.js";
import { angered, fighter } from "./temper.js";

const BEAR = "kingdomsatwar:bear";
/** So nah am Jungen (acht Blöcke) wacht sie; so nah darf ein Spieler nicht kommen. */
const CUB = 8, NEAR = 11, WATCH = 200;
const bearsBy = bear => bear.dimension.getEntities({ type: BEAR, location: bear.location, maxDistance: 16 });

function guard(state, on) {
  if (!!state.guards === on) return;
  state.guards = on;
  state.pet.triggerEvent(on ? "kaw:be_guard" : "kaw:be_calm");
}
fighter(BEAR, { cry: ["mob.polarbear.warning", 1, 1], helps: state => isYoung(state.pet) });
creature(BEAR, {
  every: 20,
  spawn: likeTheOthers,
  hurt(state, event) {
    const foe = event.damageSource.damagingEntity;
    if (!foe?.isValid || !isYoung(state.pet)) return;
    angered(state, event);
    outrage(foe, WATCH);
    for (const other of bearsBy(state.pet)) if (!isYoung(other)) other.triggerEvent("kaw:be_guard");
  },
  tick(state) {
    const { pet: bear } = state;
    if (isYoung(bear)) return;
    const near = everyone().some(p => p.dimension.id === bear.dimension.id && dist(p.location, bear.location) < NEAR);
    if (near) guard(state, bearsBy(bear).some(other => isYoung(other) && dist(other.location, bear.location) < CUB));
    else if (state.guards && state.age % 200 < 20) guard(state, false);
  },
});
