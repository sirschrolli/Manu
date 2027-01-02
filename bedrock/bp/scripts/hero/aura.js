// Die Aura der Kronen: ein kreisender Ring aus Licht zu den Füßen, je Krone in der Farbe ihres Asts, bei einem vollen Ast golden durchsetzt; dazu
// steigen Funken in denselben Farben am Helden auf. Abschaltbar in seinen Einstellungen.
import { GameMode, system } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { every, guard } from "../core/time.js";
import { BRANCHES, NODES } from "../data/hero.js";
import { cloud, orbit } from "./light.js";
import { setting } from "./settings.js";
import { has, hero } from "./state.js";
import { branchFull, CROWNS } from "./tree.js";

const OUTER = Object.keys(BRANCHES).filter(name => !name.startsWith("trunk"));

function glow(player) {
  const crowns = CROWNS.filter(name => has(player, name));
  if (!crowns.length || !setting(player, "aura") || !alive(player) || player.getGameMode() === GameMode.Spectator || player.getEffect("invisibility")) return;
  const colors = crowns.map(name => BRANCHES[NODES[name].b].color);
  const { dimension, location: at } = player, time = system.currentTick;
  const full = OUTER.some(branch => branchFull(hero(player), branch)), turned = Math.floor(time / 16);
  orbit(player, "aura", { sparks: true, gold: full, colors: [0, 1, 2].map(k => colors[(turned + k) % colors.length]), radius: 0.8, high: 0.08, pace: 0.12, size: 0.08 });
  if (full && time % 16 < 4) cloud(dimension, "end_rod", { x: at.x + (Math.random() - 0.5) * 0.9, y: at.y + 0.3 + Math.random() * 1.4, z: at.z + (Math.random() - 0.5) * 0.9 }, 1, 0, 0.015);
}
every(4, () => everyone().forEach(guard("Aura", glow)), "Aura");
