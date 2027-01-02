// Die Karte der Reiche als Menü: oben ein Bild des Landes ringsum (ein Zeichen je 80 Blöcke, in den Farben der Wappen), darunter die Reiche mit Richtung,
// Entfernung und wie man zu ihnen steht. Antippen zeigt alles über ein Reich – und erklärt ihm, wenn es sein muss, den Krieg.
import { menuEntry } from "../../core/hub.js";
import { confirm, drawn, list } from "../../core/menu.js";
import { join, lines, t } from "../../core/text.js";
import { TILES } from "../../data/war.js";
import { allTowns, townOf } from "../links.js";
import { direction, octant, rough } from "../compass.js";
import { announceWar } from "./warriors.js";
import { declareWar, garrisonOf, losses, standing, tributePerDay } from "./diplomacy.js";
import { price as money } from "../../core/coins.js";
import { summary } from "./envoy.js";
import { landAt, morgen, realmsSeen, stonesOf } from "./land.js";
import { openLords } from "./lordwindows.js";
import { colored, fullName, greatRealms, realmAt, realmsAround, ruler, seatOf, traits } from "./realms.js";
import { conqueror, isConquered, isLordless } from "./state.js";

const STEP = 80, WIDE = 8, HIGH = 5;
const ARROWS = ["↑", "↗", "→", "↘", "↓", "↙", "←", "↖"];
/** Die Farben der Reiche, für die Karte gedämpft: Grell nebeneinander sähen sie aus wie buntes Karopapier. */
const MATT = { "§1": "§t", "§2": "§q", "§3": "§s", "§4": "§m", "§5": "§u", "§6": "§p", "§7": "§h", "§8": "§j", "§9": "§t", "§c": "§n", "§e": "§g" };
const COLOR = { war: "§c", peace: "§f", trade: "§e", alliance: "§a", conquered: "§6" };
export const standingName = state => join(COLOR[state], t(`gui.kingdomsatwar.envoy.standing.${state}`), "§r");

/** Das Land ringsum als Zeilen aus farbigen Zeichen. */
export function drawing(player) {
  const { x, z } = player.location, rows = [], cx = Math.floor(x / STEP), cz = Math.floor(z / STEP), seats = new Map(realmsAround(x, z, STEP * (WIDE + 2) * 1.5).map(r => [`${Math.floor(seatOf(r).x / STEP)},${Math.floor(seatOf(r).z / STEP)}`, r]));
  for (let j = -HIGH; j <= HIGH; j++) {
    let row = "", last = "";
    for (let i = -WIDE; i <= WIDE; i++) {
      const gx = cx + i, gz = cz + j, at = { x: (gx + 0.5) * STEP, z: (gz + 0.5) * STEP }, realm = realmAt(at.x, at.z), seat = seats.get(`${gx},${gz}`), land = landAt("minecraft:overworld", at);
      const color = !i && !j ? "§f" : land ? "§b" : MATT[realm?.color] ?? realm?.color ?? "§j", tile = !i && !j ? TILES.you : seat ? TILES.castle : land ? TILES.town : TILES.land;
      if (color !== last) row += (last = color);
      row += tile;
    }
    rows.push(row + "§r");
  }
  return rows;
}
const far = (player, realm) => {
  const { x, z } = seatOf(realm), dx = x - player.location.x, dz = z - player.location.z;
  return `${ARROWS[octant(dx, dz)]} ${rough(dx, dz)}`;
};
export function openMap(player) {
  const over = player.dimension.id === "minecraft:overworld", seen = realmsSeen(player), { x, z } = player.location, here = over && realmAt(x, z), mine = townOf(player.id);
  const near = over ? realmsAround(x, z, 2200) : [], known = realm => realm.great || seen.includes(realm.id), all = [...near.filter(known), ...greatRealms().filter(r => !near.includes(r))];
  const body = over ? [here ? join(t("kaw.war.map.here"), " ", known(here) ? colored(here) : t("kaw.war.map.unknown")) : undefined, t("kaw.war.map.scale", STEP)].filter(Boolean) : [t("kaw.war.map.elsewhere")];
  if (mine && stonesOf(mine).length) body.push(join("§b", t("kaw.war.map.land", mine.name, morgen(mine)), "§r"));
  return list(player, {
    title: t("kaw.war.realms"), chart: over ? lines(...drawing(player)) : undefined, body: lines(...body),
    entries: [
      ...all.map(realm => ({ text: fullName(realm), info: join(over ? `${far(player, realm)} · ` : "", standingName(standing(realm, player.id))), icon: realm.icon, run: () => openRealm(player, realm) })),
      allTowns().length > 1 && { text: t("gui.kingdomsatwar.town.realms.title"), icon: "textures/kaw/item/command_baton", run: () => openLords(player, () => openMap(player)) },
    ],
  });
}
export function openRealm(player, realm) {
  const state = standing(realm, player.id), all = garrisonOf(realm).length, back = () => openMap(player), dx = seatOf(realm).x - player.location.x, dz = seatOf(realm).z - player.location.z;
  const body = [
    drawn(player) ? undefined : join(realm.sign, " ", colored(realm)), isLordless(realm.id) ? join("§7", t(isConquered(realm.id) ? "realm.kingdomsatwar.discover.conquered" : "realm.kingdomsatwar.discover.leaderless"), "§r") : t("realm.kingdomsatwar.discover.ruler", ruler(realm)),
    traits(realm), join("  §a+ §7", t(`realm.kingdomsatwar.trait.${realm.strength}.desc`), "§r"), join("  §c- §7", t(`realm.kingdomsatwar.trait.${realm.weakness}.desc`), "§r"), "",
    t(`kaw.war.seat.${realm.seat}`, all), player.dimension.id === "minecraft:overworld" ? t("kaw.war.map.seat_at", rough(dx, dz), direction(dx, dz)) : undefined, losses(realm) ? join("§c", t("kaw.war.map.losses", Math.round(losses(realm) * 100)), "§r") : undefined, "", ...summary(player, realm),
    conqueror(realm.id) === player.id ? join("§6", t("kaw.war.map.tribute", money(tributePerDay(realm) * 2)), "§r") : undefined,
  ].filter(line => line !== undefined);
  return list(player, {
    title: fullName(realm), picture: realm.icon, body: lines(...body),                  // (neben dem Text hängt sein Wappen)
    entries: [
      !["war", "conquered"].includes(state) && {
        text: join("§4", t("kaw.war.declare")), icon: "textures/items/iron_sword",
        run: async () => {
          if (!await confirm(player, { title: fullName(realm), body: t("kaw.war.declare.ask", fullName(realm)), yes: t("kaw.war.declare"), no: t("kaw.war.back") })) return openRealm(player, realm);
          announceWar(player, realm, declareWar(realm, player.id));
          return undefined;
        },
      },
      { text: t("kaw.war.back"), run: back },
    ],
  });
}
menuEntry({ order: 30, text: t("kaw.war.realms"), icon: "textures/items/map_filled", show: () => true, run: openMap });
