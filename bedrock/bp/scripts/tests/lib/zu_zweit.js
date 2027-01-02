// Zwei treten im selben Augenblick an einen Hort mit eigener Kampfwelt, und niemand sonst hält die Gegend geladen: ein Kampf, ein Boss, nach dem Sieg Ruhe, nach einer Niederlage genau
// ein neuer Kampf. (Anlass: der Erzmagier-Turm, siehe tests/turm_zwei.js)
import { world } from "@minecraft/server";
import { allBosses, arenaWorld, bossIn, endArena, fightAt, fightOf, fights, summonBoss, withArea } from "../../boss/core/index.js";
import { phaseOf, rouseLair, setPhase, watch } from "../../boss/welten/lairs.js";
import { stage, steel } from "./boss.js";

const OWN = "kingdomsatwar:", Y = 150;

/**
 * `at`: dorthin treten die beiden, vom Block aus; `dy`: Höhe des Blocks über dem Boden; `story`: Die Geschichte hält sonst davon ab, also wird er für beide
 * zugleich geweckt; `posted`: Der Boss wartet dort schon; `phase`: So steht der Hort nach dem Sieg; `last(boss)`: bringt ihn in seine letzte Gestalt.
 */
export async function pairAt(t, name, boss, { x, z = -2600, at = [5, 0], dy = 0, face, story = false, posted = false, phase = 2, last }) {
  const { ok, equal, player, dimension, wait } = t, ID = OWN + boss, spot = { x, y: Y + dy, z }, id = `${dimension.id}|${spot.x},${spot.y},${spot.z}`;
  if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return console.warn(`[KAW] PROBE ${name} zu zweit übersprungen: Die Bühnen fehlen im Paket`);
  const pair = [(await player({ name: `${boss}_a` })).me, (await player({ name: `${boss}_b` })).me], bodies = pair.map(steel);
  // am Rand: Sie halten die Gegend geladen, wecken aber noch niemanden
  const edge = () => pair.forEach((me, i) => me.teleport({ x: x + 24.5, y: Y, z: z - 14 + 2 * i }, { dimension }));
  edge();
  let place = await stage(dimension, { x, y: Y, z, size: 36 });
  const free = () => place.drop(), core = () => dimension.getBlock(spot), own = () => allBosses().filter(b => b.id === ID);
  const where = () => pair.map(me => `${me.dimension.id.split(":")[1]} ${Object.values(me.location).map(Math.floor)} (${Math.round(me.getComponent("minecraft:health").currentValue)})`).join(", ");
  const state = () => (core() ? phaseOf(core()) : `nicht geladen, sie stehen: ${where()}, Kämpfe ${fights().length}`);
  edge();
  bodies.forEach(body => body.heal());
  dimension.runCommand(`setblock ${spot.x} ${spot.y} ${spot.z} ${OWN}${name}${face ? ` ["minecraft:cardinal_direction"="${face}"]` : ""}`);
  await wait(40);
  free();                                                    // ab hier halten nur noch die beiden den Hort geladen
  await wait(20);
  /** Tritt ein und sieht zu, bis der Kampf steht und die Gegend daheim entladen ist: { most, bosses }: so viele Kämpfe und Bosse gab es zugleich */
  const enter = async () => {
    const block = core();
    pair.forEach((me, i) => me.teleport({ x: x + 0.5 + (i ? -at[0] : at[0]), y: Y, z: z + 0.5 + at[1] }));
    if (story) for (const me of pair) rouseLair(block, me);
    else watch(block), watch(block);
    let most = 0, bosses = 0, left, gone;
    for (let k = 0; k < 900; k++) {
      await wait(1);
      if (gone === undefined && pair.every(me => arenaWorld(me.dimension))) gone = k;
      most = Math.max(most, fights().filter(f => f.lair === id).length);
      bosses = Math.max(bosses, own().length);
      if (left === undefined && pair.every(me => arenaWorld(me.dimension)) && own().some(b => arenaWorld(b.dimension))) left = k;
      if (left !== undefined && k > left + 100) break;
    }
    // (hielte noch jemand die Gegend daheim geladen, prüfte dies alles nicht, was es soll – so war es am 27.12. unbemerkt einen Nachmittag lang)
    ok(!core(), `${name}: Die Gegend daheim ist nicht entladen`);
    console.warn(`[KAW] ${name} zu zweit: drüben nach ${gone} Ticks, der Boss steht nach ${left}`);
    return { most, bosses, there: pair.every(me => arenaWorld(me.dimension)) };
  };
  const over = async () => {
    for (let k = 0; k < 400 && fightAt(id); k++) {
      if (k % 5 === 0) bodies.forEach(body => body.heal());
      await wait(5);
    }
    await wait(20);
  };
  try {
    equal(own().length, posted ? 1 : 0, `${name}: vorher`);
    const first = await enter();
    equal([first.most, first.bosses, first.there], [1, 1, true], `${name}: Kämpfe, Bosse, beide drüben`);
    equal(new Set(pair.map(me => fightOf(me)?.id)).size, 1, `${name}: beide im selben Kampf`);
    // Sieg
    const foe = bossIn(fightAt(id) ?? {});
    if (ok(foe, `${name}: kein Boss`)) {
      for (let k = 0; k < 80 && !foe.fighting; k++) await wait(5);
      foe.data.keep = { ...(foe.data.keep ?? {}), v2: 1, crashed: 1, finale: 1 };
      last?.(foe);
      foe.health.setCurrentValue(1);
      foe.entity.applyDamage(1e4, { cause: "entityAttack", damagingEntity: pair[0] });
    }
    await over();
    ok(pair.every(me => me.dimension.id === dimension.id && !fightOf(me)), `${name}: nach dem Sieg nicht daheim (${pair.map(me => me.dimension.id)})`);
    let again = 0, back = 0;
    for (let k = 0; k < 60; k++) {
      await wait(4);
      again = Math.max(again, fights().filter(f => f.lair === id).length);
      back = Math.max(back, own().length);
    }
    equal([again, back, state()], [0, 0, phase], `${name}: zwölf Sekunden nach dem Sieg (Kämpfe, Bosse, Zustand)`);

    // Niederlage: Der Hort ruht, dann genügt ein neuer Schritt – und es ist wieder genau einer
    edge();
    await wait(40);
    if (!ok(core(), `${name}: ${state()}`)) return;
    setPhase(core(), 0);
    await wait(40);
    const second = await enter();
    equal([second.most, second.bosses, second.there], [1, 1, true], `${name}: der zweite Kampf`);
    // (verloren – aber nicht sofort: Wer als Probenspieler wenige Sekunden nach der Ankunft schon wieder fort muss, lädt danach um sich herum kein Land mehr)
    for (let k = 0; k < 12; k++) {
      await wait(25);
      bodies.forEach(body => body.heal());
    }
    const lost = fightAt(id), sphere = pair[0].dimension, { center } = lost;
    await endArena(lost, false);
    await wait(20);
    edge();
    await wait(280);
    equal([own().length, state()], [posted ? 1 : 0, 0], `${name}: nach einer Niederlage (Bosse, Zustand)`);
    // aus einer alten Fassung: Am Kampfplatz steht noch einer im Speicher
    await withArea(sphere, center, 24, async () => {
      summonBoss(ID, sphere, { x: center.x + 6.5, y: center.y + 1, z: center.z + 6.5 }, { lair: id, awaken: true });
      await wait(10);
    });
    await wait(120);
    equal(own().filter(b => arenaWorld(b.dimension)).length, 0, `${name}: der Kampfplatz ist entladen`);
    if (phaseOf(core()) !== 0) setPhase(core(), 0);
    const third = await enter();
    equal([third.most, third.bosses, third.there], [1, 1, true], `${name}: der dritte Kampf`);
    const open = fightAt(id);
    if (open) await endArena(open, false);
    await wait(20);
  } finally {
    edge();
    await wait(20);
    for (const b of own()) b.leave();
    place = await stage(dimension, { x, y: Y, z, size: 36, floor: undefined });
    if (core()) core().setType("minecraft:air");
    place.clean();
  }
}
