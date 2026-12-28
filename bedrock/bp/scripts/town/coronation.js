// Die Krönung: Wer Nyxar besiegt hat, eine Stadt regiert, legendär ist und einen Thronsaal hat, setzt sich mit der Königskrone auf den eigenen
// Thron – dann läuten die Glocken, die Bürger versammeln sich, Feuerwerk steigt auf, und er ist gekrönt.
import { system } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { emit, on } from "../core/bus.js";
import { particle, sound } from "../core/fx.js";
import { bodyOf } from "../core/mind.js";
import { actionbar, join, t, tell, title } from "../core/text.js";
import { report } from "../core/time.js";
import { walkTo } from "../core/walk.js";
import { firework } from "../events/festival.js";
import { citizensOf } from "./citizens.js";
import { spot, planOf } from "./plans.js";
import { addReputation, points, rankOf, standingOf, touchStanding } from "./reputation.js";
import { having, ownTown, save, tier } from "./state.js";
import { CITY, GAIN, RANKS } from "./types.js";

const LENGTH = 220, CROWN = "kingdomsatwar:gemstone_crown", THRONE = "kingdomsatwar:throne";

on("boss_defeated", ({ id, players = [] }) => {
  if (!/shadow_dragon|nyxar/.test(String(id))) return;
  for (const player of players) if (player.isValid) standingOf(player).nyxar = true, touchStanding(player);
});

/** Was zur Krönung noch fehlt: fünfmal wahr oder falsch (Texte: gui.kingdomsatwar.town.crown.0 … 4). */
export const crown = (player, town) => [
  !!standingOf(player).nyxar,
  tier(town) === CITY,
  rankOf(points(player)) === RANKS.length - 1,
  having(town, "throne_hall").length > 0,
  player.getComponent("minecraft:equippable")?.getEquipment("Head")?.typeId === CROWN,
];

const running = new Set();
const isOwnThrone = (town, dimension, at) => town.dim === dimension.id && having(town, "throne_hall").some(b => planOf(b).marks.some(mark => {
  const p = spot(b, mark);
  return p.x === at.x && p.y === at.y && p.z === at.z;
}));

/** Der Spieler setzt sich auf einen Thron (angetippt, oder ein anderes Thema meldet „sat“). */
export function sit(player, at) {
  const town = ownTown(player.id);
  if (!town || !isOwnThrone(town, player.dimension, at) || running.has(player.id)) return;
  if (town.crowned) return void actionbar(player, "§6", t("message.kingdomsatwar.crown.already", t(`message.kingdomsatwar.crown.${town.queen ? "queen" : "king"}`), town.name));
  const steps = crown(player, town);
  if (!steps.every(Boolean)) {
    tell(player, "§6", t("message.kingdomsatwar.crown.missing"));
    steps.forEach((ok, i) => tell(player, ok ? "§a ✔ §7" : "§c ✘ §f", t(`gui.kingdomsatwar.town.crown.${i}`)));
    return;
  }
  running.add(player.id);
  tell(player, "§6", t("message.kingdomsatwar.crown.begins"));
  ceremony(player, town, at).catch(error => report("Krönung", error)).finally(() => running.delete(player.id));
}
// (nur, wer wirklich sitzt: Das Antippen selbst zu fragen sagte einem echten Spieler alles zweimal, was ihm zur Krönung noch fehlt)
on("sat", ({ player, block, id }) => id === THRONE && sit(player, { ...block.location }));

/** Die Farben der Raketen, je zwei. */
const COLORS = [[0xf2c23a, 0xffffff], [0xc0392b, 0xf2c23a], [0x2e5cb8, 0xffffff], [0x8e44ad, 0xf2c23a]];
async function ceremony(player, town, at) {
  const { dimension } = player, throne = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, seated = () => !!player.getComponent("minecraft:riding"), sat = seated();
  gather(town, at);
  for (let i = 0; i < LENGTH; i++) {
    // (wer vorher aufsteht, wird nicht gekrönt)
    if (!player.isValid || Math.hypot(player.location.x - throne.x, player.location.z - throne.z) > 2.5 || sat && !seated()) {
      if (player.isValid) tell(player, "§c", t("message.kingdomsatwar.crown.aborted"));
      return;
    }
    // goldenes Licht steigt in Spiralen um den Thron auf
    const a = i * 0.35, r = 2.2 - Math.min(1.6, i / 140);
    particle(dimension, "end_rod", { x: throne.x + Math.cos(a) * r, y: throne.y + 0.2 + (i % 60) / 20, z: throne.z + Math.sin(a) * r });
    particle(dimension, "wax_on", { x: throne.x - Math.cos(a) * r, y: throne.y + 0.4 + (i % 40) / 16, z: throne.z - Math.sin(a) * r });
    if (i % 40 === 0 && i <= 160) sound(dimension, "BELL_BLOCK", at, { volume: 2, pitch: 0.8 + i / 400 });
    if (i === 60 || i === 90) sound(dimension, "NOTE_BLOCK_BELL", at, { volume: 1.5 }), sound(dimension, "NOTE_BLOCK_CHIME", at, { volume: 1.5, pitch: 1.5 });
    if (i >= 120 && i % 12 === 0 && i <= 200) {
      const x = throne.x + Math.cos(i * 0.9) * 8, z = throne.z + Math.sin(i * 0.9) * 8, top = dimension.getTopmostBlock({ x, z });
      if (top) firework(dimension, { x, y: top.y + 1.5, z }, COLORS[i / 12 % COLORS.length], 20);
    }
    if (i === 150) coronate(player, town, throne);
    await system.waitTicks(1);
  }
}

function coronate(player, town, throne) {
  town.crowned = true;
  save();
  addReputation(player, GAIN.crown);
  emit("crowned", { player, town: town.id });
  for (const other of everyone()) {
    title(other, join("§6", t(`message.kingdomsatwar.crown.${town.queen ? "title_queen" : "title"}`)), t("message.kingdomsatwar.crown.subtitle", player.name, town.name), { fadeIn: 20, stay: 100, fadeOut: 30 });
    tell(other, "§6", t(`message.kingdomsatwar.crown.${town.queen ? "announce_queen" : "announce"}`, player.name, town.name));
  }
  sound(player.dimension, "UI_TOAST_CHALLENGE_COMPLETE", throne, { volume: 1.2 });
  particle(player.dimension, "totem_of_undying", { ...player.location, y: player.location.y + 1.6 }, { count: 80, spread: { x: 0.6, y: 0.8, z: 0.6 }, speed: 0.4 });
  tell(player, "§e", t("message.kingdomsatwar.crown.free"));
}

/** Die Bürger stellen sich in Reihen vor den Thron. */
function gather(town, at) {
  const hall = having(town, "throne_hall")[0];
  citizensOf(town).filter(b => Math.hypot(b.entity.location.x - at.x, b.entity.location.z - at.z) < 96).slice(0, 24).forEach((body, i) => {
    const col = i % 4, place = spot(hall, [col < 2 ? -2 - col : col, 1, 3 - Math.floor(i / 4) * 2]), to = { x: place.x + 0.5, y: place.y, z: place.z + 0.5 };
    body.ceremony = system.currentTick + LENGTH;
    body.ceremonySpot = to;
    walkTo(bodyOf(body.entity)?.entity ?? body.entity, to);
  });
}
