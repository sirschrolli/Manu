// Das Wappen auf Wappenrock und Umhang (Java: der Schneidertisch übernimmt das Muster eines Banners): am Tisch gewählt, am Gegenstand vermerkt, im Kleider-Teil als Zahl, die jedes Gerät liest.
import { ItemStack, ItemTypes } from "@minecraft/server";
import { BANNERS } from "../craft/dyes.js";
import { crestNumber, crestOf, dye } from "../craft/tailor.js";
import { COATS, MARKS, TINTS } from "../data/crests.js";
import { equip, placesOf, unequip } from "../hero/worn.js";
import { wearing } from "../items/outfit.js";
import { wears } from "../war/realm/disguise.js";
import { greatRealms } from "../war/realm/realms.js";
import { answers, probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:", CODES = 18 * 18 * 23 * 3, BOTH = 18 * 17 * 17, FREE = 7;

probe("schneider_wappen", async ({ ok, equal, player, dimension, at, wait }) => {
  // Hin und zurück, und jede Nummer nur einmal
  const all = [...MARKS.flatMap(mark => TINTS.flatMap((_, tint) => [false, true].map(border => crestNumber(mark, tint, border)))), ...Object.keys(COATS).map(coat => crestNumber(coat))];
  equal([new Set(all).size, Math.min(...all)], [all.length, 1], "jedes Wappen hat seine eigene Nummer");
  equal([crestOf(crestNumber("sun", 2, true)), crestOf(crestNumber("rabenstein"))], [{ mark: "sun", tint: 2, border: true }, { coat: "rabenstein" }], "und zurück");
  const lacking = all.filter(crest => crest % 2 || crestOf(crest).mark !== "border").filter(crest => !ItemTypes.get(`${MOD}outfit_${crest}`));
  equal(lacking, [], "zu jedem Wappen gibt es ein Kleider-Teil");

  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, table = { x: at.x + 2, y: at.y, z: at.z };
  const lore = stack => JSON.stringify(stack?.getRawLore() ?? "");
  const seen = (crest, value) => me.runCommand(`testfor @s[hasitem={item=${MOD}outfit_${crest},location=slot.armor.body,data=${value}}]`).successCount;
  const find = id => Array.from({ length: bag.size }, (_, i) => i).find(i => bag.getItem(i)?.typeId === MOD + id);
  dimension.getBlock(table).setType(`${MOD}tailor_table`);
  const tap = async () => {
    me.selectedSlotIndex = FREE;
    await act("lookAt", { x: table.x + 0.5, y: table.y + 0.5, z: table.z + 0.5 });
    await act("interactBlock", table, "West");
    await wait(5);
  };
  me.runCommand(`give @s banner 1 ${BANNERS.indexOf("blue")}`);
  bag.setItem(1, new ItemStack(`${MOD}cloak`));
  bag.setItem(2, new ItemStack(`${MOD}tabard`));
  await wait(3);
  answers(me, ["cloak", "kaw.color.blue", "kaw.wappen.sun", "kaw.wappen.tint.gold"]);
  await tap();
  const sun = crestNumber("sun", 0, true), cloak = bag.getItem(find("cloak"));
  equal(cloak?.getDynamicProperty("kaw:crest"), sun, "blauer Umhang mit goldener Sonne und Bord");
  ok(lore(cloak).includes("kaw.wappen.sun") && lore(cloak).includes("kaw.wappen.bordered") && !lore(cloak).includes("garment.disguise"), `so steht es auch daran, und unter einer Sonne hält ihn niemand für einen der Seinen: ${lore(cloak)}`);
  equip(me, find("cloak"));
  await wait(3);
  const blue = 13 * 18 * 18;
  equal([wearing(me).cloak, wearing(me).cloak_crest, seen(sun, blue), seen(sun, 7)], [13, sun, 1, 0], "angezogen: Farbe und Wappen stehen im Kleider-Teil");
  // dazu der Wappenrock in demselben Wappen; ein Rucksack verdeckt den Umhang
  answers(me, ["tabard", "kaw.color.blue", "kaw.wappen.sun", "kaw.wappen.tint.gold"]);
  await tap();
  equip(me, find("tabard"));
  await wait(3);
  equal(seen(sun, blue + 13 * 18), 1, "auf beiden zugleich");
  bag.setItem(5, new ItemStack(`${MOD}backpack`));
  equip(me, 5);
  await wait(3);
  equal(seen(sun, blue + 13 * 18 + 18 * 18 * 23), 1, "mit einem Rucksack darüber");
  unequip(me, placesOf("back")[0]);
  unequip(me, placesOf("tabard")[0]);
  // ein Treffer nutzt das Teil ab: Danach steht dieselbe Zahl wieder da
  me.applyDamage(1, { cause: "entityAttack" });
  await wait(5);
  equal(seen(sun, blue), 1, "ein Treffer ändert nichts daran");
  // ein Wappenrock ohne Zeichen dazu: Die Zahl sagt, dass nur der Umhang eines trägt – und umgekehrt
  const both = 12 + 17 * 12, bare = dye(new ItemStack(`${MOD}tabard`), "blue");
  bag.setItem(6, bare);
  equip(me, 6);
  await wait(3);
  equal(seen(sun, CODES + BOTH + 18 * both), 1, "nur der Umhang trägt es");
  unequip(me, placesOf("tabard")[0]);
  unequip(me, placesOf("cloak")[0]);
  bag.setItem(find("tabard"));
  await wait(1);
  const marked = dye(new ItemStack(`${MOD}tabard`), "blue", true);
  marked.setDynamicProperty("kaw:crest", sun);
  bag.setItem(6, marked);
  bag.setItem(5, dye(new ItemStack(`${MOD}cloak`), "blue"));
  equip(me, 6);
  equip(me, 5);
  await wait(3);
  equal(seen(sun, CODES + 18 * both), 1, "nur der Wappenrock trägt es");
  unequip(me, placesOf("tabard")[0]);
  unequip(me, placesOf("cloak")[0]);
  // zurück zum Umhang vom Anfang
  for (const id of ["tabard", "cloak"]) for (let slot = find(id); slot !== undefined; slot = find(id)) bag.setItem(slot);
  bag.setItem(1, cloak);
  equip(me, 1);
  await wait(3);
  // ablegen und wieder anlegen; dann ohne Zeichen
  unequip(me, placesOf("cloak")[0]);
  await wait(2);
  equal([bag.getItem(find("cloak"))?.getDynamicProperty("kaw:crest"), wearing(me).cloak_crest ?? 0], [sun, 0], "abgelegt: Das Wappen bleibt am Stück");
  answers(me, ["cloak", "kaw.color.blue", "kaw.wappen.none"]);
  await tap();
  equal([bag.getItem(find("cloak"))?.getDynamicProperty("kaw:crest"), lore(bag.getItem(find("cloak"))).includes("kaw.wappen")], [undefined, false], "abgetrennt");
  // mit einem Farbstoff gefärbt behält es sein Zeichen, täuscht aber niemanden
  const plain = dye(bag.getItem(find("cloak")), "red", true);
  plain.setDynamicProperty("kaw:crest", sun);
  const again = dye(plain, "green");
  equal([again.getDynamicProperty("kaw:crest"), again.getDynamicProperty("kaw:arms")], [sun, undefined], "umgefärbt: Zeichen ja, Verkleidung nein");
  // das ganze Wappen eines Reichs
  const realm = greatRealms()[0];
  bag.clearAll();
  me.runCommand(`give @s banner 1 ${BANNERS.indexOf(realm.dye)}`);
  bag.setItem(1, new ItemStack(`${MOD}tabard`));
  await wait(3);
  answers(me, ["tabard", `color.${realm.dye}`, "kaw.wappen.of"]);
  await tap();
  equal(crestOf(bag.getItem(find("tabard"))?.getDynamicProperty("kaw:crest") ?? 1), { coat: realm.design }, `das Wappen von ${realm.id}`);
  equip(me, find("tabard"));
  await wait(2);
  equal(wears(me, realm), true, "damit hält man ihn für einen der Ihren");
  unequip(me, placesOf("tabard")[0]);
  const other = bag.getItem(find("tabard"));
  other.setDynamicProperty("kaw:crest", crestNumber("lion", 2));
  bag.setItem(find("tabard"), other);
  equip(me, find("tabard"));
  await wait(2);
  equal(wears(me, realm), false, "unter einem fremden Zeichen nicht");
  unequip(me, placesOf("tabard")[0]);
  // Ein Banner mit dem Wappen eines Reichs (war/realm/banners.js, wo es sie gibt) bringt es gleich mit
  if (ItemTypes.get(`${MOD}rabenstein_banner`)) {
    bag.clearAll();
    bag.setItem(0, new ItemStack(`${MOD}rabenstein_banner`));
    bag.setItem(1, new ItemStack(`${MOD}cloak`));
    answers(me, ["cloak", `color.${COATS.rabenstein}`]);
    await tap();
    equal(crestOf(bag.getItem(find("cloak"))?.getDynamicProperty("kaw:crest") ?? 1), { coat: "rabenstein" }, "das Reichsbanner bringt sein Wappen mit");
  }
  bag.clearAll();
  dimension.getBlock(table).setType("minecraft:air");
}, { seconds: 60 });
