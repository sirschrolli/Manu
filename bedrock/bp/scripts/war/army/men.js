// Die Soldaten: ein Eintrag in der Stammrolle (roster.js) und ein Wesen in der Welt. Herrenlose – Wachen der Dörfer, Söldner an der Tafel – tragen
// ihre Angaben am Wesen selbst ({ t, name, f, r, x, guard, post, hall }).
import { system, world } from "@minecraft/server";
import { look } from "../../core/body.js";
import { emit, answer } from "../../core/bus.js";
import { particle, sound } from "../../core/fx.js";
import { read, write } from "../../core/store.js";
import { join, t, tell } from "../../core/text.js";
import { ATTACK } from "../../data/war.js";
import { gesture } from "../blows.js";
import { everyFighter, fighterOf, fighters, fullLife, life, rethink, setShare, share } from "../fighter.js";
import { place } from "../march.js";
import { reside } from "../scene.js";
import { randomName } from "./names.js";
import { enlist, manOf, save, strike, today } from "./roster.js";
import { think } from "./brain.js";
import { fallen, hurt, guard as shielding, blocked } from "./wounds.js";
import { FOLLOW, HOLD, PATROL, SOLDIERS, START_RATIONS, TYPES, isWoman, typeName } from "./types.js";
import { levelFor, minLevel, strength, total } from "./veterancy.js";
import { standNear } from "../../core/walk.js";
import { station } from "./garrison.js";

const NUMBER = "kaw:man", OWN = "kaw:soldier";

// ------------------------------------------------------------------------------------------------ Angaben
export const levelOf = me => levelFor(me.x);
/** „Ritter Konrad ★★“ für Nachrichten; am Wesen selbst steht nur „Konrad ★★“ (die Art sieht man, und jeder liest sie in seiner Sprache). */
export const nameOf = me => (me.r ? t("soldier.kingdomsatwar.name.ranked", typeName(me.t), me.name, "★".repeat(me.r)) : t("soldier.kingdomsatwar.name", typeName(me.t), me.name));
const tag = me => me.name + (me.r ? ` ${"★".repeat(me.r)}` : "");
export const lordOf = me => world.getAllPlayers().find(player => player.id === me.o);
/** Sagt es dem Herrn über der Schnellleiste (`far`: höchstens so weit weg) oder im Chat. */
export function report(me, at, text, { chat = false, range = Infinity } = {}) {
  const lord = lordOf(me);
  if (!lord || Math.hypot(lord.location.x - at.x, lord.location.z - at.z) > range) return;
  if (chat) tell(lord, text);
  else lord.onScreenDisplay.setActionBar(join(text));
}
export const bodyOfMan = me => {
  const f = me.e && fighterOf(world.getEntity(me.e));
  return f?.me === me ? f : undefined;
};
/** Alle wachen Soldaten eines Herrn, bei Bedarf nur im Umkreis eines Ortes. */
export function troops(lord, dimension, at, range) {
  const out = [];
  for (const f of everyFighter()) {
    if (f.me?.o !== lord || !f.entity.isValid || dimension && f.entity.dimension.id !== dimension.id) continue;
    if (at) {
      const p = f.entity.location;
      if (Math.hypot(p.x - at.x, p.y - at.y, p.z - at.z) > range) continue;
    }
    out.push(f);
  }
  return out;
}

// ------------------------------------------------------------------------------------------------ Körper
/** Der Angriffswert, den eine Waffe einem Wesen gibt (wie das Attribut in Java), mit Schärfe. */
export const weaponAttack = weapon => (ATTACK[weapon.id] ?? 0) + (weapon.ench?.sharpness ? 0.5 * weapon.ench.sharpness + 0.5 : 0);
const stats = f => {
  const { me, type } = f, own = strength(type, me.r, levelOf(me));
  return { ...own, attack: own.attack + (type.ranged ? 0 : weaponAttack(me.w ?? { id: type.main })), tough: type.tough };
};

