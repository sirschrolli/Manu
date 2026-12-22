// Die Aura der Kronen: ein kreisender Ring aus Licht zu den Füßen, je Krone in der Farbe ihres Asts, bei einem vollen Ast golden durchsetzt; dazu
// steigen Funken in denselben Farben am Helden auf. Abschaltbar in seinen Einstellungen.
import { GameMode, system } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { every, guard } from "../core/time.js";
import { BRANCHES, NODES } from "../data/hero.js";
import { cloud, dot } from "./light.js";
import { setting } from "./settings.js";
import { has, hero } from "./state.js";
import { branchFull, CROWNS } from "./tree.js";

const GOLD = 0xF2C14E;
const OUTER = Object.keys(BRANCHES).filter(name => !name.startsWith("trunk"));

function glow(player) {
  const crowns = CROWNS.filter(name => has(player, name));
  if (!crowns.length || !setting(player, "aura") || !alive(player) || player.getGameMode() === GameMode.Spectator || player.getEffect("invisibility")) return;
  const colors = crowns.map(name => BRANCHES[NODES[name].b].color);
  const { dimension, location: at } = player, time = system.currentTick;
  for (let k = 0; k < 3; k++) {
    const a = time * 0.12 + (k * Math.PI * 2) / 3;
    dot(dimension, { x: at.x + Math.cos(a) * 0.8, y: at.y + 0.08, z: at.z + Math.sin(a) * 0.8 }, colors[(Math.floor(time / 16) + k) % colors.length], 0.08);
  }
  const a = Math.random() * Math.PI * 2, r = 0.4 + Math.random() * 0.25;
  dot(dimension, { x: at.x + Math.cos(a) * r, y: at.y + 0.2 + Math.random() * 1.4, z: at.z + Math.sin(a) * r }, colors[Math.floor(Math.random() * colors.length)], 0.05);
  if (time % 16 < 4 && OUTER.some(branch => branchFull(hero(player), branch))) {
    cloud(dimension, "end_rod", { x: at.x + (Math.random() - 0.5) * 0.9, y: at.y + 0.3 + Math.random() * 1.4, z: at.z + (Math.random() - 0.5) * 0.9 }, 1, 0, 0.015);
    dot(dimension, { x: at.x - Math.cos(a) * 0.8, y: at.y + 0.1, z: at.z - Math.sin(a) * 0.8 }, GOLD, 0.09);
  }
}
every(4, () => everyone().forEach(guard("Aura", glow)), "Aura");
