// Was in der Geschichte auf halbem Weg liegen bliebe: der Stern zu den eigenen Sachen, wenn jemand noch auf dem Todesbildschirm die Welt verlässt – und das Schattentor, von dem erst ein
// Teil geladen war, als es aufging.
import { BlockPermutation } from "@minecraft/server";
import { aim, target } from "../story/guide.js";
import { plates } from "../story/seal.js";
import { own, seal } from "../story/state.js";
import { probe } from "./lib/probe.js";
import { away } from "./lib/wieder.js";

probe("Reste: der Weg zu den Sachen", async ({ equal, player, dimension, at, wait }) => {
  let { me } = await player({ name: "Erna" });
  const there = { x: at.x - 13.5, y: at.y, z: at.z - 13.5 }, home = () => me.teleport({ x: at.x + 13.5, y: at.y, z: at.z + 13.5 }, { dimension });
  const shown = () => {
    const { name, place } = target(me) ?? {};
    return [name?.translate ?? name, place && Math.floor(place.x) - at.x, place && Math.floor(place.z) - at.z];
  };
  const goal = ["Ziel", 500 - at.x, 500 - at.z];
  aim(me, { name: "Ziel", x: 500, y: 100, z: 500, dimension: "overworld" });
  me.teleport(there);
  await wait(10);
  me.kill();
  await wait(10);
  // Er steht gar nicht erst auf, sondern verlässt die Welt; als er wiederkommt, erwacht er zu Hause
  me = await away(me, () => wait(20));
  home();
  await wait(100);
  equal(shown(), ["kaw.story.guide.fallen", -14, -14], "der Stern zeigt zu seinen Sachen");
  me.teleport(there);
  await wait(60);
  equal(shown(), goal, "dort angekommen, gilt wieder das alte Ziel");
  // und nur einmal
  home();
  me = await away(me, () => wait(20));
  await wait(100);
  equal(shown(), goal, "beim nächsten Wiederkommen beginnt es nicht von vorn");
  aim(me, null);
}, { seconds: 45 });

probe("Reste: halbes Schattentor", async ({ equal, player, dimension, at, wait }) => {
  const { broken, breaking, center: was } = seal.data, center = { x: at.x, y: at.y - 1, z: at.z };
  await player({ name: "Frieda", at: { x: at.x + 0.5, y: at.y, z: at.z + 9.5 } });
  const lay = (i, place) => {
    const column = i % 5, id = column < 3 ? "shadow_portal" : column === 3 ? "cracked_sealstone_bricks" : "seal_plate";
    dimension.setBlockPermutation(place, BlockPermutation.resolve(`kingdomsatwar:${id}`, column === 4 ? { "kaw:x": 4, "kaw:z": Math.floor(i / 5) } : undefined));
  };
  try {
    // Als es aufging, war der Rand noch nicht geladen: Die Mitte steht offen, zwei Reihen sind noch Stein
    for (const [i, place] of plates(center).entries()) lay(i, place);
    Object.assign(seal.data, { broken: true, breaking: -1, center });
    await wait(80);
    equal(plates(center).filter(place => dimension.getBlock(place)?.typeId === "kingdomsatwar:shadow_portal").length, 25, "das Tor geht ganz auf");
  } finally {
    Object.assign(seal.data, { broken, breaking, center: was });
    seal.touch();
    for (const place of plates(center)) dimension.setBlockType(place, "minecraft:stone");
  }
}, { seconds: 30 });
