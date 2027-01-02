// Herz- und Manakristalle (hero/Crystals, CrystalItem der Java-Mod): Wer einen benutzt, hat für immer ein halbes Herz oder zehn Mana mehr, höchstens
// fünfzig von jeder Sorte. Sie wachsen selten in Höhlen, liegen in Truhen, und mancher Boss hinterlässt einen. Was aufgenommen ist, bleibt auch nach
// dem Tod. (Halbe Herzen zeigt Bedrock nicht: Es zeigt ganze Herzenpaare, und dazwischen tut jeder Treffer etwas weniger weh, siehe core/stats.js.)
import { GameMode } from "@minecraft/server";
import { wave } from "../core/arm.js";
import { heal } from "../core/combat.js";
import { addMana, maxMana } from "../core/mana.js";
import { onUse } from "../core/press.js";
import { onJoin, setStats } from "../core/stats.js";
import { actionbar, t } from "../core/text.js";
import { guard, later, soon } from "../core/time.js";
import { CRYSTAL } from "../data/hero.js";
import { body as vitals } from "./hud.js";
import { body, cloud, dust, sound, spiral } from "./light.js";
import { hero, saveNow } from "./state.js";

const KINDS = { "kingdomsatwar:heart_crystal": "heart", "kingdomsatwar:mana_crystal": "mana" };
const COLORS = { heart: 0xFF3B5C, mana: 0x4FA8FF };

function refresh(player) {
  const { heart, mana } = hero(player).crystals;
  setStats(player, "kristalle", { ...(heart ? { health: heart * CRYSTAL.HEALTH_PER_HEART } : {}), ...(mana ? { mana: mana * CRYSTAL.MANA_PER_CRYSTAL } : {}) });
}
onJoin(refresh);

/** Setzt die Zahl der Kristalle (Spielleiter, Proben). */
export function setCrystals(player, kind, count) {
  hero(player).crystals[kind] = Math.max(0, Math.min(CRYSTAL.MAX, count));
  saveNow(player);
  refresh(player);
}
/** Nimmt einen Kristall auf. `false`: Er hat schon alle dieser Sorte. */
export function absorb(player, kind) {
  const have = hero(player).crystals[kind];
  if (have >= CRYSTAL.MAX) return false;
  setCrystals(player, kind, have + 1);
  if (kind === "heart") later(2, () => player.isValid && heal(player, CRYSTAL.HEALTH_PER_HEART, { plain: true }), "Herzkristall");
  else addMana(player, CRYSTAL.MANA_PER_CRYSTAL);
  return true;
}

/** Eine Spirale feiner Funken; über ihm steigen Herzen auf oder fliegen Zauberzeichen in ihn hinein. */
function celebrate(player, kind) {
  const { dimension, location: at } = player, heart = kind === "heart", top = { x: at.x, y: at.y + 2.2, z: at.z };
  sound(dimension, "block.amethyst_block.resonate", at, { volume: 1.2, pitch: heart ? 0.7 : 1.1 });
  sound(dimension, heart ? "block.beacon.power_select" : "block.enchantment_table.use", at, { pitch: heart ? 1.4 : 1 });
  spiral(dimension, at, COLORS[kind], 1.25);
  dust(dimension, body(player, 0.5), COLORS[kind], 14, { x: 0.6, y: 0.7, z: 0.6 }, 0.8);
  if (heart) cloud(dimension, "heart", top, 6, { x: 0.45, y: 0.15, z: 0.45 }, 0.02);
  else {
    cloud(dimension, "enchant", body(player, 0.65), 30, { x: 0.4, y: 0.5, z: 0.4 }, 0.9);
    cloud(dimension, "glow", top, 6, { x: 0.45, y: 0.15, z: 0.45 }, 0.01);
  }
}
/** „10½“ */
const hearts = points => (Math.round(points) % 2 ? `${Math.floor(points / 2)}½` : String(Math.round(points) / 2));

onUse(guard("Kristall", ({ source: player, itemStack }) => {
  const kind = KINDS[itemStack.typeId], slot = player.selectedSlotIndex;
  if (!kind) return;
  soon(() => {
    const bag = player.isValid && player.getComponent("minecraft:inventory").container, stack = bag && bag.getItem(slot);
    if (stack?.typeId !== itemStack.typeId) return;
    if (!absorb(player, kind)) return void actionbar(player, "§7", t(`message.kingdomsatwar.crystal.${kind}.full`, CRYSTAL.MAX));
    if (player.getGameMode() !== GameMode.Creative) {
      if (stack.amount > 1) {
        stack.amount--;
        bag.setItem(slot, stack);
      } else bag.setItem(slot, undefined);
    }
    wave(player);
    celebrate(player, kind);
    const count = hero(player).crystals[kind];
    actionbar(player, kind === "heart" ? "§c" : "§b", t(`message.kingdomsatwar.crystal.${kind}.absorbed`, kind === "heart" ? hearts(vitals(player).max) : Math.round(maxMana(player)), count, CRYSTAL.MAX));
  }, "Kristall");
}));
