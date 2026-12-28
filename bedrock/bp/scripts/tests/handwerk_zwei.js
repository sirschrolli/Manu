// Handwerk, wenn es nicht glatt geht: zwei Leute mit offenem Fenster vor demselben Braukessel, wer im selben Augenblick auf der Schnellleiste weiterspringt oder die Angel mitten im
// Drill weglegt, wer eine volle Räucherkammer abbaut. Nichts darf verschwinden, nichts doppelt da sein.
import { ItemStack, world } from "@minecraft/server";
import { answers, probe } from "./lib/probe.js";
import { read, write } from "../core/store.js";
import { camp, packUp } from "../craft/campfire.js";
import { pickRecipe, recipeCard } from "../craft/kitchen.js";
import { memory } from "../craft/station.js";
import { click, playing, session } from "../craft/play.js";
import { castOf, next, useRod } from "../fishing/cast.js";
import { contestDay, contests, endNow, holdNow } from "../fishing/contest.js";
import { find } from "../fishing/kinds.js";

const MOD = "kingdomsatwar:";
const bagOf = player => player.getComponent("minecraft:inventory").container;
const count = (player, id) => Array.from({ length: bagOf(player).size }, (_, i) => bagOf(player).getItem(i)).reduce((n, stack) => n + (stack?.typeId === id ? stack.amount : 0), 0);
const lying = (dimension, at, id, r = 6) => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: r }).map(e => e.getComponent("minecraft:item").itemStack).reduce((n, stack) => n + (stack.typeId === id ? stack.amount : 0), 0);

probe("handwerk_kessel", async ({ equal, player, dimension, at, wait }) => {
  const pair = [await player(), await player({ at: { x: at.x + 4.5, y: at.y, z: at.z + 0.5 } })];
  const place = { x: at.x + 2, y: at.y, z: at.z }, brew = dimension.getBlock({ ...place, y: at.y + 1 });
  dimension.getBlock(place).setType("minecraft:campfire");
  brew.setType(`${MOD}brew_kettle`);
  await wait(25);
  const ale = { [`${MOD}barley`]: 4, [`${MOD}hops`]: 1 };
  const stock = () => pair.forEach(({ me }) => {
    for (let i = 0; i < 8; i++) bagOf(me).setItem(i);
    bagOf(me).setItem(2, new ItemStack(`${MOD}barley`, 4));
    bagOf(me).setItem(3, new ItemStack(`${MOD}hops`, 1));
    me.selectedSlotIndex = 7;
  });
  const has = ({ me }) => [count(me, `${MOD}barley`), count(me, `${MOD}hops`)];
  const fill = () => {
    memory(brew).set("kettle", undefined);
    brew.setPermutation(brew.permutation.withState("kaw:level", 3).withState("kaw:liquid", "water"));
  };
  /** Beide tippen den Kessel an und haben das Fenster offen; gibt zurück, womit jeder dann wählt. */
  const open = async () => {
    const choose = [];
    for (const { me, act } of pair) {
      answers(me, [new Promise(done => choose.push(done))]);
      await act("lookAt", brew.center());
      await act("interactBlock", brew.location, "North");
      await wait(4);
    }
    return choose;
  };
  // Beide wollen Bier brauen: Der Erste tut es, dem Zweiten bleibt alles
  stock();
  fill();
  let [first, second] = await open();
  first("brew_must_ale");
  await wait(2);
  second("brew_must_ale");
  await wait(2);
  equal([memory(brew).get("kettle")?.ing, has(pair[0]), has(pair[1])], [ale, [0, 0], [4, 1]], "zwei brauen im selben Kessel");
  // Der Erste gießt aus, während der Zweite noch wählt: Im Trockenen braut niemand, und der Kessel nimmt danach wieder Wasser an
  stock();
  fill();
  [first, second] = await open();
  first("pour_out");
  await wait(2);
  second("brew_must_ale");
  await wait(2);
  equal([has(pair[1]), brew.permutation.getState("kaw:level")], [[4, 1], 0], "ausgegossen, während der andere noch wählt");
  bagOf(pair[0].me).setItem(0, new ItemStack("minecraft:water_bucket"));
  pair[0].me.selectedSlotIndex = 0;
  await pair[0].act("interactBlock", brew.location, "North");
  await wait(4);
  equal([brew.permutation.getState("kaw:level"), bagOf(pair[0].me).getItem(0)?.typeId], [3, "minecraft:bucket"], "danach geht wieder Wasser hinein");
  // Im Kreativmodus muss nichts davon da sein: Alle Rezepte stehen offen, also braut auch jedes
  fill();
  const { me: maker, act: makes } = await player({ mode: "Creative", at: { x: at.x + 2.5, y: at.y, z: at.z - 2.5 } });
  answers(maker, ["brew_must_ale"]);
  await makes("lookAt", brew.center());
  await makes("interactBlock", brew.location, "North");
  await wait(6);
  equal(memory(brew).get("kettle")?.ing ?? {}, ale, "im Kreativmodus mit leeren Taschen");
});

