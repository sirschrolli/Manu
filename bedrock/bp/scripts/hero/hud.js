// Die Heldenleiste: links der Schnellleiste Stufe und Erfahrung, rechts davon Mana und Fähigkeit, darüber Herzen und Rüstung in Schichten (am Handy oben
// links). Gezeichnet wird sie von rp/ui/kaw_held.json; hier steht nur, was darin steht. Jedes Feld ist eine Nachricht an das Gerät (core/screen.js) – darum
// steht zusammen in einem, was sich zusammen ändert:
//   L Stufe · P Erfahrung: Leiste, Text und Tode · W Mana und Ruhe der Fähigkeit: Leiste, Text, Schatten · A welche Fähigkeit
//   H Herzen samt Zahl · K goldene Herzen · G Rüstung samt Zahl · T Zeilen
// Dazu Zeilen anderer Themen über der Schnellleiste:
//
//   hudLine(player, "backofen", ["§6", t("…")])        eine Zeile (Text oder Bausteine); kleine `order` steht oben
//   hudLine(player, "backofen")                         nimmt sie wieder weg
//   emit("hud_line", { player, source, content, order })   dasselbe, ohne diese Datei zu kennen
import { HudElement, HudVisibility, system, world } from "@minecraft/server";
import { armorOf } from "../core/attributes.js";
import { ask, on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { everyone } from "../core/everyone.js";
import { manaSeen } from "../core/mana.js";
import { mark } from "../core/screen.js";
import { onStats, stat } from "../core/stats.js";
import { actionbar, join, t } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { NODES } from "../data/hero.js";
import { number } from "./format.js";
import { G, glyphBar } from "./glyphs.js";
import { setting } from "./settings.js";
import { hero, levelFor, progress, rank, total } from "./state.js";
import { nextGoal, unspent } from "./tree.js";

/** Neue Erfahrung („+40“) bleibt so lange stehen und wird so lange zusammengezählt (Ticks). */
const FRESH = 60;
/** So viele Stufen vorher meldet die Leiste ein Ziel. */
const NEAR = 3;
/**
 * Leisten reisen mit dem Text: Eine Leiste setzt sich am Bildschirm aus Stücken von 1, 2, 4 … Punkten zusammen (rp/ui/kaw_held.json), und je Stück, das zu
 * sehen sein soll, steht vor dem Text ein Zeichen aus zwei Farben, das niemand sieht („§0§3“). So kostet beides zusammen eine einzige Nachricht.
 */
const PIECES = [1, 2, 4, 8, 16, 32, 15], SHADE = [1, 2, 4, 8, 1];
const sign = i => `§0§${(i + 1).toString(16)}`;
function pieces(share, sizes, first = 0) {
  const all = sizes.reduce((a, b) => a + b), last = sizes.length - 1;
  let left = Math.round(Math.max(0, Math.min(1, share)) * all), out = "";
  if (left > all - sizes[last]) [left, out] = [left - sizes[last], sign(first + last)];
  for (let i = 0; i < last; i++) if (left >> i & 1) out += sign(first + i);
  return out;
}
export const bar = share => pieces(share, PIECES);
const shade = share => pieces(share, SHADE, PIECES.length);
const code = (n, most, digits) => String(Math.max(0, Math.min(most, Math.round(n)))).padStart(digits, "0");

/**
 * Spieler -> { gained, until, lines: Map(quelle -> { content, order }), hidden, stale: neu zeichnen, wanted: Manaleiste zu sehen, compact: Herzen in Schichten,
 *   mana, ability: wie sie zuletzt gezeichnet wurden, rest: so lange ruht die Fähigkeit insgesamt, snow: seit so vielen Takten im Pulverschnee }
 */
const views = new Map();
const view = player => {
  let found = views.get(player.id);
  if (!found) views.set(player.id, (found = { gained: 0, until: 0, lines: new Map(), hidden: "", stale: true, wanted: false, compact: false, mana: 0, ability: "", rest: 0, snow: 0 }));
  return found;
};

/** Neue Heldenerfahrung: „+40“ springt in die Leiste; was schnell hintereinander kommt, zählt zusammen. */
export function gain(player, amount) {
  const own = view(player), now = system.currentTick;
  own.gained = (now < own.until ? own.gained : 0) + amount;
  own.until = now + FRESH;
  own.stale = true;
}

export function hudLine(player, source, content, order = 100) {
  const { lines } = view(player), none = content === undefined || content === null || content === "";
  const next = none ? undefined : { content: Array.isArray(content) ? join(...content) : content, order };
  if (JSON.stringify(lines.get(source)) === JSON.stringify(next)) return;            // manche melden sich jeden Takt
  if (next) lines.set(source, next);
  else lines.delete(source);
  view(player).stale = true;
}
on("hud_line", ({ player, source, content, order }) => hudLine(player, source, content, order));

/** Was die Leiste über die gewählte Fähigkeit wissen will – abilities.js trägt sich hier ein: player => ({ id, left }) oder undefined. */
let abilityView = () => undefined;
export const showAbility = fn => void (abilityView = fn);
/** Wer Mana braucht, sieht es immer; alle anderen nur, solange es nicht voll ist. */
const MANA_NODES = ["mana_strike", "mana_shield", "rune_guard", "arcane_blade", "soul_well", "k_fullmana", "spell_power", "arcana"];

/** Leben und Rüstung, wie sie wirklich sind (das Spiel zeigt nur ganze Herzenpaare und die getragene Rüstung). */
export function body(player) {
  const health = player.getComponent("minecraft:health");
  const max = Math.max(2, (20 + stat(player, "health")) * (1 + stat(player, "health_share")));
  const { armor, toughness } = armorOf(player);
  return { now: (health.currentValue / Math.max(1, health.effectiveMax)) * max, max, armor, toughness };
}

/** Goldene Herzen (Absorption) verrät das Spiel keinem Script: Sie kommen mit der Wirkung, und jeder Treffer nimmt sich zuerst von ihnen (gemessen). */
const gold = new Map();
world.afterEvents.effectAdd.subscribe(guard("Goldene Herzen", ({ entity, effect }) => {
  if (entity?.isValid && effect?.isValid && entity.typeId === "minecraft:player" && effect.typeId.endsWith("absorption")) gold.set(entity.id, 4 * (effect.amplifier + 1));
}));
afterDamage("Goldene Herzen", ({ target, amount }) => {
  if (gold.has(target?.id)) gold.set(target.id, gold.get(target.id) - amount);
});
function golden(player) {
  if (!gold.has(player.id)) return 0;
  if (player.getEffect("absorption")) return Math.max(1, gold.get(player.id));
  gold.delete(player.id);
  return 0;
}

/** Bis so viele Punkte gibt es Bilder (tools/kaw/hero_art.py): Herzen, kranke Herzen, goldene, Rüstung. */
const MOST = 200, ILL = 100, GOLDEN = 40, PLATES = 80;
/** Vergiftet, verdorrt und durchgefroren färben sich die Herzen (wie bei Minecraft). */
function ailing(player, own) {
  if (player.getEffect("poison") || player.getEffect("fatal_poison")) return "g";
  if (player.getEffect("wither")) return "d";
  let cold = false;
  try {
    cold = player.dimension.getBlock(player.location)?.typeId === "minecraft:powder_snow";
  } catch {
    // über oder unter der Welt
  }
  own.snow = cold ? own.snow + 1 : 0;
  return own.snow > 28 ? "f" : "";                                    // nach sieben Sekunden (Takte zu fünf Ticks)
}
const bare = player => ["H", "K", "G"].forEach(name => mark(player, `kaw:hud${name}`, ""));
function hearts(player, own) {
  if (ask("no_hearts", { player })) {                         // „Blindes Vertrauen“: Dann weiß er nicht, wie es um ihn steht
    own.compact = false;
    own.hidden = "";
    return bare(player);
  }
  const { now, max, armor } = body(player);
  const compact = (own.compact = setting(player, "hearts") && (max > 40 || armor > 20));
  const hide = compact ? "ja" : "nein";
  if (own.hidden !== hide) {
    player.onScreenDisplay.setHudVisibility(compact ? HudVisibility.Hide : HudVisibility.Reset, [HudElement.Health, HudElement.Armor]);
    own.hidden = hide;
  }
  if (!compact) return bare(player);
  const points = Math.ceil(now - 1e-6), ill = points <= ILL ? ailing(player, own) : "", extra = golden(player);
  mark(player, "kaw:hudH", ill + code(points, MOST, 3));
  mark(player, "kaw:hudK", extra ? code(Math.ceil(extra), GOLDEN, 2) : "");
  mark(player, "kaw:hudG", armor > 0 ? code(Math.max(1, armor), PLATES, 2) : "");
}

/** Der kleine Text über der Erfahrungsleiste: was gerade dazukam, freie Punkte, ein nahes Ziel oder wie viel noch fehlt. */
function hint(player, data, level, own) {
  if (system.currentTick < own.until) return ["§e", t("hud.kingdomsatwar.hero.plus", number(own.gained))];
  const free = unspent(data);
  if (free > 0) return [free > 1 ? "§a" : "§7", t(free === 1 ? "kaw.hero.hud.point" : "hud.kingdomsatwar.hero.points", free)];
  const goal = nextGoal(data);
  if (goal && goal.level - level <= NEAR) {
    const label = goal.known.length ? t(`hero.kingdomsatwar.skill.${goal.known[0]}`) : t(goal.count === 1 ? "hero.kingdomsatwar.goal.talent" : "hero.kingdomsatwar.goal.talents", goal.count);
    return ["§6", t(goal.level - level === 1 ? "kaw.hero.hud.goal_next" : "kaw.hero.hud.goal", ...(goal.level - level === 1 ? [label] : [goal.level - level, label]))];
  }
  return ["§7", t("hud.kingdomsatwar.hero.to_next", number(total(level + 1) - data.xp))];
}

/** Mana und Fähigkeit in einem Feld: einmal je Sekunde – und sofort, wenn er welches ausgibt oder die Fähigkeit einsetzt oder wechselt. */
function power(player, own, ability, all) {
  const { now, max } = manaSeen(player), whole = Math.floor(now), top = Math.round(max), left = ability?.left ?? 0, shown = ability ? `${ability.id}${left > 0 ? " ruht" : ""}` : "";
  if (own.wanted && (all || whole < own.mana || shown !== own.ability)) {
    // so lange ruht sie insgesamt: Danach richtet sich der Schatten über ihrem Bild
    if (left > own.rest || left <= 0 || !own.ability.startsWith(ability.id)) own.rest = left;
    own.mana = whole;
    own.ability = shown;
    mark(player, "kaw:hudA", ability?.id ?? "mana");
    mark(player, "kaw:hudW", `${bar(top ? whole / top : 0)}${left > 0 ? shade(left / own.rest) : ""}§r§b${whole}§7/${top}${left > 0 ? `  §e${Math.ceil(left / 20)} s` : ""}`);
  }
  return whole < top;
}

/** Alles, was sich nur ab und zu ändert: einmal je Sekunde, und sofort, wenn etwas geschah (`stale`). */
function draw(player, own) {
  const data = hero(player), mode = setting(player, "hud");
  own.stale = false;
  hearts(player, own);
  const lines = [...own.lines.values()].sort((a, b) => a.order - b.order).flatMap(({ content }, i) => (i ? ["\n§r", content] : ["§r", content]));
  mark(player, "kaw:hudT", lines);
  own.wanted = false;
  if (mode !== "bar") return ["L", "P", "W", "A"].forEach(name => mark(player, `kaw:hud${name}`, ""));
  const level = levelFor(data.xp);
  mark(player, "kaw:hudL", `§e${level}`);
  mark(player, "kaw:hudP", [`${bar(progress(data.xp))}§r`, ...hint(player, data, level, own), data.deaths ? `  §7${G.skull} ${data.deaths}` : ""]);
  const ability = abilityView(player);
  own.wanted = !!ability || power(player, own, ability) || MANA_NODES.some(name => rank(player, name) > 0) || ask("wants_mana", { player }, false);
  if (own.wanted) power(player, own, ability, true);
  else for (const name of ["W", "A"]) mark(player, `kaw:hud${name}`, "");
}

const paint = guard("Heldenleiste", (player, all) => {
  const own = view(player);
  if (own.stale || all) return void (alive(player) && draw(player, own));
  if (own.compact) hearts(player, own);
  if (own.wanted) power(player, own, abilityView(player));
  else if (setting(player, "hud") === "bar" && power(player, own)) draw(player, own);          // er hat gerade Mana ausgegeben: Leiste zeigen
});
let beat = 0;
every(5, () => {
  beat++;
  for (const player of everyone()) paint(player, beat % 4 === 0);
}, "Heldenleiste");
const stale = ({ player }) => player && void (view(player).stale = true);
for (const name of ["talent_learned", "level_up", "level_down"]) on(name, stale);
onStats(player => stale({ player }));

// Ersatz für alle, die lieber eine Textzeile haben (oder deren Bildschirm andere Pakete umgebaut haben)
every(40, () => {
  for (const player of everyone()) {
    if (setting(player, "hud") !== "line" || !alive(player)) continue;
    const data = hero(player), level = levelFor(data.xp), { now, max } = manaSeen(player), ability = abilityView(player);
    actionbar(player, `${G.badge}§e${level} `, glyphBar(progress(data.xp), 8), now < max - 0.5 ? ` ${G.mana}§b${Math.floor(now)}` : "",
      ability ? ["", " §f", t(`hero.kingdomsatwar.ability.${ability.id}`), ability.left > 0 ? ` §e${Math.ceil(ability.left / 20)}` : ""].reduce((a, b) => join(a, b)) : "",
      data.deaths ? ` §7${G.skull}${data.deaths}` : "");
  }
}, "Heldenzeile");

world.afterEvents.playerLeave.subscribe(event => [views, gold].forEach(map => map.delete(event.playerId)));
world.afterEvents.playerSpawn.subscribe(guard("Heldenleiste", ({ player }) => {
  Object.assign(view(player), { hidden: "", stale: true });
}));
/** Namen der Knoten, für andere Dateien dieses Themas. */
export const nodeName = name => t(NODES[name].t && !NODES[name].tier ? `hero.kingdomsatwar.talent.${NODES[name].t}` : `hero.kingdomsatwar.skill.${name}`);
