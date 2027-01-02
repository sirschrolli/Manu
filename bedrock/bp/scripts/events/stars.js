// Sternbilder (wie Stargazing in der Java-Mod): Achtzehn gibt es, in einer Nacht stehen höchstens zwei am Himmel – in achtzehn Nächten jedes genau
// einmal, in mondlosen Nächten eher zwei, bei Vollmond eher keins. Wer unter freiem, klarem Himmel zwei Sekunden lang durch ein Fernrohr auf eines
// schaut, hat es gefunden; das erste jeder Nacht segnet ihn bis zum Morgen.
import { world } from "@minecraft/server";
import { CONSTELLATIONS, REACH } from "../data/events.js";
import { STAR } from "../data/windows.js";
import { ask } from "../core/bus.js";
import { apply } from "../core/effects.js";
import { sound } from "../core/fx.js";
import { onTouch } from "../core/device.js";
import { drawn, list } from "../core/menu.js";
import { onUse } from "../core/press.js";
import { gone, large, mark } from "../core/screen.js";
import { playerBook } from "../core/store.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { every, guard, soon } from "../core/time.js";
import { DAY, day, JavaRandom, mixedSeed, seed, sunAngle, time } from "./clock.js";
import { feat } from "./frame.js";
import { underSky } from "./land.js";
import { FAR, onSky } from "./sky.js";
import { effectName, rgb, tint } from "./words.js";
import { raining } from "./weather.js";

const NIGHTS = CONSTELLATIONS.length, PAIRS = 5, WATCH = 40, AIM = Math.cos(7 * Math.PI / 180);
const book = playerBook("kaw:stars", () => ({ found: [], night: -1, blessing: null }));

// ------------------------------------------------------------------------------------------- Der Himmelskalender
/** Welche Sternbilder in dieser Nacht am Himmel stehen (Nummern) – dieselbe Mischung wie in Java. */
export function schedule(night, world_ = seed()) {
  const run = Math.floor(night / NIGHTS), today = ((night % NIGHTS) + NIGHTS) % NIGHTS;
  const random = new JavaRandom(mixedSeed(run, 0x5EB1A7E5C0FFEEn, world_));
  const light = [], order = [];
  for (let i = 0; i < NIGHTS; i++) {
    const n = run * NIGHTS + i;
    light.push(Math.fround(Math.abs(4 - (((n % 8) + 8) % 8)) / 4 + random.float() * 0.6));
    order.push(i);
  }
  order.sort((a, b) => light[a] - light[b]);
  const count = [];
  order.forEach((n, k) => (count[n] = k < PAIRS ? 2 : k < NIGHTS - PAIRS ? 1 : 0));
  const deck = CONSTELLATIONS.map((_, i) => i);
  for (let i = NIGHTS - 1; i > 0; i--) {
    const j = random.int(i + 1);
    [deck[i], deck[j]] = [deck[j], deck[i]];
  }
  let at = 0;
  for (let i = 0; i < today; i++) at += count[i];
  return deck.slice(at, at + count[today]);
}

let forced, cached;
/** Für diese Nacht stehen genau diese Sternbilder am Himmel (Befehl, Proben); ohne Angabe wieder die des Kalenders. */
export const forceStars = ids => void (forced = ids && { night: day(), ids: ids.map(id => CONSTELLATIONS.findIndex(c => c.id === id)).filter(i => i >= 0) });
export function tonight() {
  const night = day();
  if (forced?.night === night) return forced.ids;
  if (cached?.night !== night) cached = { night, ids: schedule(night) };
  return cached.ids;
}

/** Wo ein Sternbild gerade steht (Richtung; Norden ist −z). */
export function starDirection(index, t = time()) {
  const { hour, tilt } = CONSTELLATIONS[index], turn = (sunAngle(t) - hour) * Math.PI / 180, lean = tilt * Math.PI / 180;
  return { x: -Math.cos(lean) * Math.sin(turn), y: Math.cos(lean) * Math.cos(turn), z: Math.sin(lean) };
}
/** Wie hell die Sterne sind: in der Dämmerung auf- und abblendend, bei Regen gar nicht. */
const brightness = () => (raining() ? 0 : Math.max(0, Math.min(1, (time() - 12700) / 900, (23300 - time()) / 900)));

// ------------------------------------------------------------------------------------------- Am Himmel
const WIDTH = FAR * Math.tan(REACH * Math.PI / 180);
/** Durch das Fernrohr sieht man nur noch ein Zehntel. Java weitet diesen Blick zum Nachthimmel hin auf das 4,4fache (ConstellationSky, WIDEN), damit ein ganzes Sternbild hineinpasst.
 *  Das Blickfeld darf ein Addon dabei nicht ändern: Also rücken die Sterne so weit zusammen, solange er hindurchschaut – im Fernrohr sieht es genauso aus. */