probe("handwerk_hand", async ({ equal, player, dimension, at, wait }) => {
  // Antippen und im selben Augenblick das Schwert in die Hand (am Mausrad gedreht, beides kam im selben Tick an): Verbraucht wird nie, was er dann hält
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 1.5 } }), bag = bagOf(me), slab = `${MOD}medieval_stone_slab`, spot = { x: at.x, y: at.y, z: at.z }, SWORD = "minecraft:diamond_sword";
  const both = async (name, what) => {
    bag.setItem(0, what);
    bag.setItem(1, new ItemStack(SWORD));
    me.selectedSlotIndex = 0;
    await wait(8);
    let turns = 0;
    const turn = ({ player: who, source }) => void ((who ?? source).id === me.id && !turns++ && Promise.resolve().then(() => (me.selectedSlotIndex = 1)));
    const signals = [world.beforeEvents.playerInteractWithBlock, world.beforeEvents.itemUse];
    for (const signal of signals) signal.subscribe(turn);
    await (["Karte", "Trank"].includes(name) ? act("use", 0) : act("useOnBlock", 0, name === "Eimer" ? { ...spot, x: spot.x + 2, y: at.y - 1 } : spot, "Up"));
    await wait(8);
    for (const signal of signals) signal.unsubscribe(turn);
    return [name, turns > 0, me.selectedSlotIndex, bag.getItem(1)?.typeId];
  };
  bag.setItem(0, new ItemStack(slab, 5));
  me.selectedSlotIndex = 0;
  await act("useOnBlock", 0, { ...spot, y: at.y - 1 }, "Up");
  await wait(10);
  const found = [await both("Stufe", new ItemStack(slab, 4)), await both("Karte", recipeCard(pickRecipe("overworld"))), await both("Eimer", new ItemStack(`${MOD}glow_jellyfish_bucket`))];
  for (const e of dimension.getEntities({ type: `${MOD}glow_jellyfish` })) e.remove();
  equal(found, ["Stufe", "Karte", "Eimer"].map(name => [name, true, 1, SWORD]), "Schwert nach dem Umgreifen");
  // Ein Wurftrank: Wer schon weitergesprungen ist, wirft nicht – sonst flöge einer, den niemand bezahlt
  let thrown = 0;
  const flies = world.afterEvents.entitySpawn.subscribe(({ entity }) => void (entity.isValid && entity.typeId === `${MOD}thrown_potion` && thrown++));
  const tossed = await both("Trank", new ItemStack(`${MOD}lingering_potion_star_stride`));
  world.afterEvents.entitySpawn.unsubscribe(flies);
  equal([...tossed, thrown, bag.getItem(0) ? 1 : 0], ["Trank", true, 1, SWORD, 0, 1], "Wurftrank nach dem Umgreifen: Würfe, noch da");
  // Das Totem hält den Tod auf, während er schon nach dem Schwert greift
  bag.setItem(0, new ItemStack(`${MOD}totem_ember`));
  bag.setItem(1, new ItemStack(SWORD));
  me.selectedSlotIndex = 0;
  await wait(4);
  me.applyDamage(200, { cause: "fall" });
  me.selectedSlotIndex = 1;
  await wait(6);
  equal([me.getComponent("minecraft:health").currentValue > 0, bag.getItem(0)?.typeId ?? "", bag.getItem(1)?.typeId ?? ""], [true, "", SWORD], "lebt noch, Totem verbraucht, Schwert da");
});

