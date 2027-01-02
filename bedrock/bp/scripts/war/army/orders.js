// Der Kommandostab. Antippen, wohin man zeigt:
//   auf einen Gegner      Angriff            auf den Boden     Stellung halten (geduckt: Streife)
//   in den Himmel         alle folgen        geduckt in den Himmel: alle kehren heim in die Garnison
//   an einem Soldaten     wie es ihm geht    geduckt: entlassen (windows.js)
//   auf eine eigene Belagerungswaffe: bemannen, zielen, abziehen (siege/crew.js meldet sich mit `onBaton` an)
// So steht es auch in seiner Beschreibung, und so ist es in Java. Das Menü mit Aufstellung und Auswahl der Truppen gibt es nur hier: Heerschau → „Befehl geben“.
import { system } from "@minecraft/server";
import { wave } from "../../core/arm.js";
import { alive } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { list } from "../../core/menu.js";
import { onUse, stillHeld } from "../../core/press.js";
import { lookedAt } from "../../core/ray.js";
import { playerBook } from "../../core/store.js";
import { actionbar, t } from "../../core/text.js";
import { guard, soon } from "../../core/time.js";
import { eyes } from "../blows.js";
import { scene } from "../scene.js";
import { allied, kindOf } from "../sides.js";
import { command, grudge, mayAttack } from "./brain.js";
import { arrange } from "./formation.js";
import { sendHome } from "./garrison.js";
import { order, salute, troops } from "./men.js";
import { save } from "./roster.js";
import { COMMAND, FOLLOW, HOLD, PATROL } from "./types.js";

export const BATON = "kingdomsatwar:command_baton";
const settings = playerBook("kaw:command", () => ({ form: "dense", who: "all" }));

/** Wer hört auf den Stab? */
export const GROUPS = {
  all: () => true, foot: f => !f.type.ranged && !f.type.mounted && f.me.t !== "field_surgeon" && f.me.t !== "engineer", archers: f => !!f.type.ranged, horse: f => !!f.type.mounted,
  helpers: f => f.me.t === "field_surgeon" || f.me.t === "engineer",
};
/** Wer gerade anderes zu tun hat (Bedienmannschaft): `fn(soldat)` -> wahr. */
export const occupied = [];
export const listeners = player => troops(player.id, player.dimension, player.location, COMMAND).filter(f => GROUPS[settings.of(player).who]?.(f) && !occupied.some(fn => fn(f)));

const firsts = [];
/** Andere Themen, die zuerst sehen, wohin der Stab zeigt: `fn(player, ziel, geduckt)` gibt wahr zurück, wenn es ihr Befehl war. */
export const onBaton = fn => void firsts.push(fn);

/** Worauf zeigt der Spieler? { entity } (ein Gegner), { weapon } (etwas Unbelebtes), { at, block } (Boden) oder {} (Himmel). */
export function aimed(player, reach = COMMAND) {
  const eye = eyes(player), look = player.getViewDirection(), { dimension } = player;
  const hit = lookedAt(player, reach), at = hit?.point;
  const far = at ? Math.hypot(at.x - eye.x, at.y - eye.y, at.z - eye.z) : reach, mine = { lord: player.id };
  let best, low = Infinity;
  const consider = (entity, extra) => {
    const { center, extent } = entity.getAABB(), w = { x: center.x - eye.x, y: center.y - eye.y, z: center.z - eye.z }, along = w.x * look.x + w.y * look.y + w.z * look.z;
    if (along < 0 || along > far + 1.5 + extent.x) return;
    const off = Math.hypot(w.x - look.x * along, w.y - look.y * along, w.z - look.z * along);
    if (off < Math.max(extent.x, extent.y) + 0.35 + along * 0.02 && along < low) {
      low = along;
      best = extra;
    }
  };
  for (const seen of scene(dimension, player.location)) {
    if (seen.id === player.id || !seen.e.isValid || !alive(seen.e) || allied(mine, seen.side)) continue;
    consider(seen.e, { entity: seen.e });
  }
  for (const entity of dimension.getEntities({ location: player.location, maxDistance: reach, families: ["inanimate"] })) if (kindOf(entity).inanimate) consider(entity, { weapon: entity });
  if (best) return best;
  if (!hit) return {};
  const { block, face } = hit, step = { Up: [0, 1, 0], Down: [0, -1, 0], North: [0, 0, -1], South: [0, 0, 1], East: [1, 0, 0], West: [-1, 0, 0] }[face] ?? [0, 1, 0];
  return { at: { x: block.location.x + step[0], y: block.location.y + step[1], z: block.location.z + step[2] }, block };
}

const say = (player, text, pitch) => {
  actionbar(player, "§6", text);
  sound(player.dimension, "kingdomsatwar:item.command_baton.command", player.location, { volume: 0.6, pitch });
};
const nobody = player => actionbar(player, "§7", t("message.kingdomsatwar.command.none"));

