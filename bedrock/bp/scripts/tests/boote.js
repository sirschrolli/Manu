// Keine Boote im Urmeer (gear/boats.js): Ein Boot läuft voll, wirft ab, sinkt und zerbricht; was in der Truhe lag, treibt oben und bleibt. (Die Oberwelt ist hier kurz das Urmeer.)
import { ItemStack } from "@minecraft/server";
import { renew } from "../boss/core/keep.js";
import { FILLING, SINKING } from "../gear/boats.js";
import { SEAS } from "../gear/sea.js";
import { probe } from "./lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG Boot: ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const HERE = "minecraft:overworld";

probe("Boote im Urmeer", async ({ ok, equal, player, dimension, at, wait }) => {
  const x = Math.floor(at.x) + 4, y = Math.floor(at.y), z = Math.floor(at.z) + 4;
  const fill = (a, b, what) => dimension.runCommand(`fill ${a.join(" ")} ${b.join(" ")} ${what}`);
  const items = () => dimension.getEntities({ type: "minecraft:item", location: { x: x + 4, y, z: z + 4 }, maxDistance: 14 });
  const { me, act } = await player({ at: { x: at.x - 6.5, y: at.y, z: at.z - 6.5 } });
  items().forEach(item => item.remove());
  // Ein Becken, acht tief: Der Spiegel liegt auf der Höhe der Platte
  fill([x, y - 9, z], [x + 8, y - 1, z + 8], "stone");
  fill([x + 1, y - 8, z + 1], [x + 7, y - 1, z + 7], "water");
  await wait(10);
  try {
    // Anderswo schwimmen sie wie immer
    const calm = dimension.spawnEntity("minecraft:boat", { x: x + 2.5, y, z: z + 2.5 });
    await wait(FILLING + SINKING + 20);
    ok(calm.isValid && calm.location.y > y - 1.2, `in der Oberwelt schwimmt es: ${calm.isValid && calm.location.y.toFixed(2)}`);
    calm.remove();
    SEAS.add(HERE);
    // Ein Truhenboot mit Ladung, er sitzt darin
    const boat = dimension.spawnEntity("minecraft:chest_boat", { x: x + 4.5, y, z: z + 4.5 }), bag = boat.getComponent("minecraft:inventory").container;
    bag.setItem(0, new ItemStack("minecraft:diamond", 5));
    bag.setItem(26, new ItemStack("kingdomsatwar:gold_coin", 12));
    me.teleport({ x: x + 4.5, y: y + 0.5, z: z + 4.5 });
    await wait(1);
    const sat = boat.getComponent("minecraft:rideable")?.addRider(me);
    const trace = [];
    let out, gone;
    for (let tick = 0; tick < 160 && gone === undefined; tick++) {
      if (!boat.isValid) {
        gone = tick;
        break;
      }
      if (out === undefined && tick > 2 && !me.hasComponent("minecraft:riding")) {
        out = tick;
        // (er schwimmt fort: Sonst höbe er alles auf, kaum dass es treibt)
        me.teleport({ x: at.x - 10.5, y: at.y, z: at.z - 10.5 });
      }
      if (tick % 10 === 0) trace.push([tick, Number(boat.location.y.toFixed(2)), boat.isInWater]);
      await wait(1);
    }
    say("saß darin", sat, "Höhe", trace, "abgeworfen", out, "zerbrochen", gone);
    ok(sat, "er sitzt nicht im Boot");
    ok(out >= FILLING - 6 && out <= FILLING + 8, `abgeworfen nach ${out} Ticks`);
    ok(gone > FILLING && gone <= FILLING + SINKING + 10, `zerbrochen nach ${gone} Ticks`);
    ok(trace.at(-1)[1] < trace[1][1] - 1.5, `es sinkt: ${trace[1][1]} -> ${trace.at(-1)[1]}`);
    await wait(40);
    const load = () => items().map(item => item.getComponent("minecraft:item").itemStack).map(s => `${s.typeId.split(":")[1]}×${s.amount}`).sort();
    equal(load(), ["chest×1", "diamond×5", "gold_coin×12", "stick×3"], "alles, was darin war");
    const heights = () => items().map(item => item.location.y), high = () => heights().every(h => h > y - 1 && h < y + 0.3);
    ok(high(), `es treibt oben: ${heights().map(h => h.toFixed(2))}`);
    // Es verschwindet nicht von selbst: Vor dem Vergehen wird es erneuert, so oft es sein muss
    for (let i = 1; i <= 8; i++) {
      renew(1e9 * i);
      await wait(2);
    }
    await wait(60);
    equal([load(), items().every(item => item.getDynamicProperty("kaw:keep") === 3)], [["chest×1", "diamond×5", "gold_coin×12", "stick×3"], true], "nach vierzig Minuten liegt noch alles da");
    ok(high(), `und treibt noch oben: ${heights().map(h => h.toFixed(2))}`);
    items().forEach(item => item.remove());
    await wait(10);
    equal(load(), [], "aufgehoben ist aufgehoben");
    // An Land zerbricht es nach drei Sekunden
    const dry = dimension.spawnEntity("minecraft:boat", { x: at.x - 8.5, y: at.y, z: at.z + 4.5 });
    let took = 0;
    while (dry.isValid && took < 120) {
      await wait(2);
      took += 2;
    }
    ok(took >= FILLING - 4 && took <= FILLING + 8, `an Land zerbricht es nach ${took} Ticks`);
    // Setzen: Anderswo entsteht ein Boot, hier bleibt es in der Hand. (Ein Probenspieler löst nur `itemUse` aus; entsteht auch anderswo keins, prüft das hier nichts)
    const hand = me.getComponent("minecraft:inventory").container, boats = () => dimension.getEntities({ type: "minecraft:boat", location: at, maxDistance: 24 });
    const launch = async () => {
      const seen = [];
      for (const way of [() => act("use", 0), () => act("useOnBlock", 0, { x: x + 4, y: y - 1, z: z + 2 }, "Up")]) {
        hand.setItem(0, new ItemStack("minecraft:oak_boat"));
        me.teleport({ x: x + 4.5, y, z: z + 0.5 }, { facingLocation: { x: x + 4.5, y: y - 1, z: z + 2.5 } });
        await wait(12);
        await way();
        await wait(4);
        seen.push(boats().length, hand.getItem(0)?.amount ?? 0);
        boats().forEach(entity => entity.remove());
      }
      return seen;
    };
    SEAS.delete(HERE);
    const elsewhere = await launch();
    SEAS.add(HERE);
    const there = await launch();
    say("gesetzt [Boote, noch in der Hand] in die Luft und auf das Wasser getippt: anderswo", elsewhere, "im Urmeer", there);
    ok(there[0] === 0 && there[1] === 1, `im Urmeer bleibt das Boot in der Hand: ${there}`);
  } finally {
    SEAS.delete(HERE);
    items().forEach(item => item.remove());
    dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 24 }).forEach(item => item.remove());
    fill([x, y - 9, z], [x + 8, y - 2, z + 8], "air");
    fill([x, y - 1, z], [x + 8, y - 1, z + 8], "stone");
  }
}, { seconds: 60 });
