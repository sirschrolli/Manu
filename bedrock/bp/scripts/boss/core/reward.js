// Der Lohn: Beute, Erfahrung und der Sieg in der Zählung jedes Mitstreiters. Wer den Boss zuletzt traf, findet seine Beute am Boden; jeder andere
// würfelt seine eigene und bekommt sie gleich ins Inventar. Beim ersten eigenen Sieg kommt die sichere Zugabe dazu (loot_tables/entities/<name>.first).
import { ItemStack, LootingEnchantFunction, world } from "@minecraft/server";
import { FIRST_KILLS } from "../../data/loot.js";
import { LUCKY } from "../../data/looting.js";
import { emit } from "../../core/bus.js";
import { hand } from "../../core/coins.js";
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { playerBook } from "../../core/store.js";
import { t, tell } from "../../core/text.js";
import { report } from "../../core/time.js";
import { leave } from "./keep.js";
import { barOf } from "./mettle.js";
import { LEVEL } from "../../data/hero.js";
import { near, owner } from "./party.js";
import { groundY } from "./space.js";

const FIRST = new Set(FIRST_KILLS);
const wins = playerBook("kaw:boss_wins", () => ({}));
/** Wie oft dieser Spieler diesen Boss schon besiegt hat. */
export const victories = (player, id) => wins.of(player)[id] ?? 0;

/** Die Plünderung an der Waffe, die er gerade führt. */
export const looting = player => player.getComponent("minecraft:equippable")?.getEquipment("Mainhand")?.getComponent("minecraft:enchantable")?.getEnchantment("looting")?.level ?? 0;
/** Würfelt eine Beutetabelle („entities/fire_mage“); `level`: die Plünderung dessen, der sie bekommt. Das Spiel lässt sie aus, wenn ein Script würfelt, auch mit der Waffe als
 *  zweitem Wert (gemessen). Darum kommt sie hier dazu wie in Java: Je Stufe gibt es bis zu so viele mehr, und Seltenes fällt öfter. */
export function roll(path, level = 0) {
  try {
    const manager = world.getLootTableManager(), table = manager.getLootTable(path);
    const loot = (table && manager.generateLootFromTable(table)) ?? [];
    return level && table ? plunder(loot, table, path.replace("entities/", ""), level) : loot;
  } catch (error) {
    report(`Beute ${path}`, error);
    return [];
  }
}
function plunder(loot, table, name, level) {
  // Fiel Seltenes noch nicht, bekommt es eine zweite Gelegenheit – zusammen so wahrscheinlich wie in Java (Anteil 0: Es kommt auch aus einem anderen Wurf, dann einfach dazu)
  for (const [id, chance, more] of LUCKY[name] ?? []) {
    if (!(chance && loot.some(one => one.typeId === id)) && Math.random() < more * level / (1 - chance)) loot.push(new ItemStack(id));
  }
  for (const { entries, conditions } of table.pools) {
    for (const { name: item, functions, conditions: own } of entries) {
      const range = functions?.find(one => one instanceof LootingEnchantFunction)?.count;
      if (!range || !item) continue;
      const more = Math.round(level * (range.min + Math.random() * (range.max - range.min))), stack = loot.find(one => one.typeId === item.id);
      if (stack) stack.amount = Math.min(stack.maxAmount, stack.amount + more);
      else if (more && entries.length === 1 && !conditions?.length && !own?.length) loot.push(new ItemStack(item.id, more));     // null gewürfelt: Auch dann kommt in Java welche dazu
    }
  }
  return loot;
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

/** Anteil an der Heldenerfahrung wie in Java (BossParty.honour): ganz, wenn ein Spieler ihn fällte oder er ihn selbst getroffen hat (seit 1.1.2), sonst ein Viertel, wenn es ein Soldat oder
 *  Drache war, und keiner, wenn es niemand war (Gift, Feuer). */
const shareOf = ({ fell, fighters }, player) => (fell === "player" || fighters?.has(player.id) ? 1 : fell === "follower" ? LEVEL.FOLLOWER_SHARE : 0);

/** Gibt allen ihren Lohn und nennt die Spieler, die gewonnen haben: wer beim letzten Treffer dabei war oder jetzt da ist. */
export function reward(boss) {
  const { def, dimension, name } = boss, life = barOf(boss);
  const players = everyone().filter(player => boss.victors?.has(player.id));
  for (const player of near(boss)) if (!players.some(p => p.id === player.id)) players.push(player);
  const victor = owner(boss.killer) ?? players.find(player => player.id === boss.slayer) ?? players[0];
  // Mini-Bosse sind in Java keine Gruppenbosse: Sieg und Beute hat, wer zuletzt traf (und seine Gruppe den Anteil, den sie bei jedem Monster hat). Wer sonst noch selbst traf, hat wie bei
  // jedem Monster mitgekämpft (core/credit.js)
  const others = def.solo && victor ? players.filter(player => player.id !== victor.id && boss.fighters?.has(player.id)) : [];
  if (def.solo && victor) players.splice(0, players.length, victor);
  const at = refuge(boss, players);
  const path = def.loot === undefined ? `entities/${name}` : def.loot;
  const xp = def.xp ?? boss.body.xp ?? 0;
  if (!players.length && path) for (const stack of roll(path)) drop(dimension, stack, at);
  for (const player of players) {
    const book = wins.of(player);
    const count = (book[boss.id] = (book[boss.id] ?? 0) + 1);
    wins.touch(player);
    const stacks = path ? roll(path, looting(player)) : [];
    if (count === 1 && FIRST.has(name)) stacks.push(...roll(`entities/${name}.first`));
    if (def.extra) stacks.push(...(def.extra(boss, player, count) ?? []));
    if (player.id === victor?.id || !alive(player)) stacks.forEach(stack => drop(dimension, stack, at));
    else {
      stacks.forEach(stack => hand(player, stack));
      tell(player, "§6", t(stacks.length ? "message.kingdomsatwar.party.loot" : "message.kingdomsatwar.party.victory", boss.title));
    }
    emit("enemy_killed", { player, entity: boss.entity, id: boss.id, weapon: player.getComponent("minecraft:equippable")?.getEquipment("Mainhand"),
      drops: player.id === victor?.id ? stacks : [], boss: !def.solo, solo: def.solo, others, first: count === 1, life, share: shareOf(boss, player) });
  }
  if (others.length) emit("enemy_fought", { players: others, entity: boss.entity, id: boss.id, life, killer: victor });
  for (let i = 0; xp && i < 8; i++) dimension.spawnXp({ x: at.x, y: at.y + 1, z: at.z }, Math.ceil(xp / 8));
  return players;
}
