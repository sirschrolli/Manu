// Hält der Server an, weil der Letzte ging, während ein Tier gerade etwas vorhatte, weiß das Script danach nichts mehr davon – das Tier aber steht noch so da (Nachprüfung vom 27.12.2026).
// Es darf dann nicht wie angewurzelt stehen bleiben, wenn sein Herr weitergeht: der Fuchs, der eben noch grub, das Trüffelschwein, der Glutsalamander, der sich sonnte.
// (Neu geladen wird es hier, indem es als Bauwerk aufgehoben und wieder hingestellt wird: Alles, was an ihm steht, bleibt, und kein Script kennt es noch.)
import { world } from "@minecraft/server";
import { FOLLOW, busy, petOf, tame } from "../companions/pets.js";
import { hasPose, pose } from "../core/body.js";
import { lock, unlock } from "../core/vault.js";
import { probe } from "./lib/probe.js";

const pace = beast => (beast?.isValid ? Math.round(beast.getComponent("minecraft:movement").currentValue * 1000) / 1000 : undefined);
const HERD = { fox: "minecraft:fox", pig: "kingdomsatwar:truffle_pig", salamander: "kingdomsatwar:ember_salamander" }, POSE = { pig: "dig", salamander: "bask" };

probe("Gefährten: neu geladen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), paces = {}, poses = {};
  for (const [name, id] of Object.entries(HERD)) {
    const spot = { x: at.x + 6.5, y: at.y, z: at.z + 0.5 }, beast = dimension.spawnEntity(id, spot, { initialPersistence: true });
    await wait(3);
    if (beast.hasComponent("minecraft:is_baby")) beast.triggerEvent("minecraft:ageable_grow_up");
    await wait(3);
    tame(petOf(beast), me, FOLLOW);
    await wait(6);
    const before = pace(beast);
    // Es hat etwas vor …
    if (name === "salamander") beast.triggerEvent("kaw:halt");
    else busy(petOf(beast));
    if (POSE[name]) pose(beast, POSE[name], true);
    await wait(2);
    const during = pace(beast), key = `kaw:probe_${name}`;
    lock(key, beast);
    beast.remove();
    await wait(4);
    // … und kein Script kennt es noch
    const again = unlock(key, dimension, spot, found => found.typeId === id);
    world.structureManager.delete(key);
    if (!ok(again, `${name}: kam nicht wieder`)) continue;
    await wait(60);
    paces[name] = [before, during, pace(again)];
    poses[name] = POSE[name] ? hasPose(again, POSE[name]) : false;
    again.remove();
  }
  console.warn("[KAW] Neu geladen: Tempo vorher, dabei, nachher", JSON.stringify(paces), "Haltung noch da", JSON.stringify(poses));
  equal(Object.entries(paces).filter(([, [before, , after]]) => !(before > 0 && after > 0)).map(([name]) => name), [], "stehen wie angewurzelt");
  equal(Object.entries(poses).filter(([, still]) => still).map(([name]) => name), [], "graben und sonnen sich weiter");
}, { seconds: 40 });