/** Zeigt, was sein Eintrag sagt: Gesicht, Rang, Name, Ausrüstung. */
export function dress(f) {
  const { me, type, entity } = f;
  look(entity, me.f);
  entity.setProperty("kingdomsatwar:rank", me.r);
  entity.nameTag = tag(me);
  hold(f);
}
export function hold(f) {
  const { me, type, entity } = f;
  entity.runCommand(`replaceitem entity @s slot.weapon.mainhand 0 ${me.w?.id ?? type.main}`);
  if (type.off || me.s) entity.runCommand(`replaceitem entity @s slot.weapon.offhand 0 ${me.s?.id ?? type.off}`);
}
/** Was die Hände tun: 0 nichts, 1 Schild erhoben, 2 Bogen gespannt, 3 Armbrust spannen, 4 Armbrust im Anschlag, 5 Lanze eingelegt (rp/animations/krieg). */
export function hands(f, n) {
  if (f.hands === n) return;
  f.hands = n;
  f.entity.setProperty("kingdomsatwar:hands", n);
}
/** 0 steht, 1 liegt, 2 sitzt. */
export function rest(f, n) {
  if (f.resting === n) return;
  f.resting = n;
  f.entity.setProperty("kingdomsatwar:rest", n);
}
export const salute = f => gesture(f.entity, "salute", 0.2);
export const cheer = f => gesture(f.entity, "cheer", 0.2);

function adopt(entity) {
  const n = entity.getDynamicProperty(NUMBER), t = entity.typeId.slice(14), type = TYPES[t];
  if (n !== undefined) {
    const me = manOf(n);
    if (!me || me.t !== t || me.e && me.e !== entity.id && world.getEntity(me.e)?.isValid) {
      // entlassen, gefallen, befördert – oder es gibt ihn schon wieder anderswo
      system.run(() => entity.isValid && entity.remove());
      return undefined;
    }
    me.e = entity.id;
    return body(entity, me, type, { lord: me.o });
  }
  let me = read(entity, OWN, undefined);
  if (!me) {
    // aus dem Ei oder einem Befehl: Er gehört dem, der danebensteht, sonst niemandem
    me = person(t);
    const lord = entity.dimension.getPlayers({ location: entity.location, maxDistance: 8, closest: 1 })[0];
    if (lord) {
      me = enlist({ ...me, o: lord.id, ra: START_RATIONS, fed: today(), ca: true, e: entity.id });
      entity.setDynamicProperty(NUMBER, me.n);
      reside(entity.id);
      return body(entity, me, type, { lord: lord.id });
    }
    write(entity, OWN, me);
  }
  return body(entity, me, type, { guard: me.guard ?? "-" });
}
const body = (entity, me, type, side) => ({ me, type, side, saved: system.currentTick, hands: -1, resting: -1, orders: undefined });

/** Ein neuer Mensch dieser Art: Gesicht und Name. */
export function person(type, rank = 0) {
  const { faces, helmet } = TYPES[type], face = Math.floor(Math.random() * faces);
  return { t: type, f: face, r: rank, x: total(minLevel(rank)), name: randomName(helmet ? Math.random() < 0.25 : isWoman(type, face)) };
}

fighters(SOLDIERS, {
  adopt, stats, think, hurt, guard: shielding, blocked, die: fallen,
  start(f) {
    dress(f);
    hands(f, 0);
    rest(f, 0);
    if (f.me.n && f.me.h < 1) setShare(f, f.me.h);
  },
  gone(f) {
    if (f.dead || !f.me.n) return;
    note(f);
  },
});
/** Merkt sich, wo er steht und wie es ihm geht. */
export function note(f) {
  const { me, entity } = f;
  if (!me.n) return;
  if (entity.isValid) {
    const p = entity.location;
    me.at = [Math.floor(p.x), Math.floor(p.y), Math.floor(p.z)];
    me.d = entity.dimension.id;
    me.h = Math.round(share(f) * 1000) / 1000;
  }
  save();
}

/** Gibt einem Eintrag einen (neuen) Körper; ein alter irgendwo verschwindet, sobald er wieder geladen wird. */
export function embody(me, dimension, at, yaw = 0) {
  const entity = dimension.spawnEntity(`kingdomsatwar:${me.t}`, at, { initialRotation: yaw, initialPersistence: true });
  if (me.n) {
    entity.setDynamicProperty(NUMBER, me.n);
    me.e = entity.id;
    save();
  } else write(entity, OWN, me);
  return rethink(entity);
}
/** Holt ihn an einen Ort: zu Fuß geht das nicht mehr, er ist einfach da. */
export function fetch(me, dimension, at) {
  const f = bodyOfMan(me);
  if (f) {
    place(f, at, dimension);
    return f;
  }
  return embody(me, dimension, at);
}

