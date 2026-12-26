// Der Bluthund (Bloodhound): fängt mit Fleisch Vertrauen, wacht, stellt Banditen. Hält ihm sein Herr einen Steckbrief hin, nimmt er die Fährte
// der Bande auf: Mit der Nase am Boden läuft er voraus, wartet, wenn der Herr zurückbleibt, und schlägt am Lager an.
//
// Wo die Bande lagert, weiß das Heer (Thema war/): Er fragt über den Bus `ask("trail", { player, poster })` und bekommt { x, z, name, gang }
// oder nichts (kalte Fährte); `ask("trail_open", { gang })` sagt alle fünf Sekunden, ob die Jagd noch offen ist (und wo das Lager jetzt steht).
import { play, pose } from "../../core/body.js";
import { ask, emit } from "../../core/bus.js";
import { alive } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { read, write } from "../../core/store.js";
import { actionbar, t } from "../../core/text.js";
import { every, guard } from "../../core/time.js";
import { dist, facing, flat, rand } from "../../core/vec.js";
import { stopWalk, walkTo } from "../../core/walk.js";
import { isTame, nameOf, owns, presentOwner } from "../bond.js";
import { SIT, busy, isYoung, modeOf, order, pet, petOf, resume } from "../pets.js";
import { forgetTarget, onTarget, targetOf } from "../targets.js";
import { groundAt } from "../../world/ground.js";

const HOUND = "kingdomsatwar:bloodhound";
/** So nah am Lager ist die Fährte zu Ende; so weit läuft er voraus; weiter weg vom Herrn sucht er nicht; so weit läuft er auf einmal. */
const ARRIVE = 18, LEAD = 16, LOST = 48, STRIDE = 14, PACE = 0.2;
const KEY = "kaw:trail";
const MEAT = { porkchop: 3, cooked_porkchop: 8, beef: 3, cooked_beef: 8, chicken: 2, cooked_chicken: 6, rabbit: 3, cooked_rabbit: 5, mutton: 2, cooked_mutton: 6 };
const FOOD = { ...Object.fromEntries(Object.entries(MEAT).map(([id, n]) => [`minecraft:${id}`, n])), "kingdomsatwar:venison": 3, "kingdomsatwar:cooked_venison": 8, "kingdomsatwar:raw_sausage": 3, "kingdomsatwar:sausage": 7 };

/** Wer gerade einer Fährte folgt. */
const hunting = new Set();
const whine = hound => sound(hound.dimension, "mob.wolf.whine", hound.location, { volume: 1, pitch: 0.82 });
const bark = (hound, volume = 1.2) => sound(hound.dimension, "mob.wolf.bark", hound.location, { volume, pitch: rand(0.78, 0.86) });

/** Sein Herr hält ihm einen Steckbrief hin. */
export function takeScent(state, player, poster) {
  const { pet: hound } = state;
  hound.lookAt(player.location);
  play(hound, "sniff");
  const trail = hound.dimension.id === "minecraft:overworld" ? ask("trail", { player, poster }) : undefined;
  if (!trail) {
    whine(hound);
    actionbar(player, "§7", t("message.kingdomsatwar.bloodhound.cold", nameOf(hound)));
    return false;
  }
  order(state, 0);
  follow(state, { x: trail.x, z: trail.z, gang: trail.gang });
  write(hound, KEY, state.trail);
  bark(hound);
  actionbar(player, "§6", t("message.kingdomsatwar.bloodhound.trail", nameOf(hound), trail.name ?? "?"));
  emit("feat", { player, id: "adventure/bloodhound_trail" });
  return true;
}
function follow(state, trail) {
  Object.assign(state, { trail, sniff: 20, bark: 40, check: 0, leg: undefined });
  hunting.add(state);
  busy(state);
  pose(state.pet, "trail", true);
}
function endTrail(state, found) {
  const { pet: hound } = state;
  hunting.delete(state);
  state.trail = undefined;
  write(hound, KEY, undefined);
  stopWalk(hound);
  pose(hound, "trail", false);
  resume(state);
  if (!found) return whine(hound);
  play(hound, "bay");
  sound(hound.dimension, "entity.bloodhound.bay", hound.location, { volume: 2.5, pitch: 0.84 });
  const owner = presentOwner(hound);
  if (!owner || dist(owner.location, hound.location) > LOST) return undefined;
  actionbar(owner, "§6", t("message.kingdomsatwar.bloodhound.found", nameOf(hound)));
  return emit("feat", { player: owner, id: "adventure/bloodhound_camp" });
}

