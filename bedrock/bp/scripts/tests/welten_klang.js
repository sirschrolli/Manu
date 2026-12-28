// Tore summen, Kerzen knistern, vor den Schleiern wirbelt es so dicht wie in Java (blocks/sparkle.js), und im Feenreich bleibt es auch nachts Abend (worlds/light.js).
import { BlockPermutation, Dimension, Player, system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { withLoaded } from "../world/load.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
/** Was gespielt und gezeigt wird: { player, id, volume, pitch } und { id, at } */
const heard = [], seen = [];
const { playSound } = Player.prototype;
Player.prototype.playSound = function (id, options) {
  heard.push({ player: this.id, id, ...options });
  return playSound.call(this, id, options);
};
for (const kind of [Dimension, Player]) {
  const before = kind.prototype.spawnParticle;
  kind.prototype.spawnParticle = function (id, at, map) {
    seen.push({ id, at: { ...at } });
    return before.call(this, id, at, map);
  };
}
/** Ein Schleier von drei mal drei Blöcken, zwei Blöcke vor dem Spieler */
function veil(dimension, at, id, states) {
  for (let a = -1; a <= 1; a++) for (let b = 0; b < 3; b++) dimension.setBlockPermutation({ x: at.x + a, y: at.y + b, z: at.z + 3 }, BlockPermutation.resolve(id, states));
}
const clear = (dimension, at) => dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y + 5} ${at.z + 6} air`);

/** Block -> [Zustände, Teilchen, so viele je Sekunde sollten es mindestens sein, Klang, so lange (s) horchen] */
const GATES = {
  fae_portal: [{ "kaw:axis": "x" }, /fae_spark$/, 20, "kaw.block.fae_portal.ambient", 24], void_rift: [{ "kaw:axis": "x" }, /reverse_portal$/, 20, "portal.portal", 20],
  abyss_rift: [{ "kaw:axis": "x" }, /(flame|smoke)$/, 20, "portal.portal", 20], tide_gate: [{ "kaw:axis": "x" }, /sea_glow$/, 9, "conduit.short", 26],
};
for (const [name, [states, dust, least, tone, seconds]] of Object.entries(GATES)) {
  probe(`Tor summt: ${name}`, async ({ ok, player, dimension, wait }) => {
    const { me } = await player({ mode: "Creative" }), at = { x: Math.floor(me.location.x), y: Math.floor(me.location.y), z: Math.floor(me.location.z) };
    clear(dimension, at);
    veil(dimension, at, OWN + name, states);
    await wait(45);
    seen.length = heard.length = 0;
    const from = system.currentTick;
    await wait(200);
    const sparks = seen.filter(p => dust.test(p.id)).length / (system.currentTick - from) * 20;
    ok(sparks >= least && sparks < 70, `${sparks.toFixed(1)} Funken je Sekunde (mindestens ${least})`);
    for (let i = 0; i < seconds * 2 && !heard.some(h => h.id === tone); i++) await wait(10);
    const first = heard.find(h => h.id === tone);
    ok(first, `summt: ${first ? `${first.id} mit ${first.volume?.toFixed(2)} bei ${first.pitch.toFixed(2)}` : `nichts von ${tone}; gehört: ${[...new Set(heard.map(h => h.id))].join(", ")}`}`);
    ok(!first || first.location, "der Klang kommt vom Tor");
    clear(dimension, at);
  }, { seconds: 90 });
}

probe("Kerzen knistern", async ({ ok, player, dimension, wait }) => {
  const { me } = await player({ mode: "Creative" }), at = { x: Math.floor(me.location.x), y: Math.floor(me.location.y), z: Math.floor(me.location.z) };
  clear(dimension, at);
  dimension.setBlockType({ x: at.x, y: at.y + 4, z: at.z }, "minecraft:stone");
  dimension.setBlockType({ x: at.x, y: at.y + 3, z: at.z }, `${OWN}chandelier`);
  dimension.setBlockType({ x: at.x, y: at.y + 1, z: at.z + 4 }, "minecraft:stone");
  dimension.setBlockPermutation({ x: at.x, y: at.y + 1, z: at.z + 3 }, BlockPermutation.resolve(`${OWN}torch_sconce`, { "minecraft:cardinal_direction": "north" }));
  await wait(45);
  seen.length = heard.length = 0;
  await wait(300);
  ok(heard.some(h => h.id === "ambient.candle"), `Kerzen: ${heard.filter(h => h.id === "ambient.candle").length} mal in fünfzehn Sekunden`);
  const flames = seen.filter(p => /:flame$/.test(p.id)), near = flames.filter(p => Math.abs(p.at.x - at.x - 0.5) < 0.05 && Math.abs(p.at.y - at.y - 1 - 11.3 / 16) < 0.05 && Math.abs(p.at.z - at.z - 3 - 8.4 / 16) < 0.05);
  ok(flames.length > 5 && near.length === flames.length, `die Fackel flackert an ihrer Spitze: ${near.length} von ${flames.length}, erste bei ${flames[0] ? Object.values(flames[0].at).map(v => v.toFixed(2)) : "–"} (Spieler ${Object.values(at)})`);
  clear(dimension, at);
}, { seconds: 60 });

probe("Im Feenreich bleibt es Abend", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ mode: "Creative" }), before = world.getTimeOfDay(), sight = () => me.getEffect("night_vision")?.duration;
  try {
    world.setTimeOfDay(18000);
    await wait(40);
    equal(sight(), undefined, "daheim bleibt die Nacht dunkel");
    await ask("travel", { player: me, to: `${OWN}fae_realm`, at: { x: 300, y: 90, z: 300 } });
    const { x, y, z } = me.location, at = { x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) };
    await withLoaded(me.dimension, { x0: at.x - 16, z0: at.z - 16, x1: at.x + 16, z1: at.z + 16 }, async () => {
      await wait(60);
      console.warn(`[KAW] Himmelslicht um Mitternacht im Feenreich: ${me.dimension.getSkyLightLevel(me.getHeadLocation())}`);
      ok(sight() > 200, `um Mitternacht hell: ${sight()}`);
      me.dimension.runCommand(`fill ${at.x - 6} ${at.y + 3} ${at.z - 6} ${at.x + 6} ${at.y + 3} ${at.z + 6} stone`);
      me.dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y + 3} ${at.z + 6} stone hollow`);
      await wait(80);
      console.warn(`[KAW] Himmelslicht im geschlossenen Haus: ${me.dimension.getSkyLightLevel(me.getHeadLocation())}`);
      equal(sight(), undefined, "im Haus ist es dunkel");
      me.dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y + 3} ${at.z + 6} air`);
      await wait(60);
      ok(sight() > 200, `draußen wieder hell: ${sight()}`);
      world.setTimeOfDay(6000);
      await wait(40);
      equal(sight(), undefined, "am Tag braucht es sie nicht");
    }, "probe");
    world.setTimeOfDay(18000);
    await wait(40);
    me.teleport({ x: 0.5, y: 121, z: 0.5 }, { dimension: world.getDimension("minecraft:overworld") });
    await wait(60);
    equal(sight(), undefined, "daheim ist es wieder Nacht");
  } finally {
    world.setTimeOfDay(before);
  }
}, { seconds: 180 });
