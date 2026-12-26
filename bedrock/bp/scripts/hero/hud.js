// Die Heldenleiste: links der Schnellleiste Stufe, Erfahrung und Tode, rechts davon Mana und Fähigkeit, darüber Herzen und Rüstung in Schichten (am Handy oben
// links). Gezeichnet wird sie von ui/kaw_held.json (tools/kaw/leiste.py); hier steht nur, was darin steht. Alles reist in der einen Zustandsnachricht
// (core/screen.js) auf festen Stellen (ohne die Lücken):
//   kaw:held   l2070 a1 x0654 t0003                  Stufe (wie viele Ziffern, dann drei) · Tafel zu sehen (2: Vampir)? · was der Leiste fehlt · Tode oder Blut
//   kaw:leben  r1 a b 0350 §l23½                     Reihe zu sehen? · volle Schicht darunter · ihre Farbe · was ihr fehlt · die Zahl; ebenso kaw:gold, kaw:panzer
//   kaw:magie  a1 x0383 s0400 whirlwind....... …     Tafel zu sehen? · was dem Mana fehlt · was dem Schatten fehlt · Fähigkeit · Text
//   kaw:ritt   m10 x0340 n0240                       großes Reittier: zu sehen (10; unter Wasser eine Etage höher: 01)? · was ihm fehlt · Lebenspunkte
//   kaw:wirk   w200000000000010                      oben rechts unsere eigenen Wirkungen: 2 zu sehen, 1 halb durchsichtig (blinkt kurz vor dem Ende), 0 nicht da
//   kaw:satz   der Hinweis über der Erfahrung, übersetzt vom Gerät
// Die Herzen des Spiels blendet nicht das Script aus, sondern der Bildschirm – genau dann, wenn in der Nachricht, die er hat, unsere stehen. So sind immer welche
// da. Dazu höchstens zwei Zeilen anderer Themen über der Schnellleiste (kaw:hudT):
//
//   hudLine(player, "backofen", ["§6", t("…")])        eine Zeile (Text oder Bausteine); kleine `order` steht oben
//   hudLine(player, "backofen")                         nimmt sie wieder weg
//   emit("hud_line", { player, source, content, order })   dasselbe, ohne diese Datei zu kennen
import { GameMode, HudElement, HudVisibility, system, world } from "@minecraft/server";
import { armorOf } from "../core/attributes.js";
import { answer, ask, on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { lasting } from "../core/effects.js";
import { everyone } from "../core/everyone.js";
import { manaSeen } from "../core/mana.js";
import { digits, gone, mark } from "../core/screen.js";
import { mountBelow } from "../core/riding.js";
import { onStats, share, stat } from "../core/stats.js";
import { actionbar, join, t } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { SIGNS } from "../data/effect_signs.js";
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
/** So viele Stellen hat der Text neben dem Mana (geschnitten wird nach Bytes, eine Farbe hat drei). */
const POWER = 28;
const fill = text => text + " ".repeat(Math.max(0, POWER - text.length - (text.match(/§/g)?.length ?? 0)));
/** Wer sich die einfache Zeile gewünscht hat, dessen Bildschirm haben vielleicht andere Pakete umgebaut: Große Titel zeigt ihm das Spiel selbst. */
answer("plain_screen", ({ player }) => setting(player, "hud") === "line");
/** Sieht er die Tafeln? Und `ask("hero_panel", { player })`: Wer nicht aufsteigt (der Vampir), nennt hier, was statt der Stufe dort steht: { share, count, text }. */
const barred = player => setting(player, "hud") === "bar" && player.getGameMode() !== GameMode.Spectator;
answer("hero_bar", ({ player }) => barred(player));

/**
 * Spieler -> { gained, until, lines: Map(quelle -> { content, order }), stale: neu zeichnen, wanted: Manaleiste zu sehen,
 *   mana, ability: wie sie zuletzt gezeichnet wurden, rest: so lange ruht die Fähigkeit insgesamt, snow: seit so vielen Takten im Pulverschnee }
 */
const views = new Map();
const view = player => {
  let found = views.get(player.id);
  if (!found) views.set(player.id, (found = { gained: 0, until: 0, lines: new Map(), stale: true, wanted: false, mana: 0, ability: "", rest: 0, snow: 0 }));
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
  const max = Math.max(2, (20 + stat(player, "health")) * share(player, "health_share"));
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
  const effect = player.getEffect("absorption");
  if (!effect) return gold.delete(player.id), 0;
  // (wer mit laufender Wirkung geht und wiederkommt, dem meldet das Spiel sie nicht noch einmal: Dann zählt, was sie höchstens gibt)
  if (!gold.has(player.id)) gold.set(player.id, 4 * (effect.amplifier + 1));
  return Math.max(1, gold.get(player.id));
}

/** Farben der Schichten, von unten nach oben (tools/kaw/hero_art.py): gesunde Herzen, Rüstung. Kranke und goldene haben je eine. */
const HEALTHY = "abcdefgh", GOLDEN = "k", PLATES = "abcd";
/** Eine Reihe auf festen Stellen: zu sehen, die volle Schicht darunter (x: leere Fassungen), ihre Farbe, was ihr rechts fehlt, die Zahl. */
function layers(points, colors, text) {
  const tier = Math.floor((points - 1) / 20), rest = (points - 1) % 20 + 1, color = n => colors[n % colors.length];
  return `r1${tier ? color(tier - 1) : "x"}${color(tier)}${rest === 20 ? "0000" : digits(1000 - (4000 * rest + 500) / 81, 4)}§l${text}`;
}
/** Punkte als Herzen: 47 -> „23½“. */
const halves = points => `${points >> 1 || ""}${points % 2 ? "½" : ""}`;
/** Vergiftet, verdorrt und durchgefroren färben sich die Herzen (wie bei Minecraft). */
function ailing(player, own) {
  if (player.getEffect("poison") || player.getEffect("fatal_poison")) return "v";
  if (player.getEffect("wither")) return "w";
  let cold = false;
  try {
    cold = player.dimension.getBlock(player.location)?.typeId === "minecraft:powder_snow";
  } catch {
    // über oder unter der Welt
  }
  own.snow = cold ? own.snow + 1 : 0;
  return own.snow > 28 ? "y" : "";                                    // nach sieben Sekunden (Takte zu fünf Ticks)
}
/**
 * Herzen und Rüstung in Schichten, sobald sie die gewohnten Reihen sprengen: mehr als zwanzig Herzen oder zehn Panzer, oder mehr als drei Reihen übereinander –
 * so viel Platz ist unter dem Namen des Gegenstands (die Etagen in tools/kaw/leiste.py).
 */
function hearts(player, own) {
  // „Blindes Vertrauen“: Dann weiß er nicht, wie es um ihn steht. Und wer schöpft oder zusieht, dem zeigt das Spiel auch keine
  const seen = setting(player, "hearts") && !ask("no_hearts", { player }) && ![GameMode.Creative, GameMode.Spectator].includes(player.getGameMode());
  const { now = 0, max = 0, armor = 0 } = seen ? body(player) : {}, gold = seen ? Math.ceil(golden(player)) : 0;
  const compact = max > 40 || armor > 20 || Math.ceil((max + gold) / 20) + (armor > 0) > 3;
  const points = Math.max(1, Math.ceil(now - 1e-6) || 1), plates = armor > 0 ? Math.max(1, Math.min(80, Math.round(armor))) : 0;
  mark(player, "kaw:leben", compact ? layers(points, ailing(player, own) || HEALTHY, halves(points)) : "");
  mark(player, "kaw:gold", compact && gold > 0 ? layers(gold, GOLDEN, halves(gold)) : "");
  mark(player, "kaw:panzer", compact && plates ? layers(plates, PLATES, plates) : "");
}
/** Ab so vielen Lebenspunkten bekommt ein Reittier seine eigene Zeile (bis dahin genügen Minecrafts zwei Reihen Herzen). */
const BEAST = 40;
function ride(player) {
  const life = mountBelow(player)?.getComponent("minecraft:health"), most = life?.effectiveMax ?? 0;
  mark(player, "kaw:ritt", most > BEAST && player.getGameMode() !== GameMode.Spectator ? `m${player.isInWater ? "01" : "10"}x${gone(life.currentValue / most)}n${digits(Math.ceil(life.currentValue), 4)}` : "");
}
/** So viele Ticks vor dem Ende fängt ein Zeichen an zu blinken. */
const FADING = 100;
/** Unsere eigenen Wirkungen, jede mit ihrem Bild (tools/kaw/wirkzeichen.py) – die Zustände von Minecraft zeigt das Spiel selbst. */
function signs(player) {
  const flags = SIGNS.map(() => 0);
  for (const [kind, left] of lasting(player)) if (SIGNS.includes(kind)) flags[SIGNS.indexOf(kind)] = left > FADING || beat % 4 < 2 ? 2 : 1;
  mark(player, "kaw:wirk", flags.some(Boolean) ? `w${flags.join("")}` : "");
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
    mark(player, "kaw:magie", `a1x${gone(top ? whole / top : 0)}s${gone(left > 0 ? left / own.rest : 0)}${(ability?.id ?? "mana").padEnd(16, ".")}`
      + fill(`§b${whole}§7/${top}${left > 0 ? `  §e${Math.ceil(left / 20)} s` : ""}`));
  }
  return whole < top;
}

