// Die Sonnenfinsternis (wie Eclipse in der Java-Mod): Selten – an einem Neumondtag, im Schnitt jedem vierten, frühestens in der zweiten Woche –
// schiebt sich am Vormittag der Mond vor die Sonne. Am Morgen raunen es die Sterndeuter, von neun Uhr an wird die Sonne schmaler, und von halb elf
// bis halb zwölf ist sie ganz verdeckt: Eine Minute lang wird es mitten am Tag Nacht, und die Monster erwachen.
//
// Das Licht der Welt kann ein Addon nicht dämpfen. Darum steht die Uhr der Welt in dieser einen Minute wirklich auf Mitternacht (desselben Tages):
// Es ist dunkel, die Sterne kommen heraus, Untote brennen nicht. Danach geht sie genau dort weiter, wo sie ohne die Finsternis wäre; den Sprung
// verdeckt ein Lidschlag. `clock()` in clock.js kennt immer die wahre Zeit. Alles übersteht ein Neuladen mittendrin.
import { world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { sound } from "../core/fx.js";
import { t, tell } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { clock, day, eclipseDay, setAhead, sunDirection, time } from "./clock.js";
import { defineEvent, feat, fighters, memory, narrate, once, overworldPlayers, remember, running, tellAll, titleAll } from "./frame.js";
import { isMonster, summonAround } from "./monsters.js";
import { onSky, showSky } from "./sky.js";
import { noSleep } from "./sleep.js";
import { blink, fog, veil } from "./veil.js";

export const PARTIAL_START = 3200, TOTAL_START = 4400, TOTAL_END = 5600, PARTIAL_END = 6800;
const WARN = 600, CROWD = 8, HUNT = 10;
/** Auf diese Tageszeit springt die Uhr der Welt, wenn die Sonne verschwindet. */
const NIGHT = 17400;

/** day: herbeigerufen für diesen Tag; ahead: um so viel geht die Uhr der Welt gerade vor */
const own = () => memory("eclipse", { day: -1, ahead: 0, witnesses: [], kills: {} });
const due = d => d === own().day || eclipseDay(d);

/** Wie viel der Sonne verdeckt ist (0 bis 1). */
export function coverage(now = time()) {
  if (now < PARTIAL_START || now >= PARTIAL_END || !due(day())) return 0;
  if (now < TOTAL_START) return (now - PARTIAL_START) / (TOTAL_START - PARTIAL_START);
  if (now < TOTAL_END) return 1;
  return (PARTIAL_END - now) / (PARTIAL_END - TOTAL_END);
}
export const isEclipse = () => !!running("eclipse");
// (Die Uhr der Welt steht dann auf Mitternacht: Wer sie liest, um schlafen zu gehen – Soldaten im Feldlager –, bleibt trotzdem auf, wie in Java.)
answer("sleepless", () => isEclipse() || undefined);
/** Ruft für heute (ist der Vormittag vorbei, für morgen) eine Finsternis herbei oder schickt sie fort. */
export function callEclipse(wanted) {
  own().day = wanted ? day() + (time() < TOTAL_END ? 0 : 1) : -1;
  remember();
}

/** Stellt die Uhr der Welt vor oder wieder zurück. */
function shift(ticks) {
  const now = clock();
  own().ahead = ticks;
  remember();
  setAhead(ticks);
  world.setAbsoluteTime(now + ticks);
}
world.afterEvents.worldLoad.subscribe(guard("Finsternis", () => setAhead(own().ahead)));

/** Hat jemand die Uhr verstellt (Befehl, anderes Addon), während sie vorging? Dann gilt, was er gestellt hat. */
function disturbed() {
  const now = time();
  return now < TOTAL_START - 40 || now > TOTAL_END + 200 || day() !== running("eclipse").day;
}
/** Zwischen dem Ende und dem Lidschlag, hinter dem die Uhr zurückspringt. */
let returning = false;

defineEvent("eclipse", {
  due() {
    if (own().ahead && !running("eclipse")) {
      // vorbei – und mitten im Lidschlag wurde die Welt verlassen
      if (!returning) shift(0);
    } else if (own().ahead && disturbed()) {
      own().ahead = 0;
      setAhead(0);
      remember();
      return undefined;
    }
    const now = time();
    return now >= TOTAL_START && now < TOTAL_END && due(day()) ? { day: day() } : undefined;
  },
  start(data, { resumed }) {
    if (resumed) return void overworldPlayers().forEach(dress);
    Object.assign(own(), { witnesses: overworldPlayers().filter(p => p.getGameMode() !== "Spectator").map(p => p.id), kills: {} });
    remember();
    // die letzte Ecke der Sonne funkelt auf, dann fällt die Nacht
    for (const player of overworldPlayers()) {
      showSky(player, { image: "ring", dir: sunDirection(TOTAL_START), size: 14, alpha: 1, life: 1.6 });
      blink(player, { red: 0.01, green: 0.015, blue: 0.05 }, 0.9, 0.35, 1.6);
      sound(player.dimension, "BEACON_DEACTIVATE", player.location, { volume: 1.4, pitch: 0.5 });
      sound(player.dimension, "AMBIENT_CAVE", player.location, { volume: 1, pitch: 0.7 });
    }
    later(20, () => {
      if (!isEclipse() || own().ahead) return;
      shift(NIGHT - TOTAL_START);
      overworldPlayers().forEach(dress);
      titleAll(["§6§l", t("title.kingdomsatwar.eclipse")], ["§7", t("title.kingdomsatwar.eclipse.subtitle")], { fadeIn: 20, stay: 70, fadeOut: 30 });
      // (wie dunkel es ist, weiß die Welt erst ein paar Ticks nach dem Sprung der Uhr)
      later(20, () => {
        for (const player of isEclipse() ? fighters() : []) summonAround(player, { count: 3, near: 16, far: 32, crowd: CROWD, radius: 36, tries: 15, up: 20 });
      }, "Finsternis: Monster");
    }, "Finsternis");
    narrate(overworldPlayers(), "eclipse");
    return { players: [] };
  },
  second(data, seconds) {
    if (seconds % 5 || !own().ahead) return;
    for (const player of fighters()) summonAround(player, { count: 1, near: 16, far: 32, crowd: CROWD, radius: 36, tries: 5, up: 20 });
  },
  end() {
    if (own().ahead) {
      for (const player of overworldPlayers()) blink(player, { red: 1, green: 0.95, blue: 0.8 }, 0.25, 0.15, 1.4);
      returning = true;
      later(5, () => {
        returning = false;
        if (own().ahead) shift(0);
      }, "Finsternis: Rückkehr der Sonne");
    }
    for (const player of overworldPlayers()) {
      undress(player);
      tell(player, "§6", t("message.kingdomsatwar.eclipse.over"));
      sound(player.dimension, "BEACON_ACTIVATE", player.location, { volume: 1, pitch: 0.8 });
      if (own().witnesses.includes(player.id) && alive(player)) feat(player, "adventure/eclipse");
    }
    Object.assign(own(), { witnesses: [], kills: {}, day: own().day >= 0 && day() >= own().day ? -1 : own().day });
    remember();
  },
  join: dress,
  leave(player) {
    undress(player);
    // (auch die Dämmerung davor und danach: Käme er erst wieder, wenn alles vorbei ist, nähme sie ihm niemand mehr)
    veil(player, "eclipse");
    fog(player, "eclipse_dusk");
  },
});

function dress(player) {
  fog(player, "eclipse", "eclipse", 25);
}
function undress(player) {
  fog(player, "eclipse");
}

/** Vor und nach der Finsternis wird das Licht fahl: vier Stufen, erst wenn fast alles verdeckt ist, spürbar (vierte Potenz wie in Java). */
let pale = 0;
every(20, () => {
  const now = time(), d = day();
  if (now >= WARN && now < PARTIAL_START && due(d) && once("eclipse:warn", d)) tellAll("§6", t("message.kingdomsatwar.eclipse.warning"));
  if (now >= PARTIAL_START && now < TOTAL_START && due(d) && once("eclipse:begin", d)) tellAll("§7", t("message.kingdomsatwar.eclipse.begin"));
  const covered = coverage(now), dark = covered >= 1 || isEclipse() ? 0 : Math.round(covered ** 4 * 4);
  if (!dark && !pale) return;
  pale = dark;
  for (const player of overworldPlayers()) {
    veil(player, "eclipse", dark ? `dunkel${dark}` : undefined, 8);
    fog(player, "eclipse_dusk", dark >= 2 ? "eclipse_dusk" : undefined, 15);
  }
}, "Finsternis: Dämmerung");

// ------------------------------------------------------------------------------------------- Die Sonne
onSky("Finsternis", (player, tick) => {
  const covered = coverage();
  if (covered <= 0) return undefined;
  const now = time(), dir = sunDirection(now);
  if (dir.y < 0.05) return undefined;
  if (isEclipse()) {
    const pulse = 0.92 + 0.08 * Math.sin(tick * 0.04);
    return [
      { image: "halo", dir, size: 26, color: { red: 0.55, green: 0.65, blue: 1 }, alpha: 0.35 * pulse },
      { image: "corona", dir, size: 15, alpha: pulse },
      { image: "shade", dir, size: 5.4, color: { red: 0.01, green: 0.01, blue: 0.03 }, glow: false },
    ];
  }
  // der Mond zieht von Westen her über die Sonne und nach der Finsternis nach Osten davon
  const side = { x: Math.cos(Math.atan2(-dir.x, dir.y)), y: Math.sin(Math.atan2(-dir.x, dir.y)), z: 0 };
  const away = (now < TOTAL_START ? -1 : 1) * (1 - covered) * 0.17;
  const at = { x: dir.x + side.x * away, y: dir.y + side.y * away, z: 0 }, length = Math.hypot(at.x, at.y);
  return [{ image: "shade", dir: { x: at.x / length, y: at.y / length, z: 0 }, size: 5.4, color: { red: 0.05, green: 0.07, blue: 0.14 }, alpha: 0.55 + 0.4 * covered, glow: false }];
});

// ------------------------------------------------------------------------------------------- Die Jagd und der Schlaf
world.afterEvents.entityDie.subscribe(guard("Finsternis", ({ deadEntity, damageSource }) => {
  if (!isEclipse() || !deadEntity.isValid) return;
  if (deadEntity.typeId === "minecraft:player") {
    own().witnesses = own().witnesses.filter(id => id !== deadEntity.id);
    return remember();
  }
  const hunter = damageSource.damagingEntity;
  if (!hunter?.isValid || hunter.typeId !== "minecraft:player" || !isMonster(deadEntity)) return;
  const kills = own().kills;
  kills[hunter.id] = (kills[hunter.id] ?? 0) + 1;
  remember();
  if (kills[hunter.id] === HUNT) feat(hunter, "adventure/eclipse_hunter");
}));

noSleep(() => (coverage() > 0 ? ["§6", t("message.kingdomsatwar.eclipse.no_sleep")] : undefined));
