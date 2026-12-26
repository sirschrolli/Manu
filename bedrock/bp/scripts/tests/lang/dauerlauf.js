// Dauerlauf: Vier Spieler leben zwanzig Minuten lang in der Welt – sie wandern ins Unbekannte, kämpfen, benutzen, was sie finden, reisen in die anderen Welten,
// sterben, melden sich ab und kommen wieder; Tag, Nacht und Wetter laufen dazu. Geprüft wird das Protokoll (keine Fehlerzeile), dass der Server im Takt
// bleibt und dass nichts immer mehr wird. DAUER=… (Minuten) steht in der Umgebung des Laufs nicht zur Verfügung, darum hier fest.
import { EntityTypes, ItemStack, ItemTypes, system, world } from "@minecraft/server";
import { bring } from "../../admin/landing.js";
import { trail } from "../../core/time.js";
import { monkey } from "../lib/affe.js";
import { probe } from "../lib/probe.js";
import { record } from "../lib/spur.js";

const MINUTES = 18, WORLDS = ["overworld", "nether", "the_end", "kingdomsatwar:shadow_world", "kingdomsatwar:the_void", "kingdomsatwar:fae_realm", "kingdomsatwar:the_abyss", "kingdomsatwar:urmeer"];
const pick = list => list[Math.floor(Math.random() * list.length)], near = (at, r) => ({ x: at.x + (Math.random() - 0.5) * 2 * r, y: at.y, z: at.z + (Math.random() - 0.5) * 2 * r });
const LIFELESS = /item|xp_orb|arrow|player|painting|falling|boat|minecart|leash|tripod|npc|agent|wither$|ender_dragon|elder_guardian/;

/** Welche Knöpfe schon einmal gedrückt wurden (alle Spieler zusammen). */
const known = new Map();
async function live(context, name, until) {
  const { player, wait } = context;
  const items = ItemTypes.getAll().map(t => t.id).filter(id => id.startsWith("kingdomsatwar:") && !/_spawn_egg$/.test(id)), kinds = EntityTypes.getAll().map(t => t.id).filter(id => !LIFELESS.test(id));
  let { me, act } = await player({ name, at: { x: context.at.x + 0.5, y: context.at.y, z: context.at.z + 0.5 } });
  let done = 0, doing = "", paws = monkey(me, known, { deep: 6 });          // Fenster, die dabei aufgehen, beantwortet der Affe
  const again = () => (paws = monkey(me, known, { deep: 6 }));
  const say = what => console.warn(`[KAW] DAUER ${name}: ${(doing = what)}`);
  const here = () => me.dimension.getEntities({ location: me.location, maxDistance: 9, excludeTypes: ["minecraft:player", "minecraft:item", "minecraft:xp_orb"] }).filter(e => !LIFELESS.test(e.typeId));
  const deeds = {
    async wandern() {
      await act("goto", near(me.location, 24), 1);
      await wait(160);
      await act("jump");
    },
    async kaempfen() {
      const kind = pick(kinds);
      say(`kämpft mit ${kind}`);
      const foe = me.dimension.spawnEntity(kind, near(me.location, 4));
      me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:netherite_sword"));
      me.selectedSlotIndex = 0;
      for (let i = 0; i < 12 && foe.isValid && me.isValid; i++) {
        await act("lookAtEntity", foe.id);
        await act("attack", foe.id);
        await wait(12);
      }
    },
    async benutzen() {
      for (let i = 0; i < 4 && me.isValid; i++) {
        const id = pick(items);
        say(`benutzt ${id}`);
        me.getComponent("minecraft:inventory").container.setItem(1, new ItemStack(id));
        me.selectedSlotIndex = 1;
        await act("use", 1);
        await wait(15);
        await act("stopUse");
        await act("useOnBlock", 1, { x: Math.floor(me.location.x), y: Math.floor(me.location.y) - 1, z: Math.floor(me.location.z) + 1 }, "Up");
        await wait(10);
      }
    },
    async anfassen() {
      for (const e of here().slice(0, 5)) {
        if (e.isValid) await act("interactEntity", e.id);
        await wait(8);
      }
    },
    async reisen() {
      const a = Math.random() * Math.PI * 2, far = 150 + Math.random() * 350;
      await bring(me, me.dimension, { x: me.location.x + Math.cos(a) * far, y: 80, z: me.location.z + Math.sin(a) * far });
      await wait(100);
    },
    async welt() {
      const to = pick(WORLDS);
      say(`reist nach ${to}`);
      await bring(me, world.getDimension(to), { x: me.location.x, y: 80, z: me.location.z });
      await wait(200);
    },
    async sterben() {
      me.kill();
      await wait(60);
    },
    async abmelden() {
      await act("leave");
      await wait(120);
      ({ me, act } = await player({ name, at: near(context.at, 6) }));
      again();
    },
  };
  const plan = ["wandern", "wandern", "kaempfen", "kaempfen", "kaempfen", "benutzen", "benutzen", "benutzen", "anfassen", "reisen", "reisen", "welt", "sterben", "abmelden"];
  while (Date.now() < until) {
    const deed = pick(plan);
    say(deed);
    paws.rest();
    try {
      await deeds[deed]();
    } catch (error) {
      if (!/unloaded|not in a chunk|invalid|Invalid|not a valid/.test(`${error}`)) console.error(`[KAW] DAUER ${name} (${doing}): ${error}\n${error?.stack ?? ""}`);
    }
    if (!me.isValid || !(me.getComponent("minecraft:health")?.currentValue > 0)) {
      // Stirbt ein Probenspieler in einer anderen Welt, steht er bei Mojang halb kaputt wieder auf: Sein nächster Wurf (auch ein Schneeball) reißt den
      // Server mit. Echte Spieler betrifft das nicht. Er meldet sich darum ab und kommt neu.
      if (me.dimension.id === "minecraft:overworld") await act("respawn");
      else await act("leave");
      await wait(40);
      if (!me.isValid) {
        ({ me, act } = await player({ name, at: near(context.at, 6) }));
        again();
      }
    } else {
      me.getComponent("minecraft:health").resetToMaxValue();
      if (Math.random() < 0.3) me.getComponent("minecraft:inventory").container.clearAll();
    }
    done++;
    await wait(10);
  }
  return done;
}

