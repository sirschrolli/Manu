// Ein Fisch heißt wie in Java nach seiner Art („Eichelzander“) und nicht nach seiner Gestalt („Zander“), in der Farbe seiner Seltenheit (fishing/FishItem). Welche Art er ist, bleibt lesbar für Küche
// und Beutel, und Fische aus früheren Fassungen passen danach wieder mit neuen auf einen Stapel.
import { ItemStack } from "@minecraft/server";
import { german, join, t } from "../core/text.js";
import { COUNT, find, idOf, speciesOf } from "../fishing/kinds.js";
import { speciesName } from "../fishing/names.js";
import { fishName, fishStack, refresh } from "../fishing/stack.js";
import { probe } from "./lib/probe.js";

probe("fisch_name", async ({ equal, player, wait }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, de = german(me), lore = stack => JSON.stringify(stack?.getRawLore() ?? "");
  equal([speciesName("acorn_zander", true), speciesName("acorn_zander", false), speciesName("old_one", true)], ["Eichelzander", "Acorn Zander", "Der Alte vom See"], "zusammengesetzte und eigene Namen");
  const nameless = Array.from({ length: COUNT }, (_, number) => idOf(number)).filter(id => !speciesName(id, true) || !speciesName(id, false));
  equal([COUNT > 8000, nameless.length], [true, 0], `jede der ${COUNT} Arten hat einen Namen`);

  const fish = fishStack("acorn_zander", 2, me), colors = ["§f", "§e", "§b", "§d", "§6"], { rarity } = find("acorn_zander");
  equal(fish.nameTag, `§r${colors[rarity]}${speciesName("acorn_zander", de)}`, "der Name in der Farbe der Seltenheit");
  equal([speciesOf(fish)?.id, fish.getRawLore()[0].rawtext?.length], ["acorn_zander", 4], "die Art ist noch zu lesen, der Name steht nicht ein zweites Mal da");
  equal([speciesOf(fishStack("old_one", 1, me))?.id, fishStack("old_one", 1, me).nameTag.slice(2, 4)], ["old_one", "§6"], "eine Legende in Gold");
  equal(fishStack("cod").nameTag, undefined, "Minecrafts eigene Fische heißen wie immer");
  // eine Handvoll quer durch alle Gewässer: hin und zurück
  const lost = Array.from({ length: 80 }, (_, i) => idOf(i * 100)).filter(id => speciesOf(fishStack(id, 1, me))?.id !== id);
  equal(lost, [], "achtzig Arten hin und zurück");

  // Einer von früher: die Gestalt als Name, die Art in der ersten Zeile
  bag.clearAll();
  const old = new ItemStack(find("acorn_zander").item, 3);
  old.setLore([join("§f", fishName("acorn_zander")), join("§8", t("fishing.kingdomsatwar.rarity.common"))]);
  bag.setItem(0, old);
  const own = fishStack("acorn_zander", 1, me);
  own.nameTag = "Hugo";
  bag.setItem(1, own);
  await wait(2);
  refresh(bag);
  equal([bag.getItem(0)?.amount, bag.getItem(0)?.isStackableWith(fish), bag.getItem(1)?.nameTag], [3, true, "Hugo"], `er sieht aus wie die neuen, und ein getaufter behält seinen Namen: ${lore(bag.getItem(0)).slice(0, 200)}`);
  bag.clearAll();
});