/** Ein Tick auf der Fährte: Stück für Stück aufs Lager zu; findet er keinen Weg, schräg daneben. */
function track(state) {
  const { pet: hound, trail } = state, fights = !!targetOf(hound);
  if (fights !== !!state.fights) {                                           // zum Kämpfen braucht er sein eigenes Tempo wieder
    state.fights = fights;
    if (modeOf(hound) !== SIT) hound.triggerEvent(fights ? "kaw:be_follow" : "kaw:be_busy");
  }
  if (modeOf(hound) === SIT || fights) {                             // er soll warten, oder es gibt etwas zu verjagen
    stopWalk(hound);
    state.leg = undefined;
    return;
  }
  const owner = presentOwner(hound), at = hound.location;
  if (!owner || dist(owner.location, at) > LOST) return void stopWalk(hound);
  if ((state.check -= 1) <= 0) {
    state.check = 100;
    const open = ask("trail_open", { gang: trail.gang, entity: hound }, trail);
    if (!open) return void endTrail(state, false);
    if (open.x !== undefined) Object.assign(trail, { x: open.x, z: open.z });
  }
  if (flat(at, trail) < ARRIVE) return void endTrail(state, true);
  if (dist(owner.location, at) > LEAD) {                                     // der Herr ist zurückgeblieben: warten und nach ihm bellen
    stopWalk(hound);
    state.leg = undefined;
    hound.lookAt(owner.location);
    if ((state.bark -= 1) <= 0) {
      state.bark = rand(50, 80);
      bark(hound);
    }
    return;
  }
  if (!state.leg) {
    const heading = Math.atan2(trail.z - at.z, trail.x - at.x) + (state.detour ?? 0) * Math.PI / 180, step = Math.min(STRIDE, flat(at, trail));
    const x = Math.floor(at.x + Math.cos(heading) * step), z = Math.floor(at.z + Math.sin(heading) * step);
    // (unter den Bäumen hindurch, aber über das Wasser: Auf den Grund eines Sees fände er keinen Weg)
    const ground = groundAt(hound.dimension, x, z);
    state.leg = { x: x + 0.5, y: (ground ? ground.y + ground.water : at.y) + 1, z: z + 0.5, left: 160 };
  }
  const { leg } = state, way = walkTo(hound, leg, { speed: PACE, reach: 2, jump: false });
  if (way === "there") Object.assign(state, { leg: undefined, detour: 0 });
  else if (way === "lost" || (leg.left -= 1) <= 0) {                         // geradeaus geht es nicht: 35° oder 70° zur Seite
    const turns = [35, -35, 70, -70, 0];
    state.detour = turns[(turns.indexOf(state.detour ?? 0) + 1) % turns.length];
    state.leg = undefined;
  }
  if ((state.sniff -= 1) <= 0) {
    state.sniff = rand(50, 90);
    play(hound, "sniff");
  }
  if (state.age % 4 === 0) {
    const ahead = facing(hound.getRotation().y);
    particle(hound.dimension, "dust", { x: at.x + ahead.x * 0.7 + rand(-0.15, 0.15), y: at.y + 0.08, z: at.z + ahead.z * 0.7 + rand(-0.15, 0.15) }, { color: 0xA0442E, size: 0.8 });
  }
}
every(1, () => {
  for (const state of hunting) {
    if (!state.pet.isValid || !state.trail) hunting.delete(state);
    else if (alive(state.pet)) guard("Fährte", track)(state);
  }
}, "Fährten");

onTarget(HOUND);
pet(HOUND, {
  food: Object.keys(FOOD), chance: 4, heal: item => 2 * (FOOD[item.typeId] ?? 2), rest: "sit", hint: "kaw.begleiter.bloodhound.hint",
  rules: [{
    name: "scent", when: ({ entity, player, item }) => item?.typeId === "kingdomsatwar:wanted_poster" && owns(player, entity) && !isYoung(entity),
    run: ({ entity, player, item }) => takeScent(petOf(entity), player, item),
  }],
  load(state) {
    if (isTame(state.pet)) pose(state.pet, "tame", true);
    const trail = read(state.pet, KEY, undefined);
    if (trail) follow(state, trail);
  },
  tamed: state => pose(state.pet, "tame", true),
  // Wer ihn auf der Fährte sitzen lässt und dann weiterschickt, schickt ihn wieder auf die Fährte
  ordered: (state, mode) => state.trail && mode !== SIT && busy(state),
  tick(state) {
    const { pet: hound } = state, angry = !!targetOf(hound);
    if (angry !== state.angry) pose(hound, "angry", (state.angry = angry));
    if (isTame(hound) && !state.collar) pose(hound, "tame", (state.collar = true));
    if (modeOf(hound) === SIT) forgetTarget(hound);
  },
});
