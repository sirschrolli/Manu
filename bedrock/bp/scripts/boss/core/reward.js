// Der Lohn: Beute, Erfahrung und der Sieg in der Zählung jedes Mitstreiters. Wer den Boss zuletzt traf, findet seine Beute am Boden; jeder andere
// würfelt seine eigene und bekommt sie gleich ins Inventar. Beim ersten eigenen Sieg kommt die sichere Zugabe dazu (loot_tables/entities/<name>.first).
import { world } from "@minecraft/server";
import { FIRST_KILLS } from "../../data/loot.js";
import { emit } from "../../core/bus.js";
import { hand } from "../../core/coins.js";
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { playerBook } from "../../core/store.js";
import { t, tell } from "../../core/text.js";
import { report } from "../../core/time.js";
import { leave } from "./keep.js";
import { near, owner } from "./party.js";
import { groundY } from "./space.js";

const FIRST = new Set(FIRST_KILLS);
const wins = playerBook("kaw:boss_wins", () => ({}));
/** Wie oft dieser Spieler diesen Boss schon besiegt hat. */
export const victories = (player, id) => wins.of(player)[id] ?? 0;

/** Würfelt eine Beutetabelle („entities/fire_mage“). */
export function roll(path) {
  try {
    const manager = world.getLootTableManager();
    const table = manager.getLootTable(path);
    return (table && manager.generateLootFromTable(table)) ?? [];
  } catch (error) {
    report(`Beute ${path}`, error);
    return [];
  }
}

/** Liegt es dort sicher? Fester Boden, keine Lava und kein Abgrund – auch nicht einen Schritt daneben, denn die Beute streut. */
function firm({ dimension }, at) {
  return [[0, 0], [1.4, 0], [-1.4, 0], [0, 1.4], [0, -1.4]].every(([a, c]) => {
    const p = { x: at.x + a, y: at.y, z: at.z + c }, y = groundY(dimension, p, 3, 8);
    return y !== undefined && !dimension.getBlock({ ...p, y: y + 0.1 })?.isLiquid;
  });
}
/** Ein sicherer Platz für Beute: fester Boden unter dem Boss, sonst beim nächsten Mitstreiter. */
export function refuge(boss, players = near(boss)) {
  if (boss.def.lootAt) return boss.def.lootAt(boss);
  const y = groundY(boss.dimension, boss.pos, 4, 40), under = y !== undefined && { x: boss.pos.x, y: y + 0.3, z: boss.pos.z };
  if (under && firm(boss, under)) return under;
  const friend = players.find(player => player.isValid && player.dimension.id === boss.dimension.id && player.isOnGround) ?? players[0];
  return friend?.location ?? boss.home ?? boss.pos;
}

function drop(dimension, stack, at) {
  const a = Math.random() * Math.PI * 2, r = Math.random() * 1.2;
  leave(dimension, stack, { x: at.x + Math.cos(a) * r, y: at.y, z: at.z + Math.sin(a) * r });
}

/** Gibt allen ihren Lohn und nennt die Spieler, die gewonnen haben: wer beim letzten Treffer dabei war oder jetzt da ist. */
export function reward(boss) {
  const { def, dimension, name } = boss;
  const players = everyone().filter(player => boss.victors?.has(player.id));
  for (const player of near(boss)) if (!players.some(p => p.id === player.id)) players.push(player);
  const victor = owner(boss.killer) ?? players[0];
  const at = refuge(boss, players);
  const path = def.loot === undefined ? `entities/${name}` : def.loot;
  const xp = def.xp ?? boss.body.xp ?? 0;
  if (!players.length && path) for (const stack of roll(path)) drop(dimension, stack, at);
  for (const player of players) {
    const book = wins.of(player);
    const count = (book[boss.id] = (book[boss.id] ?? 0) + 1);
    wins.touch(player);
    const stacks = path ? roll(path) : [];
    if (count === 1 && FIRST.has(name)) stacks.push(...roll(`entities/${name}.first`));
    if (def.extra) stacks.push(...(def.extra(boss, player, count) ?? []));
    if (player.id === victor?.id || !alive(player)) stacks.forEach(stack => drop(dimension, stack, at));
    else {
      stacks.forEach(stack => hand(player, stack));
      tell(player, "§6", t(stacks.length ? "message.kingdomsatwar.party.loot" : "message.kingdomsatwar.party.victory", boss.title));
    }
    emit("enemy_killed", { player, entity: boss.entity, id: boss.id, weapon: player.getComponent("minecraft:equippable")?.getEquipment("Mainhand"), boss: true, first: count === 1 });
  }
  for (let i = 0; xp && i < 8; i++) dimension.spawnXp({ x: at.x, y: at.y + 1, z: at.z }, Math.ceil(xp / 8));
  return players;
}
