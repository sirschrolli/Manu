// Simulierte Spieler für die Proben (gehört nicht zum Addon). Das Addon selbst benutzt nur stabile Schnittstellen; simulierte Spieler gibt es
// nur in den Beta-Schnittstellen, darum liegt das hier in einem eigenen Paket. Aufträge kommen als Script-Nachricht:
//   kawprobe:spawn  { name, at, mode }            kawprobe:do  { name, action, args }
import { system, world } from "@minecraft/server";
import { spawnSimulatedPlayer } from "@minecraft/server-gametest";

const players = new Map();
const entity = id => world.getEntity(id);

const actions = {
  attack: (p, id) => (id ? p.attackEntity(entity(id)) : p.attack()),
  interactEntity: (p, id) => p.interactWithEntity(entity(id)),
  interactBlock: (p, at, face) => p.interactWithBlock(at, face),
  interact: p => p.interact(),
  use: (p, slot) => p.useItemInSlot(slot),
  stopUse: p => p.stopUsingItem(),
  useOnBlock: (p, slot, at, face) => p.useItemInSlotOnBlock(slot, at, face),
  breakBlock: (p, at, face) => p.breakBlock(at, face),
  stopBreak: p => p.stopBreakingBlock(),
  jump: p => p.jump(),
  move: (p, westEast, northSouth, speed) => p.move(westEast, northSouth, speed),
  walk: (p, leftRight, backForward, speed) => p.moveRelative(leftRight, backForward, speed),
  goto: (p, at, speed) => p.navigateToLocation(at, speed),
  stop: p => p.stopMoving(),
  lookAt: (p, at) => p.lookAtLocation(at),
  lookAtEntity: (p, id) => p.lookAtEntity(entity(id)),
  sneak: (p, on) => (p.isSneaking = on),
  sprint: (p, on) => (p.isSprinting = on),
  fly: (p, on) => (on ? p.fly() : p.stopFlying()),
  glide: (p, on) => (on ? p.glide() : p.stopGliding()),
  chat: (p, text) => p.chat(text),
  respawn: p => p.respawn(),
  drop: p => p.dropSelectedItem(),
  leave: p => p.disconnect(),
};

system.afterEvents.scriptEventReceive.subscribe(({ id, message }) => {
  const data = JSON.parse(message);
  try {
    if (id === "kawprobe:spawn") {
      const { name, at, mode } = data;
      players.set(name, spawnSimulatedPlayer({ dimension: world.getDimension(at.dimension ?? "overworld"), x: at.x, y: at.y, z: at.z }, name, mode ?? "Survival"));
    } else if (id === "kawprobe:do") {
      actions[data.action](players.get(data.name), ...(data.args ?? []));
    }
  } catch (error) {
    console.error(`[KAW] Probenspieler ${message}: ${error}`);
  }
}, { namespaces: ["kawprobe"] });
