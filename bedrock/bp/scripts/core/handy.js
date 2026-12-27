// Blöcke, an denen die Hand selbst etwas tut, solange man sich nicht duckt: Truhen, Türen, Hebel, Werkbänke und alles, was in der Mod auf Antippen hört. Wer mit einem Stein oder einer Fackel in
// der Hand eine Truhe antippt, will sie öffnen und nichts daransetzen. Wo Bauen verboten ist, gilt das Verbot darum nur für alles andere (Java verbietet dort nur den Gegenstand:
// `setUseItem(FALSE)`) – `cancel` nähme hier beides, und die Truhe bliebe mit einem „Hier lässt sich nichts bauen“ zu.
import { usable } from "./components.js";

const HANDY = new RegExp(["chest", "shulker_box", "barrel", "lever", "_button", "(?<!:iron)_door", "(?<!:iron_)trapdoor", "fence_gate", "_table", "furnace", "smoker", "anvil", "grindstone", "stonecutter_block", "loom",
  "bell", "lectern", "altar", "shrine", "well", "book", "sconce", "idol", "symbol_stone", "mirror", "shelf", "jukebox", "noteblock", "cauldron", "brewing_stand", "pot"].map(end => `${end}$`).join("|"));
export const handy = (player, block) => !player.isSneaking && (HANDY.test(block.typeId) || usable(block));
