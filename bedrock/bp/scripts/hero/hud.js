// Die Anzeigen des Helden, an denselben Stellen wie in Java: oben links Abzeichen, Stufe und Erfahrung – drei Sekunden lang, sobald etwas dazukommt –, links neben
// der Schnellleiste die Fähigkeit (rechts davon der Zauber: magic/staff.js), über dem Hunger das Mana, darüber Herzen und Rüstung in Schichten. Gezeichnet werden sie
// von ui/kaw_held.json; hier steht nur, was darin steht. Alles reist in der einen Zustandsnachricht (core/screen.js) auf festen Stellen; welche es sind, erklärt der Kopf
// von tools/kaw/leiste.py. Die Herzen des Spiels blendet nicht das Script aus, sondern der Bildschirm – genau dann, wenn in der Nachricht, die er hat, unsere stehen. So
// sind immer welche da. Dazu höchstens zwei Zeilen anderer Themen über der Schnellleiste (kaw:hudT):
//
//   hudLine(player, "backofen", ["§6", t("…")])        eine Zeile (Text oder Bausteine); kleine `order` steht oben
//   hudLine(player, "backofen")                         nimmt sie wieder weg
//   emit("hud_line", { player, source, content, order })   dasselbe, ohne diese Datei zu kennen; mit `ticks` verschwindet sie danach von selbst
import { GameMode, HudElement, HudVisibility, system, world } from "@minecraft/server";
import { armorOf } from "../core/attributes.js";
import { answer, ask, on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { lasting } from "../core/effects.js";
import { everyone } from "../core/everyone.js";
import { manaSeen } from "../core/mana.js";
import { digits, gone, large, mark } from "../core/screen.js";
import { mountBelow } from "../core/riding.js";
import { onStats, share, stat } from "../core/stats.js";
import { actionbar, german, join, t, tell as say } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { SIGNS } from "../data/effect_signs.js";
import { LEVEL, NODES } from "../data/hero.js";
import { number } from "./format.js";
import { G, glyphBar } from "./glyphs.js";
import { set, setting } from "./settings.js";
import { hero, levelFor, progress, total } from "./state.js";
import { nextGoal, unspent } from "./tree.js";

/** So lange (Ticks) steht die Anzeige nach dem letzten Gewinn, so lange davon verblasst sie; was in dieser Zeit dazukommt, zählt zusammen. */
const SHOW = 60, FADE = 13;
/** So viele Stufen vorher meldet die Leiste ein Ziel. */
const NEAR = 3;
/** Was oben links steht (HERE in tools/kaw/leiste.py; die große Fassung ist eins mehr). */
const HERO = 1, FADING_HERO = 3, VAMPIRE = 5, ALWAYS = 7;
/** Wer sich die einfache Zeile gewünscht hat, dessen Bildschirm haben vielleicht andere Pakete umgebaut: Große Titel zeigt ihm das Spiel selbst. */
answer("plain_screen", ({ player }) => setting(player, "hud") === "line");
/** Sieht er die gezeichneten Anzeigen? */
const drawn = player => ["bar", "always"].includes(setting(player, "hud")) && player.getGameMode() !== GameMode.Spectator;
answer("hero_bar", ({ player }) => drawn(player));

/**
 * Spieler -> { gained, until: so lange steht der Gewinn da, turn: der wievielte (1 und 2 im Wechsel), before: was der Leiste davor fehlte,
 *   lines: Map(quelle -> { content, order, until }), stale: neu zeichnen, mana, ability: wie sie zuletzt dastanden, rest: so lange ruht die Fähigkeit insgesamt,
 *   snow: seit so vielen Takten im Pulverschnee, hearts, wound: letzte Punktzahl und der wievielte Treffer }
 */
const views = new Map();
const view = player => {
  let found = views.get(player.id);
  if (!found) views.set(player.id, (found = { gained: 0, until: 0, turn: 0, before: "1000", lines: new Map(), stale: true, mana: 0, ability: "", rest: 0, snow: 0, hearts: 0, wound: 0 }));
  return found;
};

/** Neue Heldenerfahrung: Die Anzeige erscheint, und „+40“ springt herein; was schnell hintereinander kommt, zählt zusammen. */
export function gain(player, amount) {
  const own = view(player), now = system.currentTick, { xp } = hero(player), before = xp - amount;
  own.gained = (now < own.until ? own.gained : 0) + amount;
  own.until = now + SHOW;
  own.turn = own.turn === 1 ? 2 : 1;
  own.before = levelFor(before) < levelFor(xp) ? "1000" : gone(progress(before));          // eine neue Stufe: Die Leiste beginnt von vorn
  own.stale = true;
}

export function hudLine(player, source, content, order = 100, ticks = Infinity) {
  const own = view(player), { lines } = own, none = content === undefined || content === null || content === "", last = lines.get(source);
  const next = none ? undefined : { content: Array.isArray(content) ? join(...content) : content, order };
  if (next && last) last.until = system.currentTick + ticks;
  if (JSON.stringify(last && { content: last.content, order: last.order }) === JSON.stringify(next)) return;            // manche melden sich jeden Takt
  if (next) lines.set(source, { ...next, until: system.currentTick + ticks });
  else lines.delete(source);
  own.stale = true;
}
on("hud_line", ({ player, source, content, order, ticks }) => hudLine(player, source, content, order, ticks));

/** Was die Leiste über die gewählte Fähigkeit wissen will – abilities.js trägt sich hier ein: player => ({ id, left }) oder undefined. */
let abilityView = () => undefined;
export const showAbility = fn => void (abilityView = fn);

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
answer("golden", ({ player }) => golden(player));

/** Farben der Schichten, von unten nach oben (tools/kaw/hero_art.py): gesunde Herzen, Rüstung. Kranke und goldene haben je eine. */
const HEALTHY = "abcdefgh", GOLDEN = "k", PLATES = "abcd";
/** … und die Zahl daneben, je Schicht das Farbzeichen, das ihr am nächsten kommt. */
const INK = { a: "§c", b: "§6", c: "§d", d: "§u", e: "§9", f: "§b", g: "§a", h: "§f", k: "§p", v: "§q", w: "§7", y: "§b" }, STEEL = { a: "§f", b: "§6", c: "§b", d: "§u" };
/** Was einer Reihe mit so vielen halben Herzen (oder Panzern) rechts fehlt. */
const lacks = points => {
  const rest = (points - 1) % 20 + 1;
  return rest === 20 ? "0000" : digits(1000 - (4000 * rest + 500) / 81, 4);
};
/** Eine Reihe auf festen Stellen: zu sehen, die volle Schicht darunter (x: leere Fassungen), ihre Farbe, was ihr rechts fehlt, die Zahl in ihrer Farbe. */
function layers(points, colors, ink, text) {
  const tier = Math.floor((points - 1) / 20), color = n => colors[n % colors.length];
  return `r1${tier ? color(tier - 1) : "x"}${color(tier)}${lacks(points)}${ink[color(tier)]}${text}`;
}
/** Punkte als Herzen, in seiner Sprache: 47 -> „23,5“ (der Punkt des Englischen ginge auf dem Weg verloren: „23½“). */
const halves = (player, points) => (points % 2 ? `${points >> 1 || (german(player) ? "0" : "")}${german(player) ? ",5" : "½"}` : String(points >> 1));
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
 * so viel Platz ist unter dem Namen des Gegenstands (die Etagen in tools/kaw/leiste.py). Ein Treffer lässt das verlorene Leben kurz nachleuchten.
 */
function hearts(player, own) {
  // „Blindes Vertrauen“: Dann weiß er nicht, wie es um ihn steht. Und wer schöpft oder zusieht, dem zeigt das Spiel auch keine
  const seen = setting(player, "hearts") && !ask("no_hearts", { player }) && ![GameMode.Creative, GameMode.Spectator].includes(player.getGameMode());
  const { now = 0, max = 0, armor = 0 } = seen ? body(player) : {}, gold = seen ? Math.ceil(golden(player)) : 0;
  const compact = max > 40 || armor > 20 || Math.ceil((max + gold) / 20) + (armor > 0) > 3;
  const points = Math.max(1, Math.ceil(now - 1e-6) || 1), plates = armor > 0 ? Math.max(1, Math.min(80, Math.round(armor))) : 0, sick = compact && ailing(player, own);
  mark(player, "kaw:leben", compact ? layers(points, sick || HEALTHY, INK, halves(player, points)) : "");
  // (wie viele goldene es sind, steht wie in Java erst da, wenn eine Reihe nicht reicht)
  mark(player, "kaw:gold", compact && gold > 0 ? layers(gold, GOLDEN, INK, gold > 20 ? `+${halves(player, gold)}` : "") : "");
  mark(player, "kaw:panzer", compact && plates ? layers(plates, PLATES, STEEL, plates) : "");
  if (compact && points < own.hearts) {
    own.wound = own.wound === 1 ? 2 : 1;
    mark(player, "kaw:weh", `w${own.wound}${Math.floor((own.hearts - 1) / 20) > Math.floor((points - 1) / 20) ? "0000" : lacks(own.hearts)}`);
  } else if (!compact) mark(player, "kaw:weh", "");
  own.hearts = points;
}
/** Ab so vielen Lebenspunkten bekommt ein Reittier seine eigene Zeile (bis dahin genügen Minecrafts zwei Reihen Herzen). */
const BEAST = 40;
const mountLife = player => mountBelow(player)?.getComponent("minecraft:health");
function ride(player) {
  const life = mountLife(player), most = life?.effectiveMax ?? 0;
  mark(player, "kaw:ritt", most > BEAST && player.getGameMode() !== GameMode.Spectator ? `m${player.isInWater ? "01" : "10"}x${gone(life.currentValue / most)}n${digits(Math.ceil(life.currentValue), 4)}` : "");
}
/** So viele Reihen stehen rechts schon über der Erfahrung: Hunger, unter Wasser die Luft, das Leben des Reittiers. */
function above(player) {
  if ([GameMode.Creative, GameMode.Spectator].includes(player.getGameMode())) return 0;
  const most = mountLife(player)?.effectiveMax ?? 0;
  return Math.min(3, 1 + (player.isInWater ? 1 : 0) + (most > BEAST ? 1 : Math.ceil(most / 20)));
}
/** So viele Ticks vor dem Ende fängt ein Zeichen an zu blinken. */
const FADING = 100;
/** Unsere eigenen Wirkungen, jede mit ihrem Bild (tools/kaw/wirkzeichen.py) – die Zustände von Minecraft zeigt das Spiel selbst. */
function signs(player) {
  const flags = SIGNS.map(() => 0);
  for (const [kind, left] of lasting(player)) if (SIGNS.includes(kind)) flags[SIGNS.indexOf(kind)] = left > FADING || beat % 4 < 2 ? 2 : 1;
  mark(player, "kaw:wirk", flags.some(Boolean) ? `w${flags.join("")}` : "");
}

/** Mana und Fähigkeit in einem Feld: einmal je Sekunde – und sofort, wenn er welches ausgibt oder die Fähigkeit einsetzt oder wechselt. */
function power(player, own, all) {
  const ability = abilityView(player), { now, max } = manaSeen(player), whole = Math.floor(now), left = ability?.left ?? 0, shown = ability ? `${ability.id}${left > 0 ? " ruht" : ""}` : "";
  if (!(all || whole < own.mana || shown !== own.ability)) return;
  // so lange ruht sie insgesamt: Danach richtet sich der Schatten über ihrem Bild
  if (left > own.rest || left <= 0 || !own.ability.startsWith(ability.id)) own.rest = left;
  own.mana = whole;
  own.ability = shown;
  // Wie in Java sieht es, wer den Stab hält – dazu jeder, dem gerade etwas fehlt (manche Talente und Runen brauchen auch welches), und wer alles immer sehen will
  const wanted = setting(player, "hud") === "always" || ask("wants_mana", { player }, false) || whole < Math.floor(max);
  if (!ability && !wanted) return mark(player, "kaw:magie", "");
  const cost = Math.min(ask("spell_cost", { player }, 0), max), enough = now + 1e-3 >= cost;
  mark(player, "kaw:magie", `a${ability ? 1 : 0}x${gone(now / max)}s${gone(left > 0 ? left / own.rest : 0)}${(ability?.id ?? "mana").padEnd(16, ".")}m${wanted ? 1 : 0}c${gone((enough ? now - cost : now) / max)}e${enough ? 1 : 0}`
    + `n${digits(whole, 4)}r${digits(Math.ceil(left / 20), 3)}h${above(player)}`);
}

/** Was es am nächsten Ziel gibt (`nextGoal` in tree.js): der Knoten, den er schon sieht, sonst nur, wie viele es sind. */
export const goalName = ({ known, count }) => (known.length ? t(`hero.kingdomsatwar.skill.${known[0]}`) : t(count === 1 ? "hero.kingdomsatwar.goal.talent" : "hero.kingdomsatwar.goal.talents", count));
/** Die Zeilen neben dem Abzeichen: Stufe, freie Punkte, was eben dazukam, was noch fehlt, ein nahes Ziel. */
function rows(data, level, own, near) {
  const free = unspent(data), label = near && goalName(near);
  return ["§r", t("hud.kingdomsatwar.hero.level", level),
    "\n§r", ...(free ? [t(free === 1 ? "kaw.hero.hud.point" : "hud.kingdomsatwar.hero.points", free)] : []),
    "\n§r", ...(system.currentTick < own.until ? [t("hud.kingdomsatwar.hero.plus", number(own.gained))] : []),
    "\n§r", ...(level < LEVEL.MAX_LEVEL ? [t("hud.kingdomsatwar.hero.to_next", number(total(level + 1) - data.xp))] : []),
    "\n§r", ...(near ? [near.level - level === 1 ? t("hud.kingdomsatwar.hero.goal.one", 1, label) : t("hud.kingdomsatwar.hero.goal", near.level - level, label)] : [])];
}
/**
 * Oben links. Ein Vampir steigt nicht auf: `ask("hero_panel", { player })` nennt, was statt der Stufe dort steht (events/vampire/hud.js) –
 * { share: Anteil des Blutpfads, drops: [ganze, samt dem flackernden], day: 1 Tag, 2 Nacht, 3 zeitlos, sun: es brennt, bat: Fledermaus, lines: sechs Zeilen }.
 */
function corner(player, own) {
  const data = hero(player), level = levelFor(data.xp), more = large(player) ? 1 : 0, now = system.currentTick;
  const tell = (kind, missing, before, news, blood, text) => {
    mark(player, "kaw:held", `l${Math.min(4, String(level).length)}${digits(level % 1000, 3)}a${kind}x${missing}t${before}`);
    mark(player, "kaw:neu", news);
    mark(player, "kaw:blut", blood);
    mark(player, "kaw:satz", text);
  };
  const missing = gone(progress(data.xp)), other = drawn(player) ? ask("hero_panel", { player }) : undefined;
  if (other) {
    const empty = count => [10 - Math.min(10, count), 10 - Math.max(0, count - 10)].map(n => digits(n, 2)).join("");
    return tell(VAMPIRE + more, gone(other.share), "1000", `n${other.drops[0] < other.drops[1] ? 1 : 0}0${other.day}${other.sun ? 1 : 0}${other.bat ? 1 : 0}`, `b${other.drops.map(empty).join("")}`, other.lines.flatMap((line, i) => [i ? "\n§r" : "§r", ...line]));
  }
  const always = setting(player, "hud") === "always", fresh = now < own.until;
  if (!drawn(player) || !always && !fresh) return tell(0, missing, missing, "", "", "");
  const goal = nextGoal(data), near = goal && goal.level - level <= NEAR ? goal : undefined;
  tell(always ? ALWAYS + more : (own.until - now > FADE ? HERO : FADING_HERO) + more, missing, fresh ? own.before : missing, `n${fresh ? own.turn : 0}${near ? 1 : 0}000`, "", rows(data, level, own, near));
}

/** Alles, was sich nur ab und zu ändert: einmal je Sekunde, und sofort, wenn etwas geschah (`stale`). */
function draw(player, own) {
  own.stale = false;
  corner(player, own);
  // zwei Zeilen haben Platz, ein Drittes rückt in die zweite; mit einem Vierten bräche sie um und schöbe die erste an das, was der Erzähler sagt
  mark(player, "kaw:hudT", [...own.lines.values()].sort((a, b) => a.order - b.order).slice(0, 3).flatMap(({ content }, i) => [["§r", "\n§r"][i] ?? "§r   ", content]));
  if (drawn(player)) power(player, own, true);
  else mark(player, "kaw:magie", "");
}

/** Beim ersten Mal erfährt er, dass sie von selbst wiederkommt und wie sie stehen bleibt (bis 1.0.14 stand sie immer da). */
function explain(player) {
  if (setting(player, "hud") !== "bar" || setting(player, "hud_told") || !drawn(player)) return;
  set(player, "hud_told", true);
  say(player, "§7", t("kaw.hero.hud.told"));
}

const paint = guard("Heldenleiste", (player, all) => {
  const own = view(player), now = system.currentTick;
  ride(player);
  hearts(player, own);
  signs(player);
  for (const [source, { until }] of own.lines) if (until <= now) own.lines.delete(source), own.stale = true;
  // (sie verblasst und geht: Beides kommt auf den Takt genau)
  if (own.until && own.until - now <= FADE) {
    own.stale = true;
    if (own.until <= now) own.until = 0, explain(player);
  }
  if (own.stale || all) return void (alive(player) && draw(player, own));
  if (drawn(player)) power(player, own, false);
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
