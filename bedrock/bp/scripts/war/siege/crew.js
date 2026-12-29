// Soldaten als Bedienmannschaft (Java: siege/SiegeCrew), befehligt mit dem Kommandostab – oder über das Fenster des Geräts:
//
//   Stab auf die eigene, leere Waffe      der nächste freie Soldat eilt herbei und bemannt sie (Belagerungsknechte zuerst: Sie laden schneller nach)
//   Stab auf die bemannte Waffe           sie wartet auf ein Ziel – dann auf einen Gegner, eine Stelle oder in den Himmel (freies Feuer) zeigen
//   geduckt auf die Waffe                 die Mannschaft tritt ab
//   Stab auf Turm oder Wagen              so viele freie Krieger steigen auf, wie Platz ist; ist der Turm besetzt, zeigt man danach auf die Mauer
//
// Ohne Befehl nimmt die Mannschaft Gegner in Reichweite selbst unter Beschuss. Belagerungsknechte bessern beschädigte Geräte in ihrer Nähe aus.
import { system, world } from "@minecraft/server";
import { alive } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { lookedAt } from "../../core/ray.js";
import { actionbar, tell } from "../../core/text.js";
import { mountBelow } from "../../core/riding.js";
import { duty, isFoe } from "../army/brain.js";
import { nameOf as manOf, order, salute, troops } from "../army/men.js";
import { occupied, onBaton } from "../army/orders.js";
import { COMMAND, FOLLOW, HOLD } from "../army/types.js";
import { gesture, hands, rest } from "../blows.js";
import { everyFighter, fighterOf } from "../fighter.js";
import { go, halt, pace, turnTo } from "../march.js";
import { scene } from "../scene.js";
import { forward, reach as throwReach, strikes } from "./aim.js";
import { ahead, breakable, ramHits } from "./impacts.js";
import { touches } from "../../companions/inputs.js";
import { K, S, aimAt, chores, crew, engineOf, everyEngine, fire, loaded, mendEngine, muzzle, nameOf, ownerOf, pages, pull, ready, riders, setOwner, share, since, steer, stir, turnToward, vehicles } from "./engine.js";

const SELECT = 600, RANGE = 160, SHOTS = 12, WALK = 600, SIGHT = 64;
/** Spieler -> { g, until }: die gewählte Waffe */
const chosen = new Map();
const yawTo = (from, to) => Math.atan2(from.x - to.x, to.z - from.z) * 180 / Math.PI;
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const say = (player, color, text) => actionbar(player, color, text);

// ------------------------------------------------------------------------------------------------ Auf- und absteigen
/** Der Soldat gehört jetzt zu diesem Gerät (`undefined`: zu keinem mehr). */
function post(f, g) {
  f.gun = g?.id;
  f.gunAt = system.currentTick;
  if (g) return;
  rest(f, 0);
  hands(f, 0);
  halt(f);
}
occupied.push(f => !!f.gun);
/** Ruft Leute zum Gerät. */
export function summon(g, men) {
  g.orders.boarding = [...(g.orders.boarding ?? []), ...men.map(f => f.id)];
  for (const f of men) {
    f.target = undefined;
    post(f, g);
    order(f, HOLD);
  }
  stir(g);
}
/** Wer frei ist, die Nächsten zuerst; Belagerungsknechte zählen, als stünden sie fünfmal so nah. */
export function freeMen(player, g, n) {
  const p = g.entity.location;
  return troops(player.id, player.dimension, player.location, COMMAND).filter(f => !f.gun && f.entity.isValid && !f.entity.hasComponent("minecraft:riding") && !f.tent)
    .map(f => [flat(f.entity.location, p) ** 2 * (f.me.t === "engineer" ? 0.2 : 1), f]).sort((a, b) => a[0] - b[0]).slice(0, n).map(([, f]) => f);
}
export const soldiersOn = g => riders(g).filter(r => r.typeId !== "minecraft:player").map(fighterOf).filter(Boolean);
/** Alle Soldaten steigen ab; `follow`: und folgen ihrem Herrn, sonst halten sie dort Stellung. */
export function dismountAll(g, follow = true) {
  const men = soldiersOn(g), ride = g.entity.getComponent("minecraft:rideable");
  for (const f of everyFighter()) if (f.gun === g.id && !men.includes(f)) post(f);
  g.orders = {};
  for (const f of men) {
    ride?.ejectRider(f.entity);
    post(f);
    order(f, follow ? FOLLOW : HOLD);
  }
  return men.length;
}
crew.clear = g => void dismountAll(g, false);

