// Der Sternensturz: Sein Portal geht auf, wenn das letzte Auge sitzt – und Enderaugen weisen den Weg zu ihm.
import { ItemStack } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { raise } from "../world/build.js";
import { SITES } from "../world/generated/sites.js";
import { nearestStar } from "../world/eye.js";
import { withLoaded } from "../world/load.js";
import { placesNear } from "../world/places.js";

probe("Sternensturz", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ mode: "Creative" });
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:ender_eye", 16));
  for (const variant of SITES.fallen_star.variants.keys()) {
    const place = { dimension, x: 300 + variant * 90, y: 160, z: 300 }, box = SITES.fallen_star.variants[variant].box;
    await withLoaded(dimension, { x0: place.x + box[0] - 2, z0: place.z + box[2] - 2, x1: place.x + box[3] + 2, z1: place.z + box[5] + 2 }, async () => {
      await raise("fallen_star", { ...place, variant, level: false });
      const frames = [];
      for (let x = box[0]; x <= box[3]; x++) for (let y = box[1]; y <= box[4]; y++) for (let z = box[2]; z <= box[5]; z++) {
        const b = dimension.getBlock({ x: place.x + x, y: place.y + y, z: place.z + z });
        if (b?.typeId === "minecraft:end_portal_frame") frames.push(b);
      }
      equal(frames.length, 12, `Spielart ${variant}: Rahmensteine`);
      if (!frames.length) return;
      const eyes = frames.filter(f => f.permutation.getState("end_portal_eye_bit")).length;
      for (const f of frames) f.setPermutation(f.permutation.withState("end_portal_eye_bit", f !== frames[0]));
      const mid = { x: frames.reduce((s, f) => s + f.x, 0) / 12, y: frames[0].y, z: frames.reduce((s, f) => s + f.z, 0) / 12 };
      me.teleport({ x: frames[0].x + 0.5, y: frames[0].y + 1, z: frames[0].z + 0.5 });
      await wait(5);
      await act("useOnBlock", 0, { ...frames[0].location }, "Up");
      await wait(10);
      equal(dimension.getBlock({ x: Math.round(mid.x), y: mid.y, z: Math.round(mid.z) })?.typeId, "minecraft:end_portal", `Spielart ${variant}: das Portal ist offen (${eyes} Augen saßen schon, ${JSON.stringify(frames[0].permutation.getAllStates())})`);
      me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
      await wait(5);
    }, "probe");
  }
  // Enderauge: fliegt zum nächsten Sternensturz und bleibt dort liegen (oder zerspringt)
  const star = nearestStar(dimension, me.location), ring = placesNear(dimension, { x: 0, z: 0 }, 4000, "fallen_star", true).map(p => Math.round(Math.hypot(p.x, p.z)));
  // (steht schon einer näher, etwa weil eine Karte dorthin wies, ersetzt er seinen Nachbarn im Ring)
  ok(star && ring.filter(far => far < 3000).length >= 3, `drei Sternenstürze erreichbar (${ring})`);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { rotation: { x: -20, y: 0 } });
  me.setGameMode("Survival");
  await wait(5);
  const eyes = () => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 40 }).filter(e => e.getComponent("minecraft:item").itemStack.typeId === "minecraft:ender_eye");
  me.selectedSlotIndex = 0;
  await act("use", 0);
  await wait(50);
  const [eye] = eyes(), dir = { x: star.x - at.x, z: star.z - at.z }, far = Math.hypot(dir.x, dir.z);
  if (ok(eye, "das Auge fliegt")) {
    const x = eye.location.x - at.x - 0.5, z = eye.location.z - at.z - 0.5, gone = Math.hypot(x, z);
    ok(gone > 8 && (x * dir.x + z * dir.z) / gone / far > 0.97, `Richtung: ${x.toFixed(1)} ${z.toFixed(1)}, Stern ${dir.x} ${dir.z}`);
    ok(eye.location.y > at.y + 5, `es steigt (${(eye.location.y - at.y).toFixed(1)})`);
  }
  equal(me.getComponent("minecraft:inventory").container.getItem(0)?.amount, 15, "ein Auge ist weg");
}, { seconds: 200 });
