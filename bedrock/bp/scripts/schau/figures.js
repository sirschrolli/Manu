// Die großen Stationen des Rundgangs: ein Drache (stehend, fliegend, geritten), ein Boss, der seine Bewegungen vorführt, und drei Häuser. Alles ist nur
// zum Anschauen – der Boss ist eine Puppe, die niemanden angreift.
import { system } from "@minecraft/server";
import { hideBar, showBar, updateBar } from "../boss/core/bar.js";
import { forget } from "../companions/bond.js";
import { FOLLOW, SIT, maxTurn, stateOf } from "../companions/dragon/data.js";
import { bondWith, command, setStage } from "../companions/dragon/index.js";
import { land, roar, takeOff } from "../companions/dragon/mind.js";
import { mountUp } from "../companions/ride.js";
import { steer } from "../companions/wings.js";
import { clipTicks, play, pose } from "../core/body.js";
import { book } from "../core/store.js";
import { report } from "../core/time.js";
import { designs, plan, put, spot } from "../town/plans.js";
import { raise, work } from "../world/build.js";

// ------------------------------------------------------------------------------------------- Drache
const FIELD = [0, 96];
/** Ein ausgewachsener Feuerdrache, der dem Spieler gehört und sitzen bleibt. */
async function dragon(v, east, south, yaw) {
  await v.go(FIELD);
  const entity = v.spawn("kingdomsatwar:fire_dragon", v.at(east, south), { initialRotation: yaw }), state = stateOf(entity);
  state.fresh = false;
  setStage(state, 5);
  bondWith(state, v.player);
  command(state, SIT);
  v.finally(() => forget(v.player.id, entity.id));
  await v.wait(4);
  return { entity, state };
}

const standing = {
  name: "Drache, stehend", hint: "Geh einmal um ihn herum", after: "Alles gesehen? Dann der grüne Pfeil.",
  async enter(v) {
    const { state } = await dragon(v, 0, 14, 120);
    await v.wait(50);
    v.note = "er brüllt";
    roar(state);
    await v.wait(70);
    v.note = "Kopf, Flügel, Schwanz, Farben";
    v.rounds = 1;
  },
};

const flying = {
  name: "Drache, fliegend", hint: "Er kreist vor dir", after: "Genug gesehen? Dann der grüne Pfeil.",
  async enter(v) {
    const { entity, state } = await dragon(v, 8, 18, 90);
    v.note = "er hebt ab";
    takeOff(state);
    state.fresh = true;                        // ab hier lenkt ihn der Rundgang, nicht sein eigener Kopf
    v.flight = { entity, state, mind: {}, turn: 0 };
    v.finally(() => (state.fresh = false));
    await v.wait(120);
    v.note = "Flügelschlag, Gleiten, Kurven";
    await v.wait(60);
    roar(state);
    v.rounds = 1;
  },
  tick(v) {
    const own = v.flight;
    if (!own?.entity.isValid) return;
    own.turn += 0.03;
    const at = v.at(Math.cos(own.turn) * 15, 20 + Math.sin(own.turn) * 13, 8 + Math.sin(own.turn * 1.7) * 3);
    steer(own.entity, own.mind, at, 0.55, { turn: maxTurn(own.state) });
  },
};

const ridden = {
  name: "Drache, geritten", hint: "Du sitzt im Sattel", after: "Genug geflogen? Der grüne Pfeil bringt dich zurück.",
  async enter(v) {
    const { entity, state } = await dragon(v, 0, 8, 0);
    command(state, FOLLOW);
    mountUp(entity, v.player);
    v.finally(() => {
      entity.getComponent("minecraft:rideable")?.ejectRider(v.player);
      land(state);
      v.tour.turned = true;
    });
    v.note = "Springen: abheben und steigen";
    await v.wait(120);
    v.note = "Vorwärts: dorthin, wohin du schaust";
    await v.wait(120);
    v.note = "Ducken: sinken und landen";
    await v.wait(120);
    v.note = "flieg, so lange du magst";
    v.rounds = 1;
  },
};
export const DRAGON = [standing, flying, ridden];

// ------------------------------------------------------------------------------------------- Boss
const RING = [96, 0], BOSS = "minotaur";
/** Eine Figur mit Bossleiste, wie sie boss/core/bar.js erwartet – aber ohne Verstand und ohne Kampf. */
export function puppet(v, at, yaw = 180) {
  const entity = v.spawn(`kingdomsatwar:${BOSS}`, at, { initialRotation: yaw });
  const boss = { name: "Rundgang", bar: BOSS, entity, data: {}, members: new Set([v.player.id]), get valid() {
    return entity.isValid;
  } };
  pose(entity, "awake");
  showBar(boss);
  v.finally(() => boss.valid && hideBar(boss));
  return boss;
}
/** Was er vorführt: [Bewegung, wie sie heißt, geht er dabei?] */
const MOVES = [["roar", "Gebrüll"], ["attack", "Hieb mit der Labrys"], [undefined, "er geht", 0.16], ["whirl", "Labryswirbel", 0.08], ["stomp", "Hufschlag"], ["charge", "Stiersturm", 0.42], ["stun", "betäubt"],
  [undefined, "er geht zurück", 0.16]];

