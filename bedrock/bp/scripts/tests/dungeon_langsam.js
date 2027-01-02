// Das Land eines Dungeons lässt auf sich warten (ein stockender Realm, oder andere Gebiete stehen davor in der Reihe): Wer kurz nach dem Ersten durch denselben Schlund geht, darf nicht
// im ungeladenen Nichts ankommen und daran sterben. Gibt der Erste auf, schafft es der Zweite allein; und wer zu lange im Dunkeln wartet, steht wieder vor dem Schlund.
import { system } from "@minecraft/server";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { sendHome, travel } from "../dungeon/passage.js";
import { entryOf } from "../dungeon/realm.js";
import { create, forget } from "../dungeon/record.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { beforeLoading, NotNow } from "../world/load.js";
import { until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

const LATE = 60;
/** Geht mit einem Spieler mit: Ticks bis zur Ankunft, Ticks ohne Boden am Eingang, wie tief er dabei fiel. */
function follow(me, dungeon) {
  const start = system.currentTick, entry = entryOf(dungeon, 0), own = { after: undefined, bare: 0, fell: 0 }, under = { x: Math.floor(entry.x), y: Math.floor(entry.y) - 1, z: Math.floor(entry.z) };
  const run = system.runInterval(() => {
    if (!me.isValid || !dungeon.contains(me)) return;
    own.after ??= system.currentTick - start;
    own.fell = Math.max(own.fell, entry.y - me.location.y);
    let block;
    try {
      block = dungeon.dimension.getBlock(under);
    } catch {
      // nicht geladen
    }
    if (!block || block.isAir) own.bare++;
  }, 1);
  return { own, stop: () => system.clearRun(run) };
}
const told = ({ after, bare, fell }) => `an nach ${after ?? "–"} Ticks, ${bare} ohne Boden, ${fell.toFixed(1)} tief gefallen`;

probe("Dungeon: langsames Land", async ({ ok, player, wait }) => {
  const { me: a } = await player({ name: "Erste" }), { me: b } = await player({ name: "Zweiter" }), both = [a, b], homes = both.map(me => ({ d: me.dimension.id, ...me.location, yaw: 0 })), over = a.dimension.id;
  const fresh = seed => create({ theme: DungeonTheme.CRYPT, seed, banes: [DungeonBane.CAT_EYES], stage: 0 });
  const back = async dungeon => {
    for (const me of both) if (me.isValid && dungeon.contains(me)) sendHome(me, dungeon);
    await until(() => both.every(me => me.dimension.id === over), 200);
    await wait(45);                                                    // (sonst gälten sie als eben hindurchgegangen)
  };
  try {
    beforeLoading(() => wait(LATE));
    for (const [seed, gap] of [[4101, 0], [4102, 10], [4103, 30], [4104, 55]]) {
      const dungeon = fresh(seed), watch = both.map(me => follow(me, dungeon));
      const first = travel(a, dungeon, homes[0]);
      await wait(gap);
      await Promise.all([first, travel(b, dungeon, homes[1])]);
      await wait(30);
      watch.forEach(({ stop }) => stop());
      const [one, two] = watch.map(({ own }) => own);
      console.warn(`[KAW] LANGSAMES LAND, ${gap} Ticks später: der Erste ${told(one)}; der Zweite ${told(two)}`);
      for (const [name, me, own] of [["Erste", a, one], ["Zweite", b, two]]) {
        ok(dungeon.contains(me) && !own.bare && own.fell < 1.5 && me.getComponent("minecraft:health").currentValue > 0, `${gap} Ticks: der ${name} ${told(own)}, ${dungeon.contains(me) ? "darin" : `in ${me.dimension.id}`}`);
      }
      await back(dungeon);
      forget(dungeon);
    }

    // Das Land des Ersten kommt gar nicht: Er bleibt, wo er ist, und der Zweite holt es sich selbst
    let calls = 0;
    beforeLoading(async () => {
      await wait(LATE);
      if (++calls === 1) throw new NotNow("Probe");
    });
    const lost = fresh(4105), watch = both.map(me => follow(me, lost)), first = travel(a, lost, homes[0]);
    await wait(10);
    await Promise.all([first, travel(b, lost, homes[1])]);
    await wait(30);
    watch.forEach(({ stop }) => stop());
    ok(!lost.contains(a) && a.dimension.id === over, `der Erste blieb nicht draußen: ${a.dimension.id}`);
    ok(lost.contains(b) && !watch[1].own.bare, `der Zweite kam nicht allein hinein: ${told(watch[1].own)}`);
    await back(lost);
    forget(lost);

    // Und wenn es ewig dauert: Nach einer Weile wird es wieder hell, und das späte Land reißt niemanden mehr mit
    let release;
    beforeLoading(() => new Promise(done => (release = done)));
    const slow = fresh(4106), start = system.currentTick;
    await travel(a, slow, homes[0], { patience: 50 });
    const waited = system.currentTick - start;
    ok(waited >= 50 && waited < 60 && a.dimension.id === over, `nach ${waited} Ticks in ${a.dimension.id}`);
    beforeLoading(undefined);
    release();
    await wait(100);
    ok(!slow.contains(a), "das späte Land riss ihn mit");
    await travel(a, slow, homes[0]);
    ok(slow.contains(a), "beim nächsten Versuch kommt er an");
    await back(slow);
    forget(slow);
  } finally {
    beforeLoading(undefined);
  }
}, { seconds: 170 });
