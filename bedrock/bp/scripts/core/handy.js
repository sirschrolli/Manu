// Blöcke, an denen die Hand selbst etwas tut, solange man sich nicht duckt: Truhen, Türen, Hebel, Werkbänke und alles, was in der Mod auf Antippen hört. Wer mit einem Stein oder einer Fackel in
// der Hand eine Truhe antippt, will sie öffnen und nichts daransetzen. Wo Bauen verboten ist, gilt das Verbot darum nur für alles andere (Java verbietet dort nur den Gegenstand:
// `setUseItem(FALSE)`) – `cancel` nähme hier beides, und die Truhe bliebe mit einem „Hier lässt sich nichts bauen“ zu.
import { usable } from "./components.js";

// (die der Mod hören über ihren Baustein; nur die in der letzten Zeile hören auf das Ereignis der Welt)
const HANDY = new RegExp(["chest", "shulker_box", "barrel", "lever", "_button", "(?<!:iron|:temple)_door", "(?<!:iron_)trapdoor", "fence_gate", "(crafting|enchanting|cartography|smithing)_table", "furnace", "smoker",
  "anvil", "grindstone", "stonecutter_block", ":loom", ":bell", "lectern", "noteblock", "brewing_stand", "decorated_pot",
  "sacrifice_altar", "revive_shrine", "wishing_well", "_mirror"].map(end => `${end}$`).join("|"));
/** Hört dieser Block auf ihn, mit `stack` in der Hand? An einem Kessel tut nur ein Eimer etwas; an Bücherregal, Blumentopf und Glockenblume setzte man bloß seinen Stein. */
export const handy = (player, block, stack) => !player.isSneaking && (HANDY.test(block.typeId) || block.typeId === "minecraft:cauldron" && /bucket$/.test(stack?.typeId ?? "") || usable(block));