// ------------------------------------------------------------------------------------------------ Befehle
export function attack(player, target, men = listeners(player)) {
  if (!men.length) return nobody(player);
  grudge(player.id, target, 1200);
  const list = men.filter(f => mayAttack(f, target));
  for (const f of list) command(f, target);
  const p = target.location;
  particle(target.dimension, "angry_villager", { x: p.x, y: p.y + kindOf(target).tall + 0.4, z: p.z }, { count: 3, spread: 0.3 });
  say(player, t("message.kingdomsatwar.command.attack", list.length, target.nameTag || { translate: target.localizationKey }), 1.4);
  return list.length;
}
export function hold(player, at, patrol = false, men = listeners(player)) {
  if (!men.length) return nobody(player);
  const p = player.location, yaw = Math.hypot(at.x - p.x, at.z - p.z) > 1.5 ? Math.atan2(p.x - at.x, at.z - p.z) * 180 / Math.PI : player.getRotation().y;
  const posts = arrange(patrol ? "dense" : settings.of(player).form, player.dimension, at, yaw, men);
  men.forEach((f, i) => {
    order(f, patrol ? PATROL : HOLD, posts[i]);
    if (posts[i].yaw === undefined) delete f.me.y;
    else f.me.y = posts[i].yaw;
    f.stroll = { x: posts[i].x + 0.5, y: posts[i].y, z: posts[i].z + 0.5 };
    particle(player.dimension, "happy_villager", { x: posts[i].x + 0.5, y: posts[i].y + 0.2, z: posts[i].z + 0.5 }, { count: 4, spread: 0.2 });
    salute(f);
  });
  save();
  say(player, t(`message.kingdomsatwar.command.${patrol ? "patrol" : "hold"}`, men.length), 0.8);
  return men.length;
}
/** Alle bleiben, wo sie gerade stehen. */
export function halt(player, patrol = false, men = listeners(player)) {
  if (!men.length) return nobody(player);
  for (const f of men) {
    order(f, patrol ? PATROL : HOLD);
    delete f.me.y;
    salute(f);
  }
  say(player, t(`message.kingdomsatwar.command.${patrol ? "patrol" : "hold"}`, men.length), 0.8);
  return men.length;
}
export function follow(player, men = listeners(player)) {
  if (!men.length) return nobody(player);
  for (const f of men) {
    f.me.ca = true;
    order(f, FOLLOW);
    salute(f);
  }
  say(player, t("message.kingdomsatwar.command.follow", men.length), 1);
  return men.length;
}
/** Alle kehren heim in die Garnison; wie viele, sagt sendHome – der Stab klingt nur, wenn jemand geht. */
export function home(player, men = listeners(player)) {
  if (!men.length) return nobody(player);
  const sent = sendHome(player, men);
  if (sent) sound(player.dimension, "kingdomsatwar:item.command_baton.command", player.location, { volume: 0.6, pitch: 0.7 });
  return sent;
}

// ------------------------------------------------------------------------------------------------ Das Menü
const icon = name => `textures/items/${name}`;
/** Weitere Einträge im Menü des Stabs (Heerschau, Belagerung …): { text, icon, run(player), show(player) } */
export const extras = [];
export function openBaton(player) {
  const own = settings.of(player), men = listeners(player);
  const set = (key, options, name) => ({
    text: t(`kaw.war.command.${key}`, t(`kaw.war.${name}.${own[key]}`)), icon: key === "form" ? icon("map_filled") : icon("spyglass"),
    run: () => list(player, {
      title: t(`kaw.war.command.${key}.title`),
      entries: options.map(id => ({
        text: t(`kaw.war.${name}.${id}`), info: t(`kaw.war.${name}.${id}.hint`),
        run: () => {
          own[key] = id;
          settings.touch(player);
          return openBaton(player);
        },
      })),
    }),
  });
  return list(player, {
    title: t("item.kingdomsatwar.command_baton"), body: t("kaw.war.command.body", men.length),
    entries: [
      { text: t("kaw.war.command.follow"), icon: icon("leather_boots"), run: () => follow(player) },
      { text: t("kaw.war.command.hold"), icon: "textures/kaw/item/tower_shield_icon", run: () => halt(player) },
      { text: t("kaw.war.command.patrol"), icon: icon("compass_item"), run: () => halt(player, true) },
      { text: t("kaw.war.command.home"), icon: icon("bed_red"), run: () => home(player) },
      set("form", ["dense", "line", "wedge", "ring"], "form"),
      set("who", Object.keys(GROUPS), "who"),
      ...extras.filter(entry => !entry.show || entry.show(player)).map(entry => ({ text: entry.text, icon: entry.icon, run: () => entry.run(player) })),
    ],
  });
}

// ------------------------------------------------------------------------------------------------ Antippen
const lately = new Map();
/** Wer gerade einen Soldaten antippt, gibt keinen Befehl. */
export const tapped = player => void lately.set(player.id, system.currentTick);
export function useBaton(player) {
  if (system.currentTick - (lately.get(player.id) ?? -20) < 8) return undefined;
  tapped(player);
  const target = aimed(player), sneaking = player.isSneaking;
  for (const fn of firsts) if (fn(player, target, sneaking)) return undefined;
  wave(player);
  if (target.entity) return attack(player, target.entity);
  if (target.at) return hold(player, target.at, sneaking);
  return sneaking ? home(player) : follow(player);
}
onUse(guard("Kommandostab", ({ source, itemStack }) => {
  if (itemStack?.typeId === BATON && source.typeId === "minecraft:player" && !stillHeld(source)) soon(() => source.isValid && useBaton(source), "Kommandostab");
}));
export const commandOf = player => settings.of(player);
