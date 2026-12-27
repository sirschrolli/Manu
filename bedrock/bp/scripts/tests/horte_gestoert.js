// Zu zweit in der Kampfwelt eines Horts, und es geht nicht glatt: Einer fällt und kommt wieder an den Hort, beide melden sich mitten im Kampf ab und kommen gleich zurück, beide bleiben
// so lange fort, dass der Kampf verloren ist. Immer ist es ein Kampf mit einem Boss – auch der nächste. (Die glatten Fälle prüft lib/zu_zweit.js: zugleich eintreten, siegen, verlieren,
// ein alter Boss im Speicher. Ein ganzer Neustart: lang/horte_neustart.js.)
import { world } from "@minecraft/server";
import { allBosses, arenaWorld, bossIn, endArena, fightAt, fightOf, fights, inArena, victories } from "../boss/core/index.js";
import { phaseOf, rouseLair, setPhase, watch } from "../boss/welten/lairs.js";
import { stage, steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";
import { away } from "./lib/wieder.js";

const OWN = "kingdomsatwar:", Y = 150;

async function trouble(t, name, boss, { x, z = -4400, at = [5, 0], dy = 0, face, story = false, posted = false, phase = 2 }) {
  const { ok, equal, player, dimension, wait } = t, ID = OWN + boss, spot = { x, y: Y + dy, z }, id = `${dimension.id}|${spot.x},${spot.y},${spot.z}`;
  if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return console.warn(`[KAW] PROBE ${name} gestört übersprungen: Die Bühnen fehlen im Paket`);
  const [{ me: one }, { me: two, act }] = [await player({ name: `${boss}_c` }), await player({ name: `${boss}_d` })], pair = [one, two];
  let bodies = pair.map(steel);
  const place = await stage(dimension, { x, y: Y, z, size: 36 });
  const core = () => dimension.getBlock(spot), own = () => allBosses().filter(b => b.id === ID), running = () => fights().filter(f => f.lair === id), life = me => me.getComponent("minecraft:health").currentValue;
  const step = me => me.teleport({ x: x + 0.5 + at[0], y: Y, z: z + 0.5 + at[1] }, { dimension }), edge = me => me.teleport({ x: x + 24.5, y: Y, z: z - 12 }, { dimension });
  const heal = () => bodies.forEach(body => body.heal());
  /** Sieht zu (mindestens drei Sekunden), bis `done` gilt: { most: so viele Kämpfe, bosses: so viele Bosse gab es dabei zugleich, done } */
  const look = async (ticks, done = () => false) => {
    let most = 0, bosses = 0;
    for (let k = 0; k < ticks && (k < 60 || !done()); k += 2) {
      await wait(2);
      most = Math.max(most, running().length);
      bosses = Math.max(bosses, own().length);
      if (k % 10 === 0) heal();
    }
    return { most, bosses, done: !!done() };
  };
  const both = () => pair.every(me => me.isValid && running().some(fight => inArena(me, fight) && fightOf(me) === fight)), stands = () => own().some(b => arenaWorld(b.dimension));
  const begin = async text => {
    if (phaseOf(core()) !== 0) setPhase(core(), 0);
    pair.forEach(step);
    if (story) for (const me of pair) rouseLair(core(), me);
    else watch(core()), watch(core());
    const seen = await look(900, () => both() && stands());
    await wait(40);
    return equal([seen.most, seen.bosses, seen.done, own().length], [1, 1, true, 1], `${name}, ${text} (Kämpfe, Bosse, beide drüben, Bosse danach)`);
  };
  try {
    pair.forEach(edge);
    dimension.runCommand(`setblock ${spot.x} ${spot.y} ${spot.z} ${OWN}${name}${face ? ` ["minecraft:cardinal_direction"="${face}"]` : ""}`);
    await wait(60);
    if (!await begin("beide treten zugleich ein")) return;

    // Einer fällt: Er ist daheim, drüben geht es weiter. Dann steht er wieder am Hort und folgt dem anderen
    const [first] = running(), [foe] = own();
    pair[1].kill();
    await wait(8);
    await act("respawn");
    let seen = await look(400, () => life(pair[1]) > 0 && pair[1].dimension.id === dimension.id);
    bodies = pair.map(steel);
    ok(seen.done, `${name}: Wer fällt, ist nicht daheim (${pair[1].dimension.id}, Leben ${life(pair[1])})`);
    equal([seen.most, seen.bosses, fightOf(pair[0]) === first], [1, 1, true], `${name}: Einer ist gefallen (Kämpfe, Bosse, der andere kämpft weiter)`);
    step(pair[1]);
    seen = await look(300, both);
    equal([seen.most, seen.bosses, seen.done, own()[0] === foe], [1, 1, true, true], `${name}: Er kommt wieder (Kämpfe, Bosse, beide drüben, derselbe Boss)`);

    // Beide melden sich ab und kommen gleich zurück: Der Kampf läuft noch
    pair[0] = await away(pair[0], async () => {
      pair[1] = await away(pair[1], () => wait(60));
    });
    bodies = pair.map(steel);
    seen = await look(200, () => both() && own().length === 1);
    equal([seen.most, seen.bosses, seen.done, running()[0] === first], [1, 1, true, true], `${name}: beide kurz fort (Kämpfe, Bosse, beide drüben, derselbe Kampf)`);

    // Beide bleiben lange fort: verloren. Danach sind sie daheim, der Hort ruht, und drüben steht keiner mehr
    pair[0] = await away(pair[0], async () => {
      pair[1] = await away(pair[1], async () => {
        for (const fight of running()) fight.empty = 1190;
        for (let i = 0; i < 80 && running().length; i++) await wait(5);
      });
    });
    bodies = pair.map(steel);
    seen = await look(300, () => pair.every(me => me.dimension.id === dimension.id) && !running().length);
    ok(seen.done, `${name}: nach dem verlorenen Kampf nicht daheim (${pair.map(me => me.dimension.id)}, Kämpfe ${running().length})`);
    pair.forEach(edge);
    await look(240);
    equal([own().length, running().length, phaseOf(core())], [posted ? 1 : 0, 0, 0], `${name}: beide lange fort (Bosse, Kämpfe, Zustand des Horts)`);

    // Der nächste Kampf: genau einer, und nach dem Sieg ist Ruhe
    if (!await begin("der nächste Kampf")) return;
    const last = bossIn(fightAt(id) ?? {}), won = victories(pair[0], ID);
    for (let k = 0; k < 80 && last && !last.fighting; k++) await wait(5), heal();
    last.data.keep = { ...(last.data.keep ?? {}), v2: 1, crashed: 1, finale: 1 };
    last.health.setCurrentValue(1);
    last.entity.applyDamage(1e4, { cause: "entityAttack", damagingEntity: pair[0] });
    await look(1200, () => !running().length);
    seen = await look(240);
    equal([seen.most, seen.bosses, phaseOf(core()), victories(pair[0], ID) - won], [0, 0, phase, 1], `${name}: zwölf Sekunden nach dem Sieg (Kämpfe, Bosse, Zustand, Siege)`);
  } finally {
    for (const fight of running()) await endArena(fight, false);
    pair.forEach(me => me.isValid && edge(me));
    await wait(20);
    for (const b of own()) b.leave();
    if (core()) core().setType("minecraft:air");
    place.clean();
  }
}

probe("gestoert_mystik", t => trouble(t, "stage_hat", "miss_mystik", { x: 3000, at: [6, 0] }), { seconds: 240 });
probe("gestoert_glut", t => trouble(t, "glut_anvil", "glutschmied", { x: 3300, at: [4, 0], face: "south", posted: true }), { seconds: 240 });
probe("gestoert_anni", t => trouble(t, "error_core", "anni_troll", { x: 3600, dy: 1, at: [6, 0] }), { seconds: 240 });
probe("gestoert_koenig", t => trouble(t, "throne_seal", "shattered_king", { x: 3900, dy: -4, at: [4, 14], story: true }), { seconds: 240 });