// ------------------------------------------------------------------------------------------------ In Dienst treten
/**
 * Ein Soldat tritt in den Dienst des Spielers. `f`: ein Herrenloser (Söldner) – oder `person(…)` und ein Ort. Er zieht in die Garnison der
 * Siedlung; gibt es keine, folgt er seinem Herrn.
 */
export function recruit(player, f, { field = false, quiet = false } = {}) {
  const { entity } = f, { t: type, name, f: face, r, x } = f.me;
  const me = enlist({ t: type, name, f: face, r, x, o: player.id, ra: START_RATIONS, fed: today(), h: share(f), e: entity.id, sw: !!TYPES[type].mounted });
  write(entity, OWN, undefined);
  entity.setDynamicProperty(NUMBER, me.n);
  Object.assign(f, { me, side: { lord: player.id }, target: undefined, fresh: false });
  reside(entity.id);
  const at = entity.location;
  particle(entity.dimension, "happy_villager", { ...at, y: at.y + 1 }, { count: 12, spread: { x: 0.4, y: 0.6, z: 0.4 } });
  salute(f);
  const town = field ? undefined : station(f);
  if (!town) {
    me.ca = true;
    me.m = FOLLOW;
  } else if (!quiet) tell(player, "§6", t("message.kingdomsatwar.garrison.joined", nameOf(me), town.name));
  save();
  emit("recruited", { player, entity, id: type });
  return f;
}
/** Hebt aus dem Nichts Leute aus (Befehl, Heerbann, Waffenhilfe): Sie stehen gleich im Feld. */
export function raise(player, type, dimension, at, { rank = 0, more = {} } = {}) {
  const me = enlist({ ...person(type, rank), o: player.id, ra: START_RATIONS, fed: today(), ca: true, m: FOLLOW, sw: !!TYPES[type].mounted, ...more });
  return embody(me, dimension, standNear(dimension, at, { to: 4 }) ?? at);
}
/** Aus dem Dienst: Er grüßt nicht mehr, er geht. */
export function dismiss(me) {
  const f = bodyOfMan(me);
  if (f) {
    const { entity } = f, p = entity.location;
    particle(entity.dimension, "poof", { ...p, y: p.y + 1 }, { count: 12, spread: { x: 0.3, y: 0.6, z: 0.3 }, speed: 0.02 });
    f.dead = true;
    if (f.mount?.isValid) f.mount.getComponent("minecraft:rideable")?.ejectRiders();
    entity.remove();
  }
  strike(me);
}

/** Neuer Befehl; ohne Ort gilt, wo er steht. */
export function order(f, mode, post) {
  const { me } = f;
  me.m = mode;
  if (mode === FOLLOW) delete me.p;
  else {
    const p = post ?? f.entity.location;
    me.p = [Math.floor(p.x), Math.floor(p.y), Math.floor(p.z)];
  }
  f.target = undefined;
  f.orders = undefined;
  if (me.n) save();
  else write(f.entity, OWN, me);
}
/** Herrenlose merken sich Änderungen am Wesen. */
export const keep = f => (f.me.n ? save() : write(f.entity, OWN, f.me));

export const isHungry = me => !!me.hu;
export const status = f => t("message.kingdomsatwar.soldier_status", join(t(`soldier.kingdomsatwar.rank.${f.me.r}`), " ", nameOf(f.me), " · ", t("soldier.kingdomsatwar.level", levelOf(f.me))),
  Math.ceil(life(f)), Math.ceil(fullLife(f)), t(`message.kingdomsatwar.soldier_mode.${f.me.m}`), f.me.hu ? t("gui.kingdomsatwar.recruitment.rations.hungry") : t("gui.kingdomsatwar.recruitment.rations", f.me.ra));

answer("owner", ({ entity }) => {
  const f = fighterOf(entity);
  return f?.side.lord ?? f?.side.escort;
});
export { FOLLOW, HOLD, PATROL, sound };