probe("handwerk_drill", async ({ ok, equal, player, dimension, wait }) => {
  dimension.runCommand("fill 3 117 -5 13 119 5 stone");
  dimension.runCommand("fill 4 118 -4 12 119 4 water");
  dimension.runCommand("fill 3 116 -5 13 116 5 stone");
  const { me, act } = await player(), bag = bagOf(me);
  bag.setItem(0, new ItemStack(`${MOD}iron_fishing_rod`));
  me.selectedSlotIndex = 0;
  await wait(5);
  await act("lookAt", { x: 7, y: 120.4, z: 0.5 });
  useRod(me);
  for (let i = 0; i < 40 && castOf(me)?.state === "fly"; i++) await wait(2);
  if (!ok(castOf(me)?.state === "wait", `der Schwimmer treibt nicht: ${castOf(me)?.state}`)) return;
  castOf(me).left = 2;
  for (let i = 0; i < 60 && castOf(me)?.state !== "bite"; i++) await wait(2);
  next.species = find("river_perch");
  useRod(me);
  await wait(3);
  ok(playing(me), "der Drill läuft nicht");
  await wait(16);                                                      // („Biss!“ steht eine halbe Sekunde da, so lange ruht alles)
  // Ein einzelner Mausklick ist ein Schubs, mehr nicht: Bis 1.0.11 galt er sieben Ticks lang als gehalten und warf die Zone durch die ganze Säule
  const { fight } = session(me).game;
  let high = 0;
  const rise = async clicks => {
    high = 0;
    // (mit `click`: Schlägt ein Probenspieler zu, während sein Arm noch schwingt, meldet er nichts – von sechs Hieben kamen zwei an)
    for (let i = 0; i < clicks; i++) click(me), await tick(4);
    for (let i = 0; i < 16; i++) high = Math.max(high, fight.zone), await tick(1);
    return high;
  };
  // (der Fisch soll solange an der Leine bleiben)
  const tick = async n => {
    for (let i = 0; i < n; i++) fight.progress = 0.5, high = Math.max(high, fight.zone), await wait(1);
  };
  const rest = async () => {
    for (let i = 0; i < 80 && fight.zone > 0; i++) await tick(1);
  };
  await rest();
  const one = await rise(1);
  await rest();
  const many = await rise(6);
  console.warn(`[KAW] DRILL ein Klick ${one.toFixed(3)}, sechs Klicks ${many.toFixed(3)}, Feld ${fight.size.toFixed(3)}`);
  ok(one > 0.005 && one < fight.size * 0.4, `ein Klick hebt die Zone um ${one.toFixed(3)}, sie selbst ist ${fight.size.toFixed(3)} hoch`);
  ok(many > one * 3, `eine Reihe von Klicks hebt sie weit (${many.toFixed(3)})`);
  me.selectedSlotIndex = 1;                                             // am Mausrad gedreht …
  await wait(3);
  me.selectedSlotIndex = 0;                                             // … und gleich zurück
  await wait(3);
  equal([castOf(me) ?? null, playing(me)], [null, false], "Haken und Drill, nachdem die Angel aus der Hand war");
  useRod(me);
  await wait(2);
  equal(castOf(me)?.state, "fly", "er kann sofort neu auswerfen");
});

