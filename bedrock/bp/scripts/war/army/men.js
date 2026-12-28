// Die Soldaten: ein Eintrag in der Stammrolle (roster.js) und ein Wesen in der Welt. Herrenlose – Wachen der Dörfer, Söldner an der Tafel – tragen
// ihre Angaben am Wesen selbst ({ t, name, f, r, x, guard, post, hall }).
import { system, world } from "@minecraft/server";
import { look } from "../../core/body.js";
import { emit, answer } from "../../core/bus.js";
import { hand } from "../../core/coins.js";
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { particle } from "../../core/fx.js";
import { read, write } from "../../core/store.js";
import { actionbar, join, letters, t, tell } from "../../core/text.js";
import { ATTACK } from "../../data/war.js";
import { arm, gesture, hands, rest } from "../blows.js";
import { forged, shotOf } from "./edge.js";
import { gearStack } from "./gear.js";
import { everyFighter, fighterOf, fighters, fullLife, life, rethink, setShare, share, wake } from "../fighter.js";
import { place } from "../march.js";
import { reside } from "../scene.js";
import { randomName } from "./names.js";
import { enlist, manOf, save, strike, today } from "./roster.js";
import { mind, think } from "./brain.js";
import { blocked, fallen, glance, hurt } from "./wounds.js";
import { FOLLOW, SOLDIERS, START_RATIONS, TYPES, isWoman, typeName } from "./types.js";
import { levelFor, minLevel, strength, total } from "./veterancy.js";
import { standNear } from "../../core/walk.js";
import { station } from "./garrison.js";

const NUMBER = "kaw:man";
/** Hier steht am Wesen selbst, wer er ist, solange er keinem Herrn dient (Söldner, Dorfwache). */
export const OWN = "kaw:soldier";

// ------------------------------------------------------------------------------------------------ Angaben
export const levelOf = me => levelFor(me.x);
/** „Ritter Konrad ★★“ für Nachrichten; am Wesen selbst steht nur „Konrad ★★“ (die Art sieht man, und jeder liest sie in seiner Sprache). */
export const nameOf = me => (me.r ? t("soldier.kingdomsatwar.name.ranked", typeName(me.t), me.name, "★".repeat(me.r)) : t("soldier.kingdomsatwar.name", typeName(me.t), me.name));
const tag = me => me.name + (me.r ? ` ${letters("★").repeat(me.r)}` : "");
export const lordOf = me => everyone().find(player => player.id === me.o);
/** Sagt es dem Herrn über der Schnellleiste (`far`: höchstens so weit weg) oder im Chat. */
export function report(me, at, text, { chat = false, range = Infinity } = {}) {
  const lord = lordOf(me);
  if (!lord || Math.hypot(lord.location.x - at.x, lord.location.z - at.z) > range) return;
  if (chat) tell(lord, ...[text].flat());
  else actionbar(lord, ...[text].flat());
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
const stats = f => {
  const { me, type } = f, own = strength(type, me.r, levelOf(me));
  f.shot = shotOf(me);
  return { ...own, attack: own.attack + (type.ranged ? 0 : (ATTACK[me.w?.id ?? type.main] ?? 0) + forged(f)), tough: type.tough };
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
  arm(entity, "main", me.w?.id ?? type.main);
  if (type.off || me.s) arm(entity, "off", me.s?.id ?? type.off);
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
const body = (entity, me, type, side) => ({ me, type, side, mind, hands: -1, resting: -1 });

/** Ein neuer Mensch dieser Art: Gesicht und Name. */
export function person(type, rank = 0) {
  const { faces, helmet } = TYPES[type], face = Math.floor(Math.random() * faces);
  return { t: type, f: face, r: rank, x: total(minLevel(rank)), name: randomName(helmet ? Math.random() < 0.25 : isWoman(type, face)) };
}

fighters(SOLDIERS, {
  adopt, stats, think, hurt, glance, blocked, die: fallen,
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
/**
 * Er geht (sein Tag im Heerbann ist um): Was sein Herr ihm an Waffen gab, bekommt der zurück – ist er nicht da oder gerade tot, liegt es am Boden. (Bis 1.0.12 verschwand das
 * Netheritschwert mit dem Mann. Wer ihn selbst entlässt, bekommt es im Fenster: windows.js)
 */
export function returnGear({ me, entity }) {
  const lord = lordOf(me);
  for (const key of ["w", "s"]) {
    const stack = me[key] && gearStack(me[key]);
    delete me[key];
    if (!stack) continue;
    if (lord && alive(lord)) hand(lord, stack);
    else entity.dimension.spawnItem(stack, entity.location);
  }
}
/** Aus dem Dienst: Er grüßt nicht mehr, er geht. `levy`: ein Mann des Heerbanns, der seinen Tag gedient hat. */
export function dismiss(me, levy = false) {
  const f = bodyOfMan(me);
  if (f) {
    const { entity } = f, p = entity.location;
    if (levy) particle(entity.dimension, "cloud", { ...p, y: p.y + 0.6 }, { count: 10, spread: { x: 0.35, y: 0.5, z: 0.35 }, speed: 0.02 });
    else particle(entity.dimension, "poof", { ...p, y: p.y + 1 }, { count: 12, spread: { x: 0.3, y: 0.6, z: 0.3 }, speed: 0.02 });
    f.dead = true;
    if (f.mount?.isValid) {
      f.mount.getComponent("minecraft:rideable")?.ejectRiders();
      emit("riderless", { horse: f.mount, lord: me.o });                   // (steed.js macht wieder ein Pferd daraus)
    }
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
  f.target = f.wish = undefined;
  wake(f);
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