/** Alles, was sich nur ab und zu ändert: einmal je Sekunde, und sofort, wenn etwas geschah (`stale`). */
function draw(player, own) {
  const data = hero(player), bar = barred(player), other = bar ? ask("hero_panel", { player }) : undefined;
  own.stale = false;
  const level = levelFor(data.xp);
  if (other) mark(player, "kaw:held", `l1000a2x${gone(other.share)}t${digits(other.count, 4)}`);
  else mark(player, "kaw:held", bar ? `l${Math.min(4, String(level).length)}${digits(level % 1000, 3)}a1x${gone(progress(data.xp))}t${digits(data.deaths, 4)}` : "");
  mark(player, "kaw:satz", bar ? other?.text ?? hint(player, data, level, own) : "");
  // zwei Zeilen haben Platz, ein Drittes rückt in die zweite; mit einem Vierten bräche sie um und schöbe die erste an das, was der Erzähler sagt
  mark(player, "kaw:hudT", [...own.lines.values()].sort((a, b) => a.order - b.order).slice(0, 3).flatMap(({ content }, i) => [["§r", "\n§r"][i] ?? "§r   ", content]));
  own.wanted = false;
  if (!bar) return mark(player, "kaw:magie", "");
  const ability = abilityView(player);
  own.wanted = !!ability || power(player, own, ability) || MANA_NODES.some(name => rank(player, name) > 0) || ask("wants_mana", { player }, false);
  if (own.wanted) power(player, own, ability, true);
  else mark(player, "kaw:magie", "");
}

