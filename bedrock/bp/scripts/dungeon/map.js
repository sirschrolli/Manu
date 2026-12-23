// Der Segen „Kartograph“: Wer den Dungeon betritt, findet eine Karte in seinem Gepäck. Antippen öffnet sie: die ganze Ebene, auf der man steht, Raum für
// Raum – Gänge schmal, Fallenräume orange, Schatzkammern golden, die Halle des Wächters rot mit einem Kreuz. Verborgene Kammern zeigt auch sie nicht. Sie
// gehört zum Dungeon: Beim Hinausgehen bleibt sie zurück. (Die Karten von Minecraft kann ein Script nicht bemalen, darum ist sie ein Fenster.)
import { ItemStack, world } from "@minecraft/server";
import { sound } from "../core/fx.js";
import { list } from "../core/menu.js";
import { join, lines, t } from "../core/text.js";
import { guard } from "../core/time.js";
import { bane } from "./banes.js";
import { SIGNS } from "./generated/map.js";
import { DungeonPlan_Kind as Kind, DungeonPlan_Link as Link, DungeonRealm } from "./generated/plan.js";
import { Direction } from "./java.js";
import { slotsOf } from "./passage.js";
import { dungeonOf } from "./record.js";

export const CHART = "kingdomsatwar:dungeon_chart";
const NOTE = "kaw:dungeon";
/** Raumart -> Farbe */
const COLORS = new Map([[Kind.START, "§a"], [Kind.LANDING, "§a"], [Kind.STAIRS, "§b"], [Kind.TRAP, "§v"], [Kind.TREASURE, "§p"], [Kind.VAULT, "§p"], [Kind.LAIR, "§c"], [Kind.BOSS, "§c"], [Kind.MIRROR, "§7"], [Kind.SHRINE, "§d"],
  [Kind.DARK, "§8"], [Kind.LIBRARY, "§n"], [Kind.ALTAR, "§4"], [Kind.WELL, "§9"]]);
const FLOOR = "§h", SIDES = [Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST];
const visible = room => (room && room.kind !== Kind.SECRET ? room : undefined);

/** Die Zeilen der Karte einer Ebene; `people`: { „i j“ -> Farbe } – wer wo steht. */
export function draw(plan, floor, people = {}) {
  const at = (i, j) => visible(plan.roomAt(floor, i, j)), rooms = plan.rooms().filter(room => room.floor === floor && visible(room)), lair = plan.lair(floor);
  const i0 = Math.min(...rooms.map(r => r.i0)), i1 = Math.max(...rooms.map(r => r.i1)), j0 = Math.min(...rooms.map(r => r.j0)), j1 = Math.max(...rooms.map(r => r.j1)), rows = [];
  for (let j = j0; j <= j1; j++) {
    let line = "", color = "";
    for (let i = i0; i <= i1; i++) {
      const room = at(i, j), who = people[`${i} ${j}`];
      let sign = SIGNS.nothing, tint = FLOOR;
      if (room) {
        const shape = SIDES.reduce((n, side) => {
          const next = at(i + side.x, j + side.z), link = next && next !== room ? plan.link(floor, i, j, side) : undefined;
          return n * 3 + (next === room ? 2 : link !== undefined && link !== null && link !== Link.SECRET ? 1 : 0);
        }, 0), narrow = room.kind === Kind.PASSAGE;
        tint = who ?? COLORS.get(room.kind) ?? FLOOR;
        sign = (who ? SIGNS[narrow ? "path" : "here"] : room === lair ? SIGNS.goal : SIGNS[narrow ? "passage" : "room"])[shape] ?? SIGNS.room[shape];
      }
      if (tint !== color) line += color = tint;
      line += sign;
    }
    rows.push(line);
  }
  return rows;
}
/** Eine Farbe und was sie heißt. */
const legend = (color, key) => join(color, SIGNS.room[0], " §r", t(`kaw.dungeon.map.${key}`));

/** Rollt die Karte auf: die Ebene, auf der er steht, mit ihm und seinen Gefährten. */
export async function unroll(player) {
  const dungeon = dungeonOf(player), floor = dungeon ? Math.min(dungeon.floorOf(player.location), dungeon.plan.floors - 1) : -1;
  if (floor < 0) return;
  const people = {};
  for (const other of dungeon.people) {
    if (dungeon.floorOf(other.location) !== floor || other.getGameMode() === "Spectator") continue;
    const cell = DungeonRealm.cell(dungeon.index, other.location.x, other.location.z);
    if (cell && (other.id === player.id || !people[`${cell[0]} ${cell[1]}`])) people[`${cell[0]} ${cell[1]}`] = other.id === player.id ? "§f" : "§e";
  }
  sound(player.dimension, "BOOK_PAGE_TURN", player.location, { volume: 0.8 });
  const { plan } = dungeon, body = lines(t("kaw.dungeon.map.floor", floor + 1, plan.floors), "", ...draw(plan, floor, people), "",
    join(legend("§f", "you"), "  ", legend("§e", "mates")), join(legend("§c", "lair"), "  ", legend("§p", "treasure")), join(legend("§v", "traps"), "  ", legend("§b", "stairs")));
  await list(player, { title: t("item.kingdomsatwar.dungeon_map", dungeon.name), body, entries: [{ text: t("kaw.map.close"), run: () => undefined }] });
}
world.afterEvents.itemUse.subscribe(guard("Dungeonkarte", ({ source, itemStack }) => {
  if (itemStack?.typeId === CHART) unroll(source);
}));

/** Nimmt ihm alle Karten (nur die eines Dungeons gelten hier, darum genügt die Kennung). */
function collect(player) {
  for (const slot of slotsOf(player)) if (slot.hasItem() && slot.typeId === CHART) slot.setItem(undefined);
}
// (wirft er sie weg, kommt bei diesem Besuch keine neue; nach einem Neuladen der Welt hat er sie noch)
bane("CARTOGRAPHER", {
  enter({ player, dungeon }) {
    const given = dungeon.data.charts ??= [];
    if ([...slotsOf(player)].some(slot => slot.hasItem() && slot.typeId === CHART) || given.includes(player.id)) return;
    given.push(player.id);
    dungeon.save();
    const stack = new ItemStack(CHART);
    stack.setDynamicProperty?.(NOTE, dungeon.index);
    const rest = player.getComponent("minecraft:inventory").container.addItem(stack);
    if (rest) player.dimension.spawnItem(rest, player.location);
  },
  leave({ player, dungeon }) {
    dungeon.data.charts = (dungeon.data.charts ?? []).filter(id => id !== player.id);
    if (player.isValid) collect(player);
  },
});