duty((f, now) => {
  if (!f.gun) return f.me.t === "engineer" && !f.target ? tinker(f, now) : false;
  const g = engineOf({ id: f.gun });
  if (!g?.entity.isValid) return post(f), false;
  const on = mountBelow(f.entity);
  if (on?.id === g.id) {
    hands(f, g.type.vehicle && riders(g)[0]?.id !== f.id || g.type.sits ? 0 : 8);
    f.target = undefined;
    return 10;
  }
  const waiting = g.orders.boarding ?? [];
  if (!waiting.includes(f.id) || now - f.gunAt > WALK) {
    g.orders.boarding = waiting.filter(id => id !== f.id);
    return post(f), false;
  }
  const near = g.type.wide / 2 + 2.2;
  if (flat(f.entity.location, g.entity.location) > near) {
    go(f, g.entity, { speed: pace(f.type.speed, 1.15), reach: near - 0.4 });
    return 6;
  }
  halt(f);
  g.orders.boarding = waiting.filter(id => id !== f.id);
  if (riders(g).length >= g.type.seats || !g.entity.getComponent("minecraft:rideable")?.addRider(f.entity)) return post(f), false;
  rest(f, g.type.sits ? 0 : 3);
  const p = g.entity.location;
  order(f, HOLD, p);
  if (!g.type.vehicle) salute(f);
  sound(g.entity.dimension, "armor.equip_chain", p, { volume: 0.8, pitch: 0.9 + Math.random() * 0.2 });
  stir(g);
  return 10;
});
// Ein Soldat, der (nach dem Laden der Welt) schon am Gerät steht, gehört zu ihm
chores.push((g, now) => {
  if (now % 40) return;
  for (const f of soldiersOn(g)) {
    if (f.gun !== g.id) post(f, g);
    rest(f, g.type.sits ? 0 : 3);
  }
});

// ------------------------------------------------------------------------------------------------ Der Belagerungsknecht
const SEARCH = 16;
function tinker(f, now) {
  if (f.tinker && (!f.tinker.entity.isValid || share(f.tinker) >= 0.995 || flat(f.entity.location, f.tinker.entity.location) > 24)) {
    if (f.tinker.entity.isValid && share(f.tinker) >= 0.995) salute(f);
    f.tinker = undefined;
  }
  if (!f.tinker) {
    if (now < (f.looked ?? 0)) return false;
    f.looked = now + 40;
    let low = SEARCH;
    for (const g of everyEngine()) {
      if (!g.entity.isValid || share(g) >= 0.995 || ownerOf(g) !== f.side.lord || g.entity.dimension.id !== f.entity.dimension.id || f.me.m !== FOLLOW && f.me.p && Math.hypot(g.entity.location.x - f.me.p[0], g.entity.location.z - f.me.p[2]) > 14) continue;
      const d = flat(g.entity.location, f.entity.location);
      if (d < low) [low, f.tinker] = [d, g];
    }
    if (!f.tinker) return false;
  }
  const g = f.tinker, near = g.type.wide / 2 + 1.5;
  if (flat(f.entity.location, g.entity.location) > near) {
    if (go(f, g.entity, { speed: pace(f.type.speed), reach: near - 0.3 }) === "stuck") f.tinker = undefined;
    return 10;
  }
  halt(f);
  turnTo(f, g.entity.location);
  // alle zehn Ticks ein Hammerschlag auf seiner Seite der Waffe: Es klopft, und Splitter fliegen
  const p = g.entity.location, q = f.entity.location, far = flat(p, q) || 1, side = g.type.wide * 0.4 / far, at = { x: p.x + (q.x - p.x) * side, y: p.y + 0.7, z: p.z + (q.z - p.z) * side };
  gesture(f.entity, "smash");
  particle(g.entity.dimension, "block", at, { block: "minecraft:oak_planks", count: 6, spread: 0.2, speed: 0.05 });
  sound(g.entity.dimension, "hit.wood", at, { volume: 0.9, pitch: 0.9 + Math.random() * 0.3 });
  mendEngine(g, 0.0075);
  return 10;
}

