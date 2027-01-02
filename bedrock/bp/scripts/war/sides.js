// Freund und Feind. Jedes Wesen gehört zu einer Seite: zu einem Spieler (er selbst, seine Soldaten, Tiere, Drachen, Bürger), zu einem Reich, zu den
// Banditen, zu den Monstern oder zu niemandem. Andere Dateien melden Regeln an:
//
//   allyRule((herrA, herrB) => true)           zwei Spieler stehen auf derselben Seite (Mitregenten, Bündnis, Gruppe)
//   foeRule((seite, eintrag) => true|false)    sieht diese Seite das Wesen gerade als Feind an? (Krieg, Fehde, Aufstand); undefined: weiß nicht
import { world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { report } from "../core/time.js";
import { ownerId } from "../core/owner.js";

// ------------------------------------------------------------------------------------------------ Was für ein Wesen ist das?
const NEUTRAL = new Set("enderman zombie_pigman bee iron_golem snow_golem llama trader_llama wolf polar_bear panda goat dolphin".split(" ").map(n => `minecraft:${n}`));
const kinds = new Map();
/** { player, soldier, realm, bandit, people, dragon, boss, monster (ein Ungeheuer, das man ohne Reue bekämpft), big, ranged, inanimate } */
export function kindOf(entity) {
  const { typeId } = entity;
  let kind = kinds.get(typeId);
  if (kind) return kind;
  let families = [];
  try {
    families = entity.getComponent("minecraft:type_family")?.getTypeFamilies() ?? [];
  } catch {
    // gerade verschwunden
  }
  const has = name => families.includes(name);
  kind = {
    player: typeId === "minecraft:player", soldier: has("kaw_soldier"), realm: has("kaw_realm"), bandit: has("kaw_bandit"), dragon: has("kaw_dragon"), boss: has("kaw_boss"),
    people: has("kaw_people") || has("villager") || has("wandering_trader"), inanimate: has("inanimate"),
    monster: has("monster") && !has("kaw_realm") && !NEUTRAL.has(typeId), horse: has("horse") || typeId.endsWith("horse"),
    raider: /pillager|vindicator|evocation_illager|ravager|witch$/.test(typeId),
    ranged: /skeleton|stray|bogged|parched|pillager|witch|blaze|ghast|archer|crossbow|mage/.test(typeId),
  };
  const { extent } = entity.getAABB();
  kind.wide = extent.x * 2;
  kind.tall = extent.y * 2;
  kind.big = kind.wide > 1.2 || kind.tall > 2.6;
  kinds.set(typeId, kind);
  return kind;
}

// ------------------------------------------------------------------------------------------------ Wem gehört es?
/** Kämpfer dieses Themas (Soldaten, Krieger) sagen selbst, wem sie dienen – fighter.js trägt sich hier ein. */
export const known = { side: () => undefined };
/** { lord } (Kennung eines Spielers), { realm }, { bandit }, { guard: Dorf } oder {}. */
export function sideOf(entity) {
  const own = known.side(entity);
  if (own) return own;
  if (entity.typeId === "minecraft:player") return { lord: entity.id };
  const kind = kindOf(entity);
  if (kind.bandit) return { bandit: true };
  if (kind.realm) return { realm: entity.getDynamicProperty("kaw:realm") ?? "?" };
  if (kind.monster && !kind.dragon) return { monster: true };
  const lord = ownerId(entity);
  return lord ? { lord } : {};
}

/** Ein kurzer Name für eine Seite (Schlüssel zum Merken). `key`: dieser Trupp zählt für sich (die Mannschaft einer Burg, ein Heerhaufen). */
export const keyOf = side => side.key ?? side.lord ?? (side.realm ? `r:${side.realm}` : side.bandit ? "bandit" : side.guard ? `g:${side.guard}` : side.escort ? `e:${side.escort}` : side.monster ? "monster" : "-");

const allyRules = [], foeRules = [];
export const allyRule = fn => void allyRules.push(fn);
export const foeRule = fn => void foeRules.push(fn);
const asked = (rules, name, ...args) => {
  for (const rule of rules) {
    try {
      const value = rule(...args);
      if (value !== undefined) return value;
    } catch (error) {
      report(name, error);
    }
  }
  return undefined;
};

/** Stehen zwei Spieler (Kennungen) auf derselben Seite? Zwei Sekunden lang gemerkt: In einer Schlacht wird das sehr oft gefragt (die Uhr des Rechners fragt sich billiger als das Spiel). */
const pairs = new Map();
export function lordsAllied(a, b) {
  if (a === b) return true;
  const key = a < b ? `${a}|${b}` : `${b}|${a}`, known = pairs.get(key), now = Date.now();
  if (known && known.until > now) return known.value;
  let value = !!asked(allyRules, "Verbündete", a, b);
  if (!value) {
    const player = world.getEntity(a), other = world.getEntity(b);
    value = !!player && !!other && !!ask("friends", { player, other }, false);
  }
  if (pairs.size > 200) pairs.clear();
  pairs.set(key, { value, until: now + 2000 });
  return value;
}
/** Stehen zwei Seiten zusammen? */
export function allied(a, b) {
  if (a.escort && b.lord) return lordsAllied(a.escort, b.lord);
  if (b.escort && a.lord) return lordsAllied(b.escort, a.lord);
  if (a.lord && b.lord) return lordsAllied(a.lord, b.lord);
  if (a.realm && b.realm) return a.realm === b.realm || !!a.raid && a.raid !== "patrol" && a.raid === b.raid;      // (Verbündete in einem geplanten Krieg, Geliehene in einem Heerhaufen)
  if (a.bandit && b.bandit) return true;
  return !!a.guard && !!b.guard;
}
export const alliedEntities = (a, b) => a.id === b.id || allied(sideOf(a), sideOf(b));

/** Fragt die angemeldeten Regeln: true, false oder undefined. */
export const foeByRule = (side, seen) => asked(foeRules, "Feinde", side, seen);
/** Spieler, die niemand angreift: im Kreativmodus, als Zuschauer, im Warteraum – oder verwundet am Boden. */
export const outOfPlay = player => player.typeId === "minecraft:player"
  && (["Creative", "Spectator"].includes(player.getGameMode()) || !!ask("downed", { player }, false) || !!ask("waiting", { player }, false));
