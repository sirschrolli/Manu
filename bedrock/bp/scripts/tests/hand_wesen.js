// Das Fadenkreuz liegt auf einem Wesen – im Nahkampf also immer. Wem gilt der Klick? Wie in Java zuerst dem Wesen, und nur wenn es nichts damit anfängt, dem Gegenstand: dann genau einmal, ob das
// Spiel ihn selbst meldet oder schweigt. (Ein Probenspieler löst `playerInteractWithEntity` nicht aus. Darum sagt die Probe selbst, was das Spiel täte: `aims`, `passes`, `replies` in core/press.js.)
import { ItemStack, system, world } from "@minecraft/server";
import { answer, on } from "../core/bus.js";
import { addMana } from "../core/mana.js";
import { decides } from "../core/menu.js";
import { aims, passes, replies } from "../core/press.js";
import { castOf, reelIn } from "../fishing/cast.js";
import { allGear } from "../gear/use.js";
import { withSpells } from "../magic/staff.js";
import { stage } from "./lib/fight.js";
import { bag } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
/** Sofort, im selben Tick: Ein echter Klick wartet nicht. */
const now = (me, action, ...args) => system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: me.name, action, args }));
/** Ein Klick mit dem Fadenkreuz auf `target`. `game`: Das Spiel meldet den Gegenstand auch selbst; `taken`: Einer von uns nahm ihm den Klick ab; `answers`: Das Wesen tat von sich aus etwas */
function click(me, target, { game = false, taken = false, answers = false } = {}) {
  aims(me);
  if (!taken) passes(me, bag(me).getItem(0), target);
  if (answers) replies(me);
  if (!game) return;
  now(me, "use", 0);
  now(me, "stopUse");
}
/** Zählt, wie oft die Kunst einer Waffe losgeht. */
function counting(name) {
  const own = allGear().get(name), { use } = own, seen = { n: 0, stop: () => void (own.use = use) };
  own.use = ctx => {
    seen.n++;
    return use(ctx);
  };
  return seen;
}

let mute = false;
answer("no_use", ({ stack }) => (mute && stack.typeId === `${OWN}soul_chime`) || undefined);
let casts = 0;
on("spell_cast", () => void casts++);

probe("Hand: der Klick gilt dem Gegner", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  const cow = await s.dummy(2.2);
  for (const name of ["flame_whip", "tuning_fork", "soul_chime"]) {
    const seen = counting(name), rested = async ticks => {
      await wait(ticks);
      me.startItemCooldown(`kaw_${name}`, 0);
      await wait(8);
    }, steps = [];
    await s.hold(name);
    const step = async (how, ticks = 6) => {
      const before = seen.n;
      click(me, cow, how);
      await wait(ticks);
      steps.push(seen.n - before);
    };
    await step();                                    // das Spiel schweigt (früher geschah dann nichts)
    await rested(1);
    await step({ game: true });                      // es meldet ihn auch selbst: trotzdem einmal
    await rested(1);
    await step({ taken: true, game: true });         // der Soldat hat den Klick für sich genommen
    await rested(1);
    await step({ answers: true });                   // er sitzt auf
    await rested(10);
    await step({}, 5);                               // die Taste gehalten: einmal, nach einer Sekunde noch einmal
    for (let i = 0; i < 3; i++) {
      me.startItemCooldown(`kaw_${name}`, 0);
      await step({}, 5);
    }
    me.startItemCooldown(`kaw_${name}`, 0);
    await step({}, 5);
    seen.stop();
    equal(steps, [1, 1, 0, 0, 1, 0, 0, 0, 1], name);
    await rested(30);
  }
  // Aufgesessen: Der Klick galt dem Ross. Vom Sattel aus gilt er wieder der Waffe, selbst wenn das Fadenkreuz auf dem eigenen Ross liegt
  const steed = dimension.spawnEntity(`${OWN}warhorse`, s.spot(0, 3), { initialRotation: 0 }), whip = counting("flame_whip");
  steed.triggerEvent("kaw:saddle");
  steed.triggerEvent("kaw:free");
  await s.hold("flame_whip");
  await wait(12);
  click(me, steed);
  steed.getComponent("minecraft:rideable").addRider(me);
  await wait(12);
  const mounted = whip.n;
  click(me, steed);
  await wait(8);
  whip.stop();
  equal([mounted, whip.n], [0, 1], "aufgesessen, dann vom Sattel zugeschlagen");
  steed.getComponent("minecraft:rideable").ejectRider(me);
  steed.remove();
  await wait(12);

  // Ein Fluch macht die Glocken stumm – auch auf diesem Weg
  const seen = counting("soul_chime");
  mute = true;
  await s.hold("soul_chime");
  click(me, cow);
  await wait(6);
  mute = false;
  seen.stop();
  equal(seen.n, 0, "verboten bleibt verboten");
  await s.reset();
}, { seconds: 90 });