// ------------------------------------------------------------------------------------------------ Was die Mannschaft tut
const inRange = (g, at) => {
  const from = muzzle(g), far = flat(at, from), dy = at.y - from.y;
  if (g.type.lobs) return far >= throwReach(g.type, g.type.min, dy) * 0.9 && far <= throwReach(g.type, g.type.max, dy);
  return g.type.id === "ballista" && far <= SIGHT && !strikes(g.entity.dimension, from, { x: at.x, y: at.y + 0.5, z: at.z });
};
/** Wohin zielen, damit das Geschoss trifft, wo der Laufende dann ist. */
function lead(g, target) {
  const p = target.location, v = target.getVelocity(), at = { x: p.x, y: p.y + target.getAABB().extent.y * 0.8, z: p.z }, far = flat(at, muzzle(g)), speed = g.type.lobs ? Math.max(0.5, g.power * Math.cos(g.type.angle * Math.PI / 180)) : g.type.max, ticks = far / speed;
  // ein Bolzen sinkt unterwegs ein wenig: Die Mannschaft hält etwas höher
  return { x: at.x + v.x * ticks * 0.8, y: at.y + (g.type.lobs ? 0 : g.type.fall / 2 * ticks * (ticks + 1)), z: at.z + v.z * ticks * 0.8 };
}
function enemyFor(g, f) {
  const p = g.entity.location, most = g.type.lobs ? throwReach(g.type, g.type.max) : SIGHT;
  let best, low = Infinity;
  for (const seen of scene(g.entity.dimension, p)) {
    if (!seen.e.isValid || !isFoe({ ...f, me: { ...f.me, m: FOLLOW } }, seen)) continue;
    const d = flat(seen.p, p);
    if (d < low && d <= most && alive(seen.e) && inRange(g, seen.p)) [low, best] = [d, seen.e];
  }
  return best;
}
crew.drive = (g, f, now) => {
  if (!f) return 0;
  const { orders: o, type } = g;
  if (f.me.t === "engineer") aid(g, f, now);
  if (type.id === "siege_tower") return vehicles.storm(g, f, now);
  if (type.vehicle) return 0;
  if (type.id === "battering_ram") return ramming(g, now);
  let aim;
  const target = o.target && world.getEntity(o.target);
  if (target?.isValid && alive(target) && inRange(g, target.location)) aim = lead(g, target);
  else o.target = undefined;
  if (!aim && o.at) {
    if ((o.shots ?? 0) >= SHOTS || !inRange(g, o.at)) o.at = undefined, o.shots = 0;
    else aim = o.at;
  }
  if (!aim) {
    if (now >= (o.look ?? 0)) {
      o.look = now + 20;
      o.auto = enemyFor(g, f)?.id;
    }
    const enemy = o.auto && world.getEntity(o.auto);
    if (enemy?.isValid && alive(enemy)) aim = lead(g, enemy);
  }
  g.active = !!aim;
  if (!aim) return 0;
  const left = turnToward(g, yawTo(g.entity.location, aim), type.turn);
  if (now % 3 === 0) aimAt(g, aim);
  if (left < 2.5 && ready(g) && loaded(g)) fire(g, f.entity);
  return 0;
};
/** Ein Belagerungsknecht an der Winde: Er lädt um die Hälfte schneller nach und bessert nebenbei aus. */
function aid(g, f, now) {
  if (g.type.ammo && now % 2 === 0 && since(g, now) > g.type.release + 4 && since(g, now) < g.type.reload - 1) g.fired--;
  if (share(g) < 1 && now % 40 === 0) {
    mendEngine(g, 0.015);
    gesture(f.entity, "smash");
    sound(g.entity.dimension, "hit.wood", g.entity.location, { volume: 0.7 });
  }
}
/** Steht vor dem Widderkopf etwas, das er brechen kann? */
const gateAhead = (g, wide = 0) => ahead(g.entity.dimension, muzzle(g), forward(g.yaw), wide).some(([block]) => ramHits(block) > 0 && breakable(block, 1199));
/** Die Rammböcke der Mannschaften ringsum rollen vom offenen Tor zurück (realm/storm.js). */
export function makeWay(dimension, at) {
  for (const g of everyEngine()) {
    if (g.type.id !== "battering_ram" || !g.entity.isValid || g.entity.dimension.id !== dimension.id || flat(g.entity.location, at) > 8 || !soldiersOn(g).length) continue;
    g.orders = { retreat: system.currentTick + 110 };
    stir(g);
  }
}
/** Es geht nicht weiter: Nach fünf Sekunden erfährt es der Herr. */
function stalled(g, now) {
  const { orders: o } = g, lord = now - (o.stalled ??= now) > 100 && !o.told && ownerOf(g) && world.getEntity(ownerOf(g));
  if (!lord?.isValid) return;
  o.told = true;
  tell(lord, "§e", K("stuck", nameOf(g)));
}
function ramming(g, now) {
  // das Tor ist gefallen: ein paar Blöcke zurück, damit das Heer hindurchkommt
  if (g.orders.retreat) return now < g.orders.retreat ? -1 : (g.orders = {}, 0);
  const { orders: o, entity } = g, gate = now % 5 === 0 || g.releaseAt ? (g.gate = gateAhead(g)) : g.gate;
  if (!o.at) {
    if (gate && ready(g)) fire(g, riders(g)[0]);
    return 0;
  }
  g.active = true;
  const far = flat(o.at, entity.location), head = muzzle(g);
  // kommt er voran, zählen die Stöße neu: Ein Baum auf dem Weg soll ihn nicht den Befehl kosten
  if (!o.from || flat(o.from, entity.location) > 1) Object.assign(o, { from: { ...entity.location }, shots: 0, stalled: undefined, told: false });
  if (gate || Math.hypot(head.x - o.at.x, head.y - o.at.y, head.z - o.at.z) < 0.6) {
    if (ready(g)) fire(g, riders(g)[0]);
    if (!gate && (o.idle = (o.idle ?? 0) + 1) > 80) g.orders = {}, g.active = false;       // das Tor ist offen
    return 0;
  }
  o.idle = 0;
  if ((o.shots ?? 0) >= SHOTS * 2) return g.orders = {}, g.active = false, 0;
  // ein Stamm oder Zaun neben der Mitte: Auch den stößt er um (gibt das nach sechs Stößen den Weg nicht frei, geht es außen herum)
  if (!g.route && (o.shots ?? 0) < 6 && g.barrier === "wall" && !g.speed && (now % 5 ? g.beside : (g.beside = gateAhead(g, 1)))) {
    if (ready(g)) fire(g, riders(g)[0]);
    return 0;
  }
  const yaw = steer(g, o.at, now);
  if (yaw === undefined) return stalled(g, now), 0;
  return turnToward(g, yaw, g.type.turn) < 20 && far > 1 ? 1 : 0;
}

