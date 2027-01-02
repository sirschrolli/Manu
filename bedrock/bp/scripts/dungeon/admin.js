// Für Spielleiter (Hauptmenü → Spielleiter → Dungeon betreten): ein Dungeon jeder Art und Stufe auf Knopfdruck, wenn man will mit einem bestimmten
// Fluch; wer schon in einem steht, springt darin zum Wächter, eine Ebene tiefer oder in die Schatzkammer und erfährt, welche Flüche gelten.
import { adminEntry, openAdmin } from "../core/admin.js";
import { list } from "../core/menu.js";
import { join, t, tell } from "../core/text.js";
import { prepare, prepareRoom } from "./construction.js";
import { DungeonBane } from "./generated/bane.js";
import { DungeonPlan_Kind as Kind, DungeonRealm } from "./generated/plan.js";
import { leave, travel } from "./passage.js";
import { create, dungeonOf } from "./record.js";
import { entryOf } from "./realm.js";
import { THEMES } from "./theme.js";

const key = (name, ...args) => t(`kaw.dungeon.admin.${name}`, ...args);
const icon = name => `textures/kaw/item/${name}`;
const TROPHY = { crypt: "crypt_king_trophy", forge: "rune_warden_trophy", ice: "troll_father_trophy", sunken: "ghost_captain_trophy", tomb: "sand_pharaoh_trophy", nest: "spider_queen_trophy", fungal: "mycelium_mother_trophy", clockwork: "clockmaker_trophy" };
const baneName = bane => t(`dungeon.kingdomsatwar.bane.${bane.id()}`);

/** Ein neuer Dungeon dieser Art; heim geht es dorthin, wo er jetzt steht. */
export function start(player, theme, stage, banes) {
  const { x, y, z } = player.location, dungeon = create({ theme, seed: Math.floor(Math.random() * 0x7fffffff), stage, banes });
  travel(player, dungeon, { d: player.dimension.id, x, y, z, yaw: player.getRotation().y });
  return dungeon;
}

const chooseStage = (player, theme) => list(player, {
  title: theme.title, body: key("stage"),
  entries: [
    ...[0, 1, 2, 3].map(stage => ({ text: join(t("screen.kingdomsatwar.dungeon_master.stage", stage), " – ", t(`screen.kingdomsatwar.dungeon_master.stage.${stage}`)), icon: icon("master_die"), run: () => void start(player, theme, stage) })),
    { text: key("bane"), icon: icon("return_scroll"), run: () => chooseBane(player, theme) },
    { text: key("back"), run: openDungeons },
  ],
});
const chooseBane = (player, theme) => list(player, {
  title: key("bane"), body: key("bane.body"),
  entries: [
    ...DungeonBane.values().map(bane => ({ text: join(bane.curse() ? "§4" : "§2", baneName(bane)), info: t(`dungeon.kingdomsatwar.bane.${bane.id()}.desc`), run: () => void start(player, theme, 0, [bane]) })),
    { text: key("back"), run: () => chooseStage(player, theme) },
  ],
});

// ------------------------------------------------------------------------------------------------ schon darin
/** Springt vor die Tür eines Raums (oder in seine Mitte); er und seine Nachbarn entstehen vorher. */
async function jump(player, dungeon, room, at) {
  tell(player, "§7", key("wait"));
  await prepareRoom(dungeon, room, () => {
    if (player.isValid && dungeon.contains(player)) player.teleport(at, { keepVelocity: false });
  });
}
function inside(player, dungeon) {
  const { plan } = dungeon, floor = Math.max(0, Math.min(plan.floors - 1, dungeon.floorOf(player.location))), door = plan.bossDoor(floor), lair = plan.lair(floor), vault = plan.first(Kind.VAULT);
  const centre = room => {
    const { x, y, z } = DungeonRealm.cellCenter(dungeon.index, room.floor, room.i0, room.j0);
    return { x: x + 0.5, y, z: z + 0.5 };
  };
  const entries = [];
  if (door && lair) {
    // (das Feld vor dem Tor, das hineinführt)
    const { x, y, z } = DungeonRealm.cellCenter(dungeon.index, floor, door.i, door.j);
    entries.push({ text: key("guardian", floor + 1), icon: icon("dungeon_warden_helmet"), run: () => jump(player, dungeon, plan.roomAt(floor, door.i, door.j), { x: x + 0.5 + door.dir.x * 3, y, z: z + 0.5 + door.dir.z * 3 }) });
  }
  if (floor < plan.floors - 1) {
    entries.push({ text: key("deeper", floor + 2), icon: icon("depth_compass_16"), run: async () => {
      tell(player, "§7", key("wait"));
      await prepare(dungeon, floor + 1, () => player.isValid && dungeon.contains(player) && player.teleport(entryOf(dungeon, floor + 1), { keepVelocity: false }));
    } });
  }
  if (vault) entries.push({ text: key("vault"), icon: icon("vault_key"), run: () => jump(player, dungeon, vault, centre(vault)) });
  entries.push({ text: key("home"), icon: icon("return_scroll"), run: () => void leave(player) });
  return entries;
}
/** Was gerade gilt: „Gläserne Knochen, Horde“. */
const banesOf = dungeon => join(...dungeon.banes.flatMap((bane, i) => [i ? "§7, " : "", bane.curse() ? "§c" : "§a", baneName(bane)]));

export const openDungeons = player => {
  const dungeon = dungeonOf(player);
  return list(player, {
    title: key("title"),
    body: dungeon ? join(dungeon.name, "\n", key("here", dungeon.plan.floors, dungeon.mastery), "\n", banesOf(dungeon)) : key("body"),
    entries: [
      ...(dungeon ? [...inside(player, dungeon), { divider: true }] : []),
      ...THEMES.map(theme => ({ text: theme.title, icon: icon(TROPHY[theme.id()]), run: () => chooseStage(player, theme) })),
      { text: key("back"), run: openAdmin },
    ],
  });
};
adminEntry({ order: 35, text: key("title"), icon: icon("dungeon_gate"), run: openDungeons });