const paint = guard("Heldenleiste", (player, all) => {
  const own = view(player);
  ride(player);
  hearts(player, own);
  signs(player);
  if (own.stale || all) return void (alive(player) && draw(player, own));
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
    if (setting(player, "hud") !== "line" || !alive(player) || ask("line_busy", { player }, false)) continue;      // (im Bosskampf steht dort sein Leben)
    const data = hero(player), level = levelFor(data.xp), { now, max } = manaSeen(player), ability = abilityView(player);
    actionbar(player, `${G.badge}§e${level} `, glyphBar(progress(data.xp), 8), now < max - 0.5 ? ` ${G.mana}§b${Math.floor(now)}` : "",
      ability ? ["", " §f", t(`hero.kingdomsatwar.ability.${ability.id}`), ability.left > 0 ? ` §e${Math.ceil(ability.left / 20)}` : ""].reduce((a, b) => join(a, b)) : "",
      data.deaths ? ` §7${G.skull}${data.deaths}` : "");
  }
}, "Heldenzeile");

world.afterEvents.playerLeave.subscribe(event => [views, gold].forEach(map => map.delete(event.playerId)));
world.afterEvents.playerSpawn.subscribe(guard("Heldenleiste", ({ player }) => {
  // bis 1.0.3 blendete das Script die Herzen des Spiels selbst aus: für alle Fälle zurücknehmen (ein Fluch, der sie verbirgt, tut es gleich wieder)
  player.onScreenDisplay.setHudVisibility(HudVisibility.Reset, [HudElement.Health, HudElement.Armor]);
  view(player).stale = true;
}));
/** Namen der Knoten, für andere Dateien dieses Themas. */
export const nodeName = name => t(NODES[name].t && !NODES[name].tier ? `hero.kingdomsatwar.talent.${NODES[name].t}` : `hero.kingdomsatwar.skill.${name}`);