const boss = {
  name: "Asterion, der Minotaurus", hint: "Er zeigt dir seine Bewegungen", after: "Alles gesehen? Dann der grüne Pfeil.",
  async enter(v) {
    await v.go(RING);
    v.boss = puppet(v, v.at(-6, 11), 270);
    await v.wait(30);
    v.act = -1;
    v.until = 0;
  },
  tick(v) {
    const { boss: { entity } = {} } = v;
    if (v.act === undefined || !entity?.isValid) return;
    if (v.age >= v.until) {
      v.act++;
      if (v.act >= MOVES.length) [v.act, v.rounds] = [0, v.rounds + 1];
      const [clip, label] = MOVES[v.act];
      v.note = label;
      if (clip) play(entity, clip);
      v.until = v.age + (clip ? clipTicks(BOSS, clip) + 14 : 70);
      // Er wendet am Rand der Wiese, damit er vor dem Zuschauer bleibt
      const east = entity.location.x - v.at(0, 0).x;
      v.yaw = east > 4 ? 90 : east < -4 ? 270 : v.yaw ?? 270;
    }
    const speed = MOVES[v.act][2], now = entity.getRotation().y, turn = ((v.yaw - now + 540) % 360) - 180;
    entity.setRotation({ x: 0, y: now + Math.max(-9, Math.min(9, turn)) });
    if (!speed || Math.abs(turn) > 30) return;
    const a = v.yaw * Math.PI / 180, east = entity.location.x - v.at(0, 0).x;
    if (Math.abs(east) > 8 && Math.sign(east) === Math.sign(-Math.sin(a))) return;
    const { x, z } = entity.getVelocity();
    entity.applyImpulse({ x: -Math.sin(a) * speed - x, y: 0, z: Math.cos(a) * speed - z });
  },
};
export const BOSSES = [boss];

/** Die Bossleiste für sich: voll, angeschlagen, geschützt, in Rage. */
export const bossBar = {
  name: "Bossleiste", hint: "Oben: Name, Balken, Zeichen", after: "Gesehen? Dann der grüne Pfeil.",
  async enter(v) {
    await v.go([0, 0]);
    const own = puppet(v, v.at(0, 16)), life = own.entity.getComponent("minecraft:health"), full = life.effectiveMax;
    for (const [share, note, change] of [[1, "volle Kraft"], [0.7, "getroffen"], [0.55, "geschützt", { shielded: true }], [0.35, "in Rage", { shielded: false, fury: { enraged: true } }], [0.12, "fast besiegt"]]) {
      v.note = note;
      Object.assign(own, change);
      life.setCurrentValue(Math.max(1, full * share));
      updateBar(own);
      await v.wait(50);
    }
    v.rounds = 1;
  },
};

// ------------------------------------------------------------------------------------------- Häuser
const HOUSES = { x: -96, step: 64 };
/** Was die Schauwelt sich merkt: ihre Mitte (dort steht alles) und welche Häuser schon stehen. */
export const store = book("kaw:schau", () => ({ base: null, built: [] }));
/** Ein Haus der Siedlung, Block für Block nach seinem Bauplan. */
function townhouse(type, dimension, at) {
  const d = designs(type)[0], found = plan(type, d), b = { type, d, at: [at.x, at.y, at.z], r: 0 };
  return work((function* () {
    for (let i = 0; i < found.n; i++) {
      put(dimension, spot(b, [found.x[i], found.y[i], found.z[i]]), found.piece(i), 0);
      if (i % 40 === 0) yield;
    }
  })(), "Haus");
}
/** Eine Runde mit der Kamera um das Haus, dann darf man hinein. `size`: halbe Breite, `high`: Höhe der Mitte, `front`: wo die Tür ist (−1 Norden, 1 Süden). */
function house(name, n, size, high, front, build) {
  return {
    name, hint: "Die Kamera fliegt einmal herum, dann geh hinein", after: "Alles gesehen? Dann der grüne Pfeil.",
    async enter(v) {
      const south = (n - 1) * HOUSES.step;
      v.house = true;
      await v.go([HOUSES.x, south], { south: front * (size + 7), yaw: front < 0 ? 0 : 180 });
      const at = v.at(0, 0), middle = { x: at.x, y: at.y + high, z: at.z };
      if (!store.data.built.includes(name)) {
        v.note = "es wird gebaut …";
        try {
          await build(v.dimension, { x: Math.floor(at.x), y: at.y, z: Math.floor(at.z) });
          store.data.built.push(name);
          store.touch();
        } catch (error) {
          report(name, error);
        }
        await v.wait(10);
      }
      v.note = "einmal rundherum";
      const start = system.currentTick, turn = 220;
      for (;;) {
        const share = (system.currentTick - start) / turn, a = front * Math.PI / 2 + share * Math.PI * 2;
        if (share > 1) break;
        v.player.camera.setCamera("minecraft:free", {
          location: { x: middle.x + Math.cos(a) * (size + 9), y: middle.y + 5, z: middle.z + Math.sin(a) * (size + 9) }, facingLocation: middle, easeOptions: { easeTime: 0.5, easeType: "Linear" },
        });
        await v.wait(10);
      }
      v.camera();
      v.note = "geh hinein";
      v.rounds = 1;
    },
  };
}
export const HOME = [
  house("Bürgerhaus der Siedlung", 0, 9, 5, -1, (dimension, at) => townhouse("house", dimension, at)),
  house("Jagdhütte", 1, 15, 6, 1, (dimension, at) => raise("hunting_lodge", { dimension, ...at })),
  house("Lebkuchenhaus", 2, 15, 6, 1, (dimension, at) => raise("gingerbread_house", { dimension, ...at })),
];
