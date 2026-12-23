// Misst, was das Spiel mit Geschossen, Reitern und geschobenen Wesen macht (nur zum Entwickeln).
import { system } from "@minecraft/server";
import { probe } from "./lib/probe.js";

const say = (...x) => console.warn(`[KAW] Messen: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 1000) / 1000 : n)))).join(" ")}`);
probe("Messen", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player();
  me.addEffect("resistance", 20000, { amplifier: 255 });
  // Geschoss
  const shot = dimension.spawnEntity("kingdomsatwar:siege_projectile", { x: 0.5, y: at.y + 3, z: -12 });
  const c = shot.getComponent("minecraft:projectile");
  say("Geschoss", { gravity: c.gravity, air: c.airInertia });
  c.shoot({ x: 0, y: 1, z: 0.6 });
  const path = [];
  for (let i = 0; i < 30 && shot.isValid; i++) {
    const p = shot.location, v = shot.getVelocity();
    path.push([i, p.y - at.y - 3, p.z + 12, v.y, v.z]);
    await wait(1);
  }
  say("Bahn", path);
  if (shot.isValid) shot.remove();
  // Reiter: wo sind die Füße?
  for (const id of ["minecraft:horse", "minecraft:oak_boat", "minecraft:boat", "kingdomsatwar:warhorse"]) {
    try {
      const beast = dimension.spawnEntity(id, { x: 6.5, y: at.y, z: 6.5 });
      if (id === "minecraft:horse") beast.triggerEvent("minecraft:ageable_grow_up");
      await wait(3);
      const r = beast.getComponent("minecraft:rideable"), man = dimension.spawnEntity("kingdomsatwar:swordsman", { x: 3.5, y: at.y, z: 6.5 });
      await wait(3);
      const seat = r?.getSeats().map(s => s.position);
      const a = r?.addRider(me);
      await wait(3);
      say(id, { seat, a, Spieler: me.location.y - beast.location.y, x: me.location.x - beast.location.x, z: me.location.z - beast.location.z });
      r?.ejectRiders();
      await wait(2);
      const b = r?.addRider(man);
      await wait(3);
      say(id, "Soldat", { b, y: man.location.y - beast.location.y });
      beast.remove();
      man.remove();
      await wait(2);
    } catch (error) {
      say(id, String(error));
    }
  }
  // ein Gerät schieben
  const cart = dimension.spawnEntity("kingdomsatwar:catapult", { x: -8.5, y: at.y, z: -10 }, { initialRotation: 0 });
  await wait(5);
  say("Gerät", cart.getComponentNames?.() ?? cart.getComponents().map(x => x.typeId), cart.getRotation());
  const track = [];
  for (let i = 0; i < 12; i++) {
    cart.applyImpulse({ x: 0, y: 0, z: 0.05 });
    await wait(1);
    track.push([cart.location.z + 10, cart.getVelocity().z]);
  }
  for (let i = 0; i < 6; i++) {
    await wait(1);
    track.push([cart.location.z + 10, cart.getVelocity().z]);
  }
  say("Stöße von 0,05", track);
  cart.setRotation({ x: 0, y: 90 });
  await wait(2);
  say("Drehung", cart.getRotation(), cart.getViewDirection());
  const from = cart.location;
  for (let i = 0; i < 10; i++) {
    cart.teleport({ x: cart.location.x - 0.055, y: cart.location.y, z: cart.location.z }, { rotation: { x: 0, y: 90 } });
    await wait(1);
  }
  say("gerückt", cart.location.x - from.x, cart.location.y - from.y);
  say("Leine", String(cart.getComponent("minecraft:leashable")));
  me.setRotation({ x: 0, y: 0 });
  ok(system.currentTick > 0, "");
  await act("stop");
}, { seconds: 60 });
