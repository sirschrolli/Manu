// Die Arena der Prüfungen: Die Prüfungsspawner rufen ihre Wesen, die Tresore nehmen ihre Schlüssel.
import { ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { dist } from "../core/vec.js";
import { raise } from "../world/build.js";
import { SITES } from "../world/generated/sites.js";
import { withLoaded } from "../world/load.js";

/** Wer in welchem Käfig der ersten Spielart sitzt (Ort im Muster): so würfelt es Javas TrialArena.cageConfig, so steht es in den Blockdaten der Vorlage. */
const CAGES = {
  "-13 1 -8": "stray", "-13 1 8": "spider", "-8 1 13": "bogged", "13 1 -8": "kleiner zombie", "8 1 13": "cave_spider", "13 1 8": "husk", "0 3 0": "breeze",
};

probe("Arena der Prüfungen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ mode: "Survival" }), variant = 0, box = SITES.trial_arena.variants[variant].box, place = { dimension, x: 320, y: 130, z: -320 };
  me.addEffect("resistance", 20000, { amplifier: 4 });
  await withLoaded(dimension, { x0: place.x + box[0] - 2, z0: place.z + box[2] - 2, x1: place.x + box[3] + 2, z1: place.z + box[5] + 2 }, async () => {
    await raise("trial_arena", { ...place, variant, level: false });
    const spawners = [], vaults = [], local = ({ x, y, z }) => [x - place.x, y - place.y, z - place.z].join(" ");
    for (let x = box[0]; x <= box[3]; x++) for (let y = box[1]; y <= box[4]; y++) for (let z = box[2]; z <= box[5]; z++) {
      const b = dimension.getBlock({ x: place.x + x, y: place.y + y, z: place.z + z });
      if (b?.typeId === "minecraft:trial_spawner") spawners.push(b);
      if (b?.typeId === "minecraft:vault") vaults.push(b);
    }
    equal([spawners.map(local).sort(), vaults.length], [Object.keys(CAGES).sort(), 3], "Spawner und Tresore");
    // Wer in Reichweite eines Käfigs (vier Blöcke) erscheint, muss zu ihm gehören. (Was die Natur ruft, kommt nie so nah beim Spieler zur Welt; auf einer Spinne sitzt manchmal ein Skelett.)
    const called = new Map(spawners.map(s => [local(s), []])), strange = [], far = new Map(), counted = new Set();
    const watch = world.afterEvents.entitySpawn.subscribe(({ entity }) => {
      if (!entity.isValid || entity.dimension.id !== dimension.id || !entity.matches({ families: ["monster"] })) return;
      counted.add(entity);
      if (entity.getComponent("minecraft:riding")) return;
      const { x, z } = entity.location, close = spawners.filter(s => Math.abs(s.x + 0.5 - x) < 5.2 && Math.abs(s.z + 0.5 - z) < 5.2).map(local);
      const kind = `${entity.getComponent("minecraft:is_baby") ? "kleiner " : ""}${entity.typeId.replace("minecraft:", "")}`, from = close.find(s => CAGES[s] === kind || `kleiner ${CAGES[s]}` === kind);      // (fünf von hundert Zombies und Wüstenzombies kommen klein zur Welt, wie in Java)
      if (from) called.get(from).push(entity), far.set(entity.id, dist(entity.location, me.location));
      else if (close.length && dist(entity.location, me.location) < 20) strange.push(`${kind} am Käfig ${close.join(" oder ")}`);
    });
    // (nur wen sie schon gezählt hat: Verschwindet einer in dem Augenblick, in dem ihn sein Käfig ruft, wird er nie gemeldet – der in der Mitte hat seine beiden Windgeister dann
    // verbraucht, ehe der Spieler vor ihm steht)
    const clear = () => {
      for (const one of counted) if (one.isValid) one.remove();
      counted.clear();
    };
    // (die Proben schalten das Erscheinen von Monstern ab; dann warten auch Prüfungsspawner)
    dimension.runCommand("gamerule domobspawning true");
    for (const s of spawners) {
      // davor, zur Mitte hin: Ein Prüfungsspawner bemerkt nur, wen er sieht, und neben ihm liegt ein Knochenblock
      const [a, , c] = local(s).split(" ").map(Number), far = Math.hypot(a, c), k = far && (far - 2.5) / far;
      me.teleport({ x: place.x + 0.5 + (far ? a * k : 2), y: s.y, z: place.z + 0.5 + c * k }, { facingLocation: s.center() });
      for (let i = 0; i < 40 && !called.get(local(s)).length; i++) {
        await wait(10);
        clear();
      }
      const state = dimension.getBlock(s.location).permutation.getState("trial_spawner_state");
      ok(called.get(local(s)).length && state >= 2, `Spawner bei ${local(s)} ruft niemanden (${CAGES[local(s)]}), Zustand ${state}`);
    }
    // Der Spieler steht jetzt am anderen Ende. Der langsame Käfig vom Anfang ruft weiter, und die Regeln für Ungeheuer im Lampenlicht (mobs/lamplight.js) lassen ihn
    const slow = called.get("-13 1 -8"), before = slow.length, fates = [];
    clear();
    // (wer an der nahen Ecke des Käfigs erscheint, steht näher als 23 Blöcke, für den gelten die Regeln ohnehin nicht: dann auf den nächsten warten)
    for (let i = 0; i < 60 && !fates.some(([away, stays]) => away > 23 && stays); i++) {
      await wait(10);
      for (const one of slow.slice(before + fates.length)) {
        await wait(5);
        fates.push([Math.round(far.get(one.id) * 10) / 10, one.isValid]);
        if (one.isValid) one.remove();
      }
    }
    ok(fates.length && fates.every(([away, stays]) => away <= 23 || stays) && fates.some(([away]) => away > 23), `Ein Käfig hört auf, wenn der Spieler ausweicht (${before}, dann ${fates.length} gerufen: Abstand, noch da ${JSON.stringify(fates)})`);
    dimension.runCommand("gamerule domobspawning false");
    world.afterEvents.entitySpawn.unsubscribe(watch);
    console.warn(`[KAW] MESS Käfige: ${[...called].map(([s, list]) => `${s} ${list.length}× ${CAGES[s]}`).join(", ")}; der langsame danach (Abstand, noch da) ${JSON.stringify(fates)}`);
    equal(strange, [], "Wesen, die in keinem Käfig sitzen");
    dimension.getEntities({ location: { x: place.x, y: place.y, z: place.z }, maxDistance: 50, families: ["monster"] }).forEach(e => e.remove());
    const bag = me.getComponent("minecraft:inventory").container;
    for (const v of vaults) {
      const dark = v.permutation.getState("ominous"), key = dark ? "minecraft:ominous_trial_key" : "minecraft:trial_key", face = v.permutation.getState("minecraft:cardinal_direction");
      const [a, c] = { north: [0, -1], south: [0, 1], west: [-1, 0], east: [1, 0] }[face];
      me.teleport({ x: v.x + a * 1.5 + 0.5, y: v.y, z: v.z + c * 1.5 + 0.5 }, { facingLocation: v.center() });
      bag.setItem(0, new ItemStack(key, 1));
      await wait(30);
      await act("useOnBlock", 0, { ...v.location }, face[0].toUpperCase() + face.slice(1));
      await wait(5);
      const states = [];
      for (let i = 0; i < 12; i++) {
        states.push(dimension.getBlock(v.location).permutation.getState("vault_state"));
        await wait(10);
      }
      ok(bag.getItem(0)?.typeId !== key && states.includes("unlocking") && states.includes("ejecting"), `Tresor${dark ? " (unheilvoll)" : ""}: Schlüssel ${bag.getItem(0)?.typeId}, Zustände ${[...new Set(states)]}`);
    }
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    await wait(5);
  }, "probe");
}, { seconds: 240 });
