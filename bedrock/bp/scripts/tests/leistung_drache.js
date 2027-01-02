// Was kostet ein Ritt auf dem Drachen? Ein Spieler fliegt auf seinem Drachen Kreise über dem Platz, ein zweiter Drache begleitet ihn.
import { stateOf } from "../companions/dragon/data.js";
import { bondWith, setStage } from "../companions/dragon/index.js";
import { pretend } from "../companions/inputs.js";
import { mountOf, mountUp } from "../companions/ride.js";
import { clear, scene, spawn } from "./lib/scene.js";
import { probe } from "./lib/probe.js";

probe("Leistung Drachenritt", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player();
  me.addEffect("resistance", 20000, { amplifier: 4 });
  const [mount, friend] = spawn(dimension, "kingdomsatwar:fire_dragon", at, 2);
  await wait(4);
  for (const dragon of [mount, friend]) {
    setStage(stateOf(dragon), 4);
    bondWith(stateOf(dragon), me);
  }
  await wait(4);
  mountUp(mount, me);
  await wait(4);
  pretend(me, { jump: true, forward: 1 });
  await act("walk", 0, 1, 1);
  await wait(12);
  let rides = true, turn = 0;
  const circle = (async () => {
    while (rides) {
      pretend(me, { forward: 1 });
      me.setRotation({ x: mount.isValid && mount.location.y < at.y + 14 ? -25 : 6, y: (turn = (turn + 8) % 360) - 180 });
      await wait(2);
    }
  })();
  ok(await scene("Ritt auf dem Drachen", 20, wait) > 19, "Ritt auf dem Drachen: unter 19 Ticks je Sekunde");
  ok(mountOf(mount)?.air, "Ritt auf dem Drachen: er fliegt nicht mehr");
  rides = false;
  await circle;
  await act("stop");
  pretend(me);
  mount.getComponent("minecraft:rideable")?.ejectRiders();
  await wait(5);
  clear(dimension);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
}, { seconds: 120 });
