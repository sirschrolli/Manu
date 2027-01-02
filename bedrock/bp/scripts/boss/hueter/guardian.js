// Was die sechs Hüter gemeinsam haben (Steinhüter, Meerhexe, Seelenhirte, Sternenweberin, Stundenwächter, Kuno): Sie schlafen an ihrem Platz, bis jemand nah
// kommt, verlassen ihn nie weit, geraten bei halbem Leben in Zorn (eigener Ausbruch, eine Kunst mehr), haben Zornangriffe in ihrem Element und eine
// Himmelswacht. Bleiben sie zwanzig Sekunden allein, stehen sie wieder heil an ihrem Platz und schlafen.
//
//   guardian("sea_witch", { color, element, arena: 24, leash: 30, wakeAt: 10, rage: { ticks: 60, clip: "attack_11", text: "…", tick(boss, t) {} }, immune: ["poison"], … })
import { t } from "../../core/text.js";
import { attack, defineBoss, fx, give, over, phased, spin, toward } from "../core/index.js";
import { stance } from "./mini.js";
import { flat, footing, ill, play, rand } from "./tools.js";

/** Wie gern er etwas wählt: nah (unter `a` Blöcken), mittel (unter `b`), fern. */
export const by = (near, middle, far, a = 4.6, b = 11) => (boss, target, d) => (d < a ? near : d < b ? middle : far);
/** Läuft wie ein Wesen in Java mit diesem Tempo (`speed`: MOVEMENT_SPEED, `calm`/`wild`: Faktor vorher und im Zorn); Langsamkeit bremst ihn. */
export const pace = (calm, wild) => boss => {
  const v = boss.body.speed * (boss.phase > 1 ? wild : calm), slow = boss.entity.getEffect("slowness");
  return 2.16 * v * v * (slow ? Math.max(0.4, 0.85 - 0.15 * slow.amplifier) : 1);
};
/** Im Zorn schlagen sie härter zu: `plain` Schaden, danach `extra` mehr. */
export const fierce = (boss, plain, extra = 2) => plain + (boss.phase > 1 ? extra : 0);
/** Was nie an ihm haftet: Tränke, die ihn höben oder verbärgen (unsichtbar ist er nur, wenn er selbst es will: `vanish`). */
const SHED = ["levitation", "slow_falling", "jump_boost", "invisibility"];

/** Ein Ring läuft über den Boden, `speed` Blöcke je Tick von `r0` bis `r1`: Wer springt oder höher als `jump` steht, bleibt unversehrt.
 *  `band`: so weit vor und hinter der Linie trifft er (schmal: Je breiter, desto länger müsste man in der Luft bleiben; wer steht, dem entgeht er auch so nicht). */
export function ripple(boss, at, { r0 = 1, r1 = 12, speed = 0.6, damage, push = [0.5, 0.5], band = 0.6, jump = 0.9, color = boss.color, sprite, afflict, cause } = {}) {
  const ticks = Math.ceil((r1 - r0) / speed), once = new Set();
  fx.wave(boss.dimension, at, r0, r1, ticks, { color, sprite });
  boss.during(ticks + 1 + fx.DELAY, i => {
    const r = r0 + (i - fx.DELAY) * speed;                 // (er trifft, wenn man ihn bei sich sieht)
    if (r < r0) return;
    for (const e of boss.around(at, r + band, 3)) {
      if (Math.abs(flat(e.location, at) - r) > band || over(e, at.y, jump) || once.has(e.id)) continue;
      once.add(e.id);
      boss.hit([e], { damage, push, from: at, afflict, cause });
    }
  });
}

/** Eine Reihe von Ausbrüchen läuft über den Boden (Kristalle, Korallen): `count` Stücke, `step` Blöcke auseinander, alle `every` Ticks eines. */
export function row(boss, from, dir, { count = 10, step = 1.5, every = 2, first = 1.6, shape = "crystal", color = 0xffffff, size = 1, damage, up = 0.8, radius = 1.25, afflict, sound, sprite = "dust" }) {
  const once = new Set();
  boss.during(count * every, i => {
    if (i % every) return;
    const k = i / every, far = first + step * k;
    const at = footing(boss, { x: from.x + dir.x * far, y: from.y + 0.5, z: from.z + dir.z * far });
    if (!at) return;
    fx.stand(boss.dimension, shape, at, { width: 2 * size, height: (2 + Math.min(k, 5) * 0.12) * size, ticks: 24, color });
    if (k % 2 === 0) fx.burst(boss.dimension, sprite, { ...at, y: at.y + 0.3 }, { n: 8, radius: 0.4, speed: 3 });
    if (sound && k % 3 === 0) play(boss, typeof sound === "function" ? sound() : sound, at);      // (drei Reihen in derselben Stimmlage klängen wie ein einziger, viel zu lauter Schlag)
    boss.hit(boss.around(at, radius, 2.6), { damage, push: [0, up], from: at, once, afflict });
  });
}
/** Zeigt so eine Reihe vorher an. */
export const warnRow = (boss, from, dir, length, ticks, color = boss.color) =>
  fx.line(boss.dimension, "glow", { x: from.x + dir.x * 1.4, y: from.y + 0.15, z: from.z + dir.z * 1.4 }, { x: from.x + dir.x * length, y: from.y + 0.15, z: from.z + dir.z * length }, { n: length * 2.4, color, size: 0.2, spread: 0.5, ticks });