probe("handwerk_inhalt", async ({ equal, player, dimension, at, wait }) => {
  // Räucherkammer und Gärfass abgebaut oder gesprengt: Der Inhalt liegt da, einmal
  const { me, act } = await player(), found = [], z = at.z + 2;
  bagOf(me).setItem(0, new ItemStack("minecraft:diamond_axe"));
  me.selectedSlotIndex = 0;
  for (const name of ["smokehouse", "fermenting_barrel"]) for (const way of ["abgebaut", "gesprengt"]) {
    const spot = { x: at.x, y: at.y, z }, block = dimension.getBlock(spot);
    block.setType(MOD + name);
    await wait(5);
    block.getComponent("minecraft:inventory").container.setItem(4, new ItemStack("minecraft:diamond", 5));
    if (way === "abgebaut") {
      await act("lookAt", block.center());
      await act("breakBlock", spot, "North");
      for (let i = 0; i < 60 && dimension.getBlock(spot)?.typeId === MOD + name; i++) await wait(5);
      await act("stopBreak");
    } else {
      me.addEffect("resistance", 60, { amplifier: 9, showParticles: false });
      dimension.createExplosion({ x: spot.x + 0.5, y: spot.y + 1.5, z: spot.z + 0.5 }, 3, { breaksBlocks: true });
    }
    await wait(6);
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    found.push([name, way, dimension.getBlock(spot)?.typeId, lying(dimension, spot, "minecraft:diamond", 12) + count(me, "minecraft:diamond")]);
    for (const e of dimension.getEntities({ type: "minecraft:item" })) e.remove();
    for (let i = 0; i < 36; i++) if (bagOf(me).getItem(i)?.typeId === "minecraft:diamond") bagOf(me).setItem(i);
    dimension.runCommand(`fill ${at.x - 6} ${at.y - 1} ${at.z - 6} ${at.x + 6} ${at.y - 1} ${at.z + 6} stone`);
  }
  equal(found, ["smokehouse", "fermenting_barrel"].flatMap(name => ["abgebaut", "gesprengt"].map(way => [name, way, "minecraft:air", 5])), "Inhalt");
}, { seconds: 90 });

probe("handwerk_lager", async ({ equal, dimension, at, wait }) => {
  // Reicht das Lager des Wanderers über die Grenze des geladenen Landes, packt er erst zusammen, wenn alles da ist – sonst blieben Feuer und Stämme für immer stehen
  const fire = { x: at.x + 6, y: at.y, z: at.z + 6 }, wanderer = camp(dimension, fire, 6000), own = read(wanderer, "kaw:camp"), stands = () => dimension.getBlock(fire).typeId;
  await wait(2);
  write(wanderer, "kaw:camp", { ...own, placed: [...own.placed, [at.x + 900, 100, at.z, "minecraft:campfire"]] });
  packUp(wanderer);
  const waits = [wanderer.isValid, stands()];
  if (wanderer.isValid) {
    write(wanderer, "kaw:camp", own);
    packUp(wanderer);
  }
  equal([...waits, wanderer.isValid, stands()], [true, "minecraft:campfire", false, "minecraft:air"], "zusammengepackt");
});

probe("handwerk_wettbewerb", async ({ ok, equal, player, wait }) => {
  // Ein Wettbewerb, den ein Spielleiter eröffnet hat, zählt auch nach einem Neustart weiter: Es steht im Buch der Welt, nicht nur im Kopf
  const { me } = await player(), time = world.getTimeOfDay();
  world.setTimeOfDay(2000);
  await wait(2);
  const day = world.getDay();                                           // (erst jetzt: War es schon später, ist es der nächste)
  ok(holdNow(me), "nicht eröffnet");
  await wait(60);
  equal([read(world, "kaw:contest", {}).held, contestDay(day)], [day, true], "der Tag steht im Buch");
  endNow();
  equal([contests().length, contestDay(day) && day % 8 !== 6], [0, false], "beendet");
  world.setTimeOfDay(time);
});