probe("Hand: Trank, Stab, Angel und Buch vor einem Wesen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  const cow = await s.dummy(2.2);
  // Wurftränke: einer fliegt, einer ist fort
  let flown = 0;
  const count = world.afterEvents.entitySpawn.subscribe(({ entity }) => void (entity.isValid && entity.typeId === `${OWN}thrown_potion` && flown++));
  const threw = async how => {
    await s.hold("splash_potion_ember_skin");
    flown = 0;
    click(me, cow, how);
    await wait(8);
    return [flown, bag(me).getItem(0)?.typeId ?? null];
  };
  equal([await threw(), await threw({ game: true }), await threw({ taken: true, game: true })], [[1, null], [1, null], [0, `${OWN}splash_potion_ember_skin`]], "Wurftrank: geworfen, einmal, nicht auf den eigenen Soldaten");
  world.afterEvents.entitySpawn.unsubscribe(count);
  await s.reset();

  // Der Stab: kurz angetippt ein Zauber, auch wenn das Spiel kein „Halten“ meldet; keiner, wenn der Klick dem Soldaten galt
  const beast = await s.dummy(2.2);
  bag(me).setItem(0, withSpells({ aether_bolt: 1 }));
  addMana(me, 1000);
  await wait(6);
  await s.face(beast);
  const cast = async how => {
    const before = casts;
    click(me, beast, how);
    await wait(12);
    const n = casts - before;
    await wait(60);
    me.startItemCooldown("kaw_aetherit_staff", 0);
    addMana(me, 1000);
    return n;
  };
  equal([await cast(), await cast({ game: true }), await cast({ taken: true, game: true })], [1, 1, 0], "Stab: ein Zauber, einer, keiner auf den eigenen Mann");
  await s.reset();

  // Die Angel: ausgeworfen, auch wenn ein Tier davorsteht
  const duck = await s.dummy(2.2);
  await s.hold("iron_fishing_rod");
  click(me, duck);
  await wait(5);
  ok(castOf(me), "die Angel fliegt");
  if (castOf(me)) reelIn(castOf(me), true);
  await wait(10);

  // Die Chronik öffnet sich einmal
  let shown = 0;
  const open = [];
  decides(me, () => (shown++, new Promise(done => void open.push(done))));
  await s.hold("chronicle");
  click(me, duck);
  await wait(6);
  equal(shown, 1, "die Chronik geht auf");
  for (const done of open.splice(0)) done(undefined);
  await wait(12);
  click(me, duck, { taken: true, game: true });
  await wait(6);
  equal(shown, 1, "aber nicht, wenn der Klick dem Händler galt");
  for (const done of open.splice(0)) done(undefined);
  await s.reset();
}, { seconds: 90 });

// Worauf sich core/press.js verlässt: Bricht einer ein Ereignis ab, sieht es der Letzte – oder er wird nicht mehr gefragt
probe("Hand: nach dem Abbruch", async ({ ok, player, wait }) => {
  const { me } = await player();
  bag(me).setItem(0, new ItemStack("minecraft:stick"));
  await wait(4);
  let first = 0, last;
  const listeners = [event => {
    first++;
    event.cancel = true;
  }, event => void (last = event.cancel)].map(fn => world.beforeEvents.itemUse.subscribe(event => event.source.id === me.id && fn(event)));
  now(me, "use", 0);
  now(me, "stopUse");
  await wait(4);
  for (const fn of listeners) world.beforeEvents.itemUse.unsubscribe(fn);
  console.warn(`[KAW] MESSUNG nach dem Abbruch: der Erste ${first}-mal, der Letzte ${last === undefined ? "nicht gefragt" : `sieht cancel=${last}`}`);
  ok(first === 1 && last !== false, `der Letzte: ${last}`);
});