const NARROW = 1 / 4.4;
onSky("Sternbilder", (player, tick) => {
  const shine = brightness();
  if (shine <= 0.02) return undefined;
  const { index: aimed, up = 0 } = watching.get(player.id) ?? {}, known = book.of(player).found, size = WIDTH * (up > 0 ? NARROW : 1);
  return tonight().flatMap(index => {
    const { color, id } = CONSTELLATIONS[index], dir = starDirection(index), own = rgb(color), lit = index === aimed;
    const twinkle = shine * (0.88 + 0.12 * Math.sin(tick * 0.085 + index * 2.1));
    return [
      { image: 8 + index, dir, size, alpha: (lit ? 1 : 0.85) * twinkle },
      { image: 26 + index, dir, size, color: lit ? own : { red: 0.75, green: 0.82, blue: 0.95 }, alpha: shine * (lit ? 0.9 : known.includes(id) ? 0.3 : 0.18) },
    ];
  });
});

// ------------------------------------------------------------------------------------------- Durch das Fernrohr
/** Wer gerade durch ein Fernrohr schaut: Spieler -> { index, ticks, up } */
const watching = new Map();
world.afterEvents.itemStartUse.subscribe(({ itemStack, source }) => {
  if (itemStack?.typeId === "minecraft:spyglass") watching.set(source.id, { index: undefined, ticks: 0, up: 0 });
});
const lower = ({ source }) => void (watching.delete(source.id) && source.isValid && mark(source, "kaw:blick"));
world.afterEvents.itemStopUse.subscribe(lower);
world.afterEvents.itemReleaseUse.subscribe(lower);
world.afterEvents.playerLeave.subscribe(({ playerId }) => watching.delete(playerId));

const STEP = 4;
every(STEP, () => {
  for (const [id, watch] of watching) {
    const player = world.getEntity(id);
    if (!player?.isValid) {
      watching.delete(id);
      continue;
    }
    const clear = player.dimension.id.endsWith("overworld") && brightness() >= 0.4 && underSky(player);
    const view = player.getViewDirection();
    let aimed, best = AIM;
    if (clear) {
      for (const index of tonight()) {
        const dir = starDirection(index), near = view.x * dir.x + view.y * dir.y + view.z * dir.z;
        if (dir.y >= 0.08 && near > best) [aimed, best] = [index, near];
      }
    }
    watch.ticks = aimed !== undefined && aimed === watch.index ? watch.ticks + STEP : 0;
    watch.index = aimed;
    watch.up = clear && view.y > 0.2 ? watch.up + STEP : 0;
    if (aimed === undefined) {
      // eine Nacht ohne Sternbild: nach einer Weile ein leiser Hinweis
      const nothing = watch.up > 50 && !tonight().length;
      see(player, 0, nothing ? ["§9", t("gui.kingdomsatwar.constellation.empty"), "\n§7", t("gui.kingdomsatwar.constellation.empty_hint"), "\n§r"] : undefined);
      continue;
    }
    if (watch.ticks === WATCH) find(player, aimed);
    show(player, aimed, Math.min(1, watch.ticks / WATCH));
  }
}, "Fernrohr");

/** Oben im Bild: drei Zeilen, dazwischen der Faden (tools/kaw/anzeigen.py, `gaze`); wer unsere Anzeigen nicht hat, liest es über der Schnellleiste. */
function see(player, share, words, known = false) {
  if (!ask("plain_screen", { player }, false)) mark(player, "kaw:blick", words ? [`${large(player) ? "g" : "k"}${known ? 2 : 1}0x${gone(share)}`, ...words] : "");
  else if (words) actionbar(player, ...words);
}

function show(player, index, share) {
  const { id, color, blessing } = CONSTELLATIONS[index], own = book.of(player), code = tint(color), known = own.found.includes(id);
  const hint = own.night === day() ? (own.blessing === id ? "tonight" : "blessed") : known ? "known" : "watch";
  see(player, share, [code, t(`constellation.kingdomsatwar.${id}`), "\n§7", t("gui.kingdomsatwar.constellation.blessing", effectName(blessing)),
    ...(share < 1 ? ["\n§7", t(hint === "watch" ? "kaw.events.stars.watch" : `gui.kingdomsatwar.constellation.${hint}`)] : ["\n§r"])], known);
}