/** Meldung an alle, die dabei sind. */
export const tell = (boss, key, color = "§b") => boss.announce(color, t(`message.kingdomsatwar.${key}`));
/** Fächer von Richtungen um eine Mitte (Grad auseinander). */
export const fan = (dir, n, angle) => Array.from({ length: n }, (_, i) => spin(dir, (i - (n - 1) / 2) * angle * Math.PI / 180));

/** `arena`: So weit fort von seinem Platz (Blöcke), `low` darunter oder `high` darüber holt es ihn zurück, wie `keepInArena` … in Java. */
export function guardian(name, { key = name, arena, low = 12, high = 12, leash = arena + 8, wakeAt, wakeTall, rage, dust = { sprite: "smoke" }, onReset, onLoad, onSpawn, tick, awaken, death, floats, immune = [], sound = {}, ...more }) {
  const puff = (boss, asleep) => {
    fx.burst(boss.dimension, dust.sprite, boss.center, { n: 50, radius: boss.body.width * 0.6, speed: 3, size: 0.5, ticks: 22, color: dust.color, glow: dust.glow });
    if (!asleep) play(boss, sound.away);
  };
  const sleeps = (boss, on) => stance(boss, "dormant", on);
  /** Zurück an seinen Platz. `asleep`: Niemand ist mehr da, er legt sich schlafen – dazu gehört sein eigener Laut (`sound.sleep`), einmal. */
  const home = (boss, asleep) => {
    puff(boss, asleep);
    boss.place(boss.home, boss.data.keep?.yaw ?? boss.yaw);
    puff(boss, asleep);
    if (asleep) play(boss, sound.sleep);
  };
  return defineBoss(`kingdomsatwar:${name}`, {
    start: "sleep", name: `boss.kingdomsatwar.${key}`, title: `boss.kingdomsatwar.${key}.title`, bar: key, voice: `kingdomsatwar:entity.${name}`, floats,
    // (`wakeTall`: so hoch über ihm weckt man ihn noch – auf Emporen und auf der Orgel –, sonst zählt die Entfernung)
    wake: wakeTall ? { radius: Math.hypot(wakeAt, wakeTall), height: wakeTall, sight: false, allow: (boss, { location: l }) => flat(l, boss.pos) <= wakeAt && l.y > boss.pos.y - 6 }
      : { radius: wakeAt, height: wakeAt, sight: false }, reach: arena + 7, leash, tall: 24, patience: 400, phases: [0.5], pause: phased([22, 40], [12, 26]), turnRate: 10,
    power: () => 1, tempo: () => 1, even: true,
    transition: { ...rage, text: () => rage.text },
    slumber: { ticks: 30 },
    ...more,
    immune: false,
    goHome(boss) {
      home(boss, !!sound.sleep);
      boss.setState("slumber");
    },
    awaken: {
      ...awaken,
      start(boss) {
        boss.yaw = boss.head = boss.entity.getRotation().y;
        boss.data.keep = { ...boss.data.keep, yaw: boss.yaw };
        if (floats) boss.setMode("water");
        sleeps(boss, false);
        boss.gesture(awaken.clip ?? "attack_2");
        awaken.start?.(boss);
      },
      tick(boss, i) {
        const near = i > 14 && boss.foes.all().sort((a, b) => flat(a.location, boss.pos) - flat(b.location, boss.pos))[0];
        if (near) {
          boss.turnTo(near.location, 8);
          boss.lookAt(near);
        }
        awaken.tick?.(boss, i);
      },
    },
    onPhase(boss, phase) {
      stance(boss, "enraged");
      more.onPhase?.(boss, phase);
    },
    tick(boss) {
      // wer ihn von seinem Platz lockt, sieht ihn zerfallen – und dort wieder erstehen
      const up = boss.home && boss.pos.y - boss.home.y;
      if (boss.age % 10 === 0 && boss.fighting && !boss.attack?.away && boss.home && (flat(boss.pos, boss.home) > arena || up < -low || up > high)) {
        if (boss.attack) boss.endAttack();
        home(boss);
      }
      // Gift, Verdorren und Langsamkeit wirken auf ihn wie in Java – nur was in `immune` steht, nicht
      if (boss.age % 20 === 0) for (const { typeId } of boss.entity.getEffects()) {
        const effect = typeId.replace("minecraft:", "");
        if (immune.includes(effect) || SHED.includes(effect) && !(effect === "invisibility" && boss.data.veil > boss.age)) boss.entity.removeEffect(effect);
      }
      tick?.(boss);
    },
    comeBack: boss => home(boss),                                       // (ebenso, wenn er in einer Grube steckt, core/home.js)
    onSpawn(boss) {
      sleeps(boss, true);
      if (floats) boss.setMode("water");
      onSpawn?.(boss);
    },
    onReset(boss) {
      stance(boss, "enraged", false);
      sleeps(boss, true);
      if (floats) boss.setMode("water");
      if (boss.data.keep?.yaw !== undefined) boss.place(boss.home, boss.data.keep.yaw);
      onReset?.(boss);
    },
    onLoad(boss) {
      sleeps(boss, boss.state === "sleep");
      stance(boss, "enraged", boss.state !== "sleep" && boss.phase > 1);
      if (floats) boss.setMode("water");
      onLoad?.(boss);
    },
    death,
  });
}
export { attack, give, ill, rand, spin, toward };