// ------------------------------------------------------------------------------------------------ Kommandostab
/** Worauf zeigt der Spieler in der Ferne? { entity } oder { at } oder {} (Himmel). */
function farSight(player, target) {
  if (target.entity) return { entity: target.entity };
  const hit = lookedAt(player, RANGE);
  return hit ? { at: hit.point } : {};
}
const chime = player => sound(player.dimension, "note.bell", player.location, { volume: 0.6, pitch: 1.2 });
/** Der Befehl für die gewählte Waffe. */
export function command(player, g, { entity, at }) {
  const name = nameOf(g), p = entity?.location ?? at;
  if (g.type.id === "siege_tower") {
    g.orders = { ...g.orders, at: p, idle: 0 };
    say(player, "§6", S(p ? "crew.siege_tower" : "crew.halt", name));
  } else if (entity) {
    g.orders = { target: entity.id };
    say(player, "§6", S("crew.attack", name, entity.nameTag || { translate: entity.localizationKey }));
  } else if (at) {
    if (g.type.id !== "battering_ram" && !inRange(g, at)) return void say(player, "§c", S("crew.out_of_range", name));
    g.orders = { at };
    say(player, "§6", S(g.type.id === "battering_ram" ? "crew.ram" : "crew.bombard", name));
  } else {
    g.orders = {};
    say(player, "§6", S("crew.free", name));
  }
  if (p) particle(player.dimension, "angry_villager", { ...p, y: p.y + 0.5 }, { count: 4, spread: 0.3 });
  chime(player);
  stir(g);
  return true;
}
/** `baton`: Er hat den Stab in der Hand (sonst sagt ihm der Satz, dass er ihn braucht). */
export function choose(player, g, baton = false) {
  chosen.set(player.id, { g, until: system.currentTick + SELECT });
  const p = g.entity.location, tower = g.type.id === "siege_tower";
  particle(g.entity.dimension, "happy_villager", { ...p, y: p.y + g.type.tall + 0.3 }, { count: 8, spread: 0.4 });
  say(player, "§6", baton ? S(tower ? "crew.selected.siege_tower" : "crew.selected", nameOf(g)) : K(tower ? "chosen.tower" : "chosen", nameOf(g)));
}
/** Bemannt eine leere Waffe oder ruft Leute an Bord. */
export function man(player, g) {
  const room = g.type.seats - riders(g).length - (g.orders.boarding?.length ?? 0), men = room > 0 ? freeMen(player, g, g.type.vehicle ? room : 1) : [];
  if (!men.length) return void say(player, room > 0 ? "§c" : "§7", S(room > 0 ? "crew.nobody" : g.type.vehicle ? "crew.full" : "crew.occupied", nameOf(g)));
  summon(g, men);
  salute(men[0]);
  if (g.type.vehicle) say(player, "§6", S(g.type.id === "siege_tower" ? "crew.boarding.siege_tower" : "crew.boarding", men.length, nameOf(g)));
  else say(player, "§6", S("crew.assigned", manOf(men[0].me), nameOf(g)));
  if (g.type.id === "siege_tower") chosen.set(player.id, { g, until: system.currentTick + SELECT });
  return true;
}
export function dismiss(player, g) {
  const men = soldiersOn(g), n = dismountAll(g);
  chosen.delete(player.id);
  if (g.type.vehicle) say(player, "§7", S(n ? "crew.unboard" : "crew.empty", ...(n ? [n, nameOf(g)] : [nameOf(g)])));
  else say(player, "§7", n ? S("crew.dismissed", manOf(men[0].me), nameOf(g)) : S("crew.nobody"));
}
// Am Handy: Wer selbst an der Waffe steht, löst sie mit dem Stab aus (nicht überall gibt es beim Reiten einen Sprungknopf)
onBaton(player => touches(player) && pull(player));
onBaton((player, target, sneaking) => {
  const g = target.weapon && Math.hypot(target.weapon.location.x - player.location.x, target.weapon.location.z - player.location.z) < 14 && engineOf(target.weapon);
  if (g) {
    if (ownerOf(g) && ownerOf(g) !== player.id) return say(player, "§c", S("not_yours")), true;
    if (!ownerOf(g)) setOwner(g, player.id);
    const manned = soldiersOn(g).length > 0;
    if (sneaking && (manned || g.type.vehicle || g.orders.boarding?.length)) return dismiss(player, g), true;
    if (manned && (!g.type.vehicle || g.type.id === "siege_tower" && (riders(g).length >= g.type.seats || !freeMen(player, g, 1).length))) return choose(player, g, true), true;
    if (riders(g).some(r => r.typeId === "minecraft:player") && !g.type.vehicle) return say(player, "§7", S("crew.occupied", nameOf(g))), true;
    return man(player, g), true;
  }
  const pick = chosen.get(player.id);
  if (!pick) return false;
  chosen.delete(player.id);
  if (system.currentTick > pick.until || !pick.g.entity.isValid || !soldiersOn(pick.g).length && !pick.g.orders.boarding?.length) return false;
  return command(player, pick.g, farSight(player, target)), true;
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => void chosen.delete(playerId));

// Dasselbe im Fenster des Geräts, für alle, die keinen Stab zur Hand haben
pages.push((g, player) => {
  if (ownerOf(g) && ownerOf(g) !== player.id) return [];
  const men = soldiersOn(g).length, icon = "textures/kaw/item/command_baton", out = [];
  if (g.type.seats > riders(g).length) out.push({ text: K(g.type.vehicle ? "call_all" : "call"), info: K("call.info", freeMen(player, g, 20).length), icon, run: () => man(player, g) });
  if (men && (g.type.weapon !== false && !g.type.vehicle || g.type.id === "siege_tower")) out.push({ text: K("aim"), icon: "textures/items/spyglass", info: K("aim.info"), run: () => choose(player, g) });
  if (men) out.push({ text: K("send_off"), info: K("send_off.info", men), icon: "textures/items/leather_boots", run: () => dismiss(player, g) });
  return out;
});