/** Gefunden: Es kommt auf die Sternkarte, und das erste dieser Nacht segnet bis zum Morgen. Wahr, wenn es ihn gesegnet hat. */
export function find(player, index) {
  const { id, color, blessing, amplifier } = CONSTELLATIONS[index], own = book.of(player), night = day();
  const name = t(`constellation.kingdomsatwar.${id}`), code = tint(color);
  const fresh = !own.found.includes(id), bless = own.night !== night, before = own.blessing;
  if (fresh) own.found.push(id);
  if (bless) Object.assign(own, { night, blessing: id });
  book.touch(player);
  if (bless) {
    apply(player, blessing, Math.max(2400, DAY - time()), amplifier, { quiet: true });
    actionbar(player, code, t("message.kingdomsatwar.constellation.blessing", name, effectName(blessing)));
    sound(player.dimension, "AMETHYST_BLOCK_RESONATE", player.location, { volume: 1, pitch: 1.4 });
    sound(player.dimension, "BEACON_POWER_SELECT", player.location, { volume: 0.5, pitch: 1.6 });
  } else {
    actionbar(player, code, t(`message.kingdomsatwar.constellation.${id === before ? "watching" : fresh ? "found" : "again"}`, name, t(`constellation.kingdomsatwar.${before}`)));
    sound(player.dimension, "AMETHYST_BLOCK_CHIME", player.location, { volume: 1, pitch: 1.2 });
  }
  if (fresh) {
    feat(player, "adventure/constellation");
    feat(player, "adventure/all_constellations", id);
  }
  // ein zweites in derselben Nacht: eine Sternstunde
  if (!bless && before !== id) feat(player, "adventure/star_hour");
  return bless;
}
export const starsOf = player => book.of(player);

// ------------------------------------------------------------------------------------------- Die Sternkarte
const key = (name, ...args) => t(`gui.kingdomsatwar.star_chart.${name}`, ...args);
const nameOf = (own, index) => (own.found.includes(CONSTELLATIONS[index].id) ? t(`constellation.kingdomsatwar.${CONSTELLATIONS[index].id}`) : key("sky_unknown"));

/** „Heute Nacht am Himmel: Drache und ein unbekanntes Sternbild“ */
export function skyLine(player) {
  const own = book.of(player), up = tonight();
  if (!up.length) return key("sky_none");
  if (up.length === 1) return key("sky_one", nameOf(own, up[0]));
  return up.some(i => own.found.includes(CONSTELLATIONS[i].id)) ? key("sky_two", nameOf(own, up[0]), nameOf(own, up[1])) : key("sky_two_unknown");
}

export function openChart(player) {
  const own = book.of(player), up = tonight();
  const blessed = own.night === day() ? CONSTELLATIONS.find(c => c.id === own.blessing) : undefined;
  const best = c => key("best", (((12 + Math.round(c.hour / 15)) % 24) + 24) % 24), said = c => t("gui.kingdomsatwar.constellation.blessing", effectName(c.blessing));
  const count = key("count", own.found.length, NIGHTS), now = join("§e", skyLine(player));
  const tip = join("§7", blessed ? key("tonight", t(`constellation.kingdomsatwar.${blessed.id}`), effectName(blessed.blessing)) : key("hint"));
  // gezeichnet: der Nachthimmel aus Java, jedes Sternbild an seiner Stelle; was man über eines weiß, steht unter der Maus (ein Finger bekommt die Liste)
  if (drawn(player) && !onTouch(player)) {
    return list(player, {
      title: key("title"), page: "sky", body: lines(now, tip), middle: join(own.found.length === NIGHTS ? "§6" : "§7", count),
      entries: CONSTELLATIONS.map((c, index) => {
        const known = own.found.includes(c.id), high = up.includes(index);
        return {
          text: join(known && high && `§f${STAR} `, known ? tint(c.color) : "§7", known ? t(`constellation.kingdomsatwar.${c.id}`) : key("unknown"), "§r"), icon: known ? `textures/kaw/gui/himmel/${c.id}` : undefined, focus: high,
          info: lines(known && join("§b", said(c)), join("§7", best(c)), join(high ? "§6" : "§8", key(high ? "up" : "down")), !known && join("§7", key("find"))),
        };
      }),
    });
  }
  return list(player, {
    title: key("title"), body: lines(count, now, tip),
    entries: CONSTELLATIONS.map((c, index) => {
      const known = own.found.includes(c.id), star = up.includes(index) ? "§6* " : "", icon = `textures/kaw/gui/stars/${c.id}${known ? "" : "_dim"}`;
      return {
        text: join(star, known ? "§0" : "§8", known ? t(`constellation.kingdomsatwar.${c.id}`) : key("unknown")), info: known ? said(c) : best(c), icon,
        run: () => list(player, {
          title: known ? t(`constellation.kingdomsatwar.${c.id}`) : key("unknown"),
          body: lines(known ? said(c) : key("find"), best(c), key(up.includes(index) ? "up" : "down")),
          entries: [{ text: t("gui.back"), icon, run: () => openChart(player) }],
        }),
      };
    }),
  });
}
onUse(guard("Sternkarte", ({ itemStack, source }) => {
  if (itemStack.typeId !== "kingdomsatwar:star_chart") return;
  sound(source.dimension, "BOOK_PAGE_TURN", source.location, { volume: 1, pitch: 0.8 });
  soon(() => openChart(source));
}));
