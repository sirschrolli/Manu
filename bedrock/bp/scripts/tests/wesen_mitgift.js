// Probe: Was unsere Tiere von Minecraft mitbekommen haben müssen – junge Zombies reiten Hühner, der Blitz macht aus dem Schwein einen Zombieborstling, der Reiter sitzt auf dem
// Rücken des Urelchs und nicht darüber.
import { probe } from "./lib/probe.js";

const say = (...x) => console.warn("[KAW] Mitgift:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v))));

probe("Mitgift", async ({ ok, dimension, at, wait }) => {
  const spot = (x, z) => ({ x: 0.5 + x, y: at.y, z: -11.5 - z });
  // ---- Hühnerreiter
  const hen = dimension.spawnEntity("minecraft:chicken", spot(0, 0));
  hen.triggerEvent("minecraft:ageable_grow_up");
  const imp = dimension.spawnEntity("minecraft:zombie", spot(1, 0));
  imp.triggerEvent("minecraft:as_baby");
  await wait(5);
  const back = hen.getComponent("minecraft:rideable");
  ok(!!back, "Das Huhn hat keinen Sattelplatz");
  ok(back?.addRider(imp) === true, "Der kleine Zombie sitzt nicht auf");
  await wait(3);
  ok(back?.getRiders().some(one => one.id === imp.id), "Er fiel gleich wieder herunter");
  [hen, imp].forEach(one => one.isValid && one.remove());

  // ---- Der Blitz schlägt in ein Schwein
  const pig = dimension.spawnEntity("minecraft:pig", spot(3, 0));
  await wait(5);
  const seen = dimension.getEntities({ type: "minecraft:zombie_pigman", location: pig.location, maxDistance: 8 }).length, place = { ...pig.location };
  dimension.spawnEntity("minecraft:lightning_bolt", place);
  await wait(40);
  const now = dimension.getEntities({ type: "minecraft:zombie_pigman", location: place, maxDistance: 8 });
  ok(now.length === seen + 1, `Nach dem Blitz: ${now.length} Zombieborstlinge, Schwein ${pig.isValid ? "noch da" : "fort"}`);
  now.forEach(one => one.remove());
  if (pig.isValid) pig.remove();

  // ---- Sitzhöhen: ein Fünftel unter dem, was Java als Rücken nennt
  const heights = { "kingdomsatwar:primeval_elk": 1.82, "minecraft:donkey": 1.1125, "minecraft:mule": 1.2125 };
  for (const [id, java] of Object.entries(heights)) {
    const mount = dimension.spawnEntity(id, spot(0, 3));
    mount.triggerEvent("minecraft:ageable_grow_up");
    await wait(4);
    const y = mount.getComponent("minecraft:rideable")?.getSeats()[0]?.position.y;
    say(id, y);
    ok(Math.abs(y - (java - 0.2)) < 0.05, `${id}: Sitz bei ${y}, Rücken bei ${java}`);
    mount.remove();
  }
});