probe("Dauerlauf", async context => {
  const { ok, dimension, wait } = context, start = Date.now(), until = start + MINUTES * 60000;
  for (const rule of ["domobspawning true", "dodaylightcycle true", "doweathercycle true"]) dimension.runCommand(`gamerule ${rule}`);
  world.setTimeOfDay(9000);
  // (horcht schon jemand mit – TESTS=langsam,dauerlauf –, bleibt der Fahrtenschreiber aus: Er kostet Zeit, und gemessen werden sollen die Hänger des Addons)
  console.warn(`[KAW] Fahrtenschreiber: ${trail.say ? "aus" : `${record()} Eingriffe`}`);
  const watch = (async () => {
    let tick = system.currentTick, from = Date.now(), slow = 0, most = 0;
    while (Date.now() < until) {
      await wait(1200);
      const rate = ((system.currentTick - tick) / (Date.now() - from)) * 1000, all = WORLDS.flatMap(id => world.getDimension(id).getEntities());
      [tick, from] = [system.currentTick, Date.now()];
      most = Math.max(most, all.length);
      if (rate < 17) slow++;
      const count = {};
      for (const e of all) if (e.isValid) count[e.typeId] = (count[e.typeId] ?? 0) + 1;
      console.warn(`[KAW] DAUER Minute ${Math.round((Date.now() - start) / 60000)}: ${rate.toFixed(1)} Ticks je Sekunde, ${all.length} Wesen: ${Object.entries(count).sort((a, b) => b[1] - a[1]).slice(0, 10).map(([id, n]) => `${n} ${id.replace(/^.*:/, "")}`).join(", ")}`);
      if (Math.random() < 0.3) world.setTimeOfDay(Math.floor(Math.random() * 24000));
    }
    return { slow, most };
  })();
  const deeds = await Promise.all(["Anna", "Bert", "Cleo", "Dirk"].map(name => live(context, name, until)));
  const { slow, most } = await watch;
  ok(deeds.every(n => n > 20), `zu wenig erlebt: ${deeds}`);
  ok(slow <= 3, `${slow} Minuten unter 17 Ticks je Sekunde`);
  ok(most < 900, `bis zu ${most} Wesen zugleich`);
}, { seconds: (MINUTES + 2) * 60 });
