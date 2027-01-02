// Die Vorratskammer einer Reichsburg: Bei einem hungrigen Reich liegt wenig in der Truhe, bei jedem anderen, was ein Hof braucht – gleich, für welches Reich der
// Bauplan gezeichnet wurde. Gebaut wird nur die eine Kachel, in der die Truhe steht.
import { BlockVolume, world } from "@minecraft/server";
import { variants } from "../world/build.js";
import { Place } from "../world/places.js";
import { restock } from "../war/realm/castle.js";
import { has, realmOf } from "../war/realm/realms.js";
import { probe } from "./lib/probe.js";

/** Was nur ein gut gefülltes Lager hat (chests/realm/stores). */
const PLENTY = /venison|ale$|wine$|salmon$|coin$/;

probe("Herrschen: Vorratskammer", async ({ ok, equal, dimension, at, wait }) => {
  const plans = variants("realm_castle"), small = [];
  for (let i = 1; i < 60 && small.length < 200; i++) for (let j = -i; j <= i; j++) if (realmOf(`r_${i}_${j}`)?.names) small.push(realmOf(`r_${i}_${j}`));
  ok(plans.every(plan => plan.info.stores?.length), "jeder Bauplan kennt seine Vorratskammer");
  // je ein Reich, zu dem der Plan nicht passt
  for (const [realm, meagre] of [[small.find(realm => has(realm, "hungry")), 0], [small.find(realm => !has(realm, "hungry")), 1]]) {
    const v = plans.findIndex(plan => !plan.info.great && plan.info.stores?.[0][3] === meagre), plan = plans[v];
    if (!ok(realm && plan, `Reich und Plan (${realm?.id}, ${v})`)) continue;
    const [cx, cy, cz] = plan.info.stores[0];
    const tile = plan.tiles.map((corner, i) => ({ corner, name: `kaw:${plan.name}_${i}`, size: world.structureManager.get(`kaw:${plan.name}_${i}`).size }))
      .find(({ corner: [x, y, z], size }) => cx >= x && cx < x + size.x && cy >= y && cy < y + size.y && cz >= z && cz < z + size.z);
    // die Truhe liegt über der Mitte des Platzes, hoch genug für alles, was unter ihr hängt
    const origin = { x: at.x - cx, y: at.y + 40 - cy, z: at.z - cz }, [x, y, z] = tile.corner, from = { x: origin.x + x, y: origin.y + y, z: origin.z + z };
    world.structureManager.place(tile.name, dimension, from);
    await wait(3);
    const place = new Place("overworld", "0,0", { k: "realm_castle", v, p: [origin.x, origin.y, origin.z], s: 3, r: realm.id, d: { stores: 1 } }), chest = () => dimension.getBlock(place.at([cx, cy, cz]));
    const box = () => chest().getComponent("minecraft:inventory").container, inside = () => Array.from({ length: box().size }, (_, i) => box().getItem(i)).filter(Boolean);
    equal([chest()?.typeId, inside().length], ["minecraft:chest", 0], `${plan.name}: die Truhe, noch nicht geöffnet`);
    const facing = chest().permutation.getState("minecraft:cardinal_direction"), found = new Set(), dropped = () => dimension.getEntities({ type: "minecraft:item", location: chest().center(), maxDistance: 6 }).length;
    restock(place, realm);
    await wait(4);
    equal([inside().length > 0, dropped()], [true, 0], "gefüllt, und nichts fällt dabei heraus");
    for (let i = 0; i < 12; i++) {
      place.entry.d = { stores: 1 };
      restock(place, realm);
      for (const stack of inside()) found.add(stack.typeId);
    }
    equal([chest().typeId, chest().permutation.getState("minecraft:cardinal_direction"), place.data.stores], ["minecraft:chest", facing, undefined], "sie steht wie zuvor");
    equal([...found].some(id => PLENTY.test(id)), !has(realm, "hungry"), `${has(realm, "hungry") ? "hungrig" : "satt"}: ${[...found].map(id => id.split(":")[1])}`);
    ok(found.has("kingdomsatwar:bread_roll") || found.has("minecraft:wheat"), "etwas zu essen ist immer da");
    const before = inside().length;
    restock(place, realm);
    equal(inside().length, before, "nur einmal");
    await wait(4);
    equal(dropped(), 0, "auch beim zweiten Mal fällt nichts heraus");
    for (let up = 0; up < tile.size.y; up += 16) {
      const low = from.y + up, high = Math.min(from.y + tile.size.y - 1, low + 15);
      dimension.fillBlocks(new BlockVolume({ x: from.x, y: low, z: from.z }, { x: from.x + tile.size.x - 1, y: high, z: from.z + tile.size.z - 1 }), "minecraft:air", { ignoreChunkBoundErrors: true });
    }
    for (const item of dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 80 })) item.remove();
  }
}, { seconds: 40 });
