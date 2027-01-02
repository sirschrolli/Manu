// Was an den Dingen dransteht: Zeilen, die sich von selbst richtig halten (keepLore in core/lore.js), auch an Stücken, die er schon besitzt; was über der Schnellleiste steht,
// wenn er Münzen oder Kristalle in die Hand nimmt; und die schlichten Leisten oben (hero/plain_bars.js).
import { ItemStack } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { marked } from "../core/screen.js";
import { curse, lift } from "../craft/curses.js";
import { inscribe } from "../craft/runes.js";
import { setCrystals } from "../hero/crystals.js";
import { bag } from "./lib/hero.js";
import { probe } from "./lib/probe.js";
import { poster } from "../war/bounty/gangs.js";

probe("Beschreibungen", async ({ ok, equal, player, wait }) => {
  const { me } = await player(), lore = slot => JSON.stringify(bag(me).getItem(slot)?.getRawLore() ?? []), line = () => JSON.stringify(marked(me, "kaw:hudT") ?? "");
  /** Legt etwas auf diesen Platz und nimmt es in die Hand. */
  const take = async (slot, stack) => {
    me.selectedSlotIndex = 0;
    bag(me).setItem(slot, stack);
    await wait(4);
    me.selectedSlotIndex = slot;
    await wait(8);
  };
  // Ein Wappenrock ohne Farbe, ein Steckbrief: beide ohne Zeilen, wie sie in der Tasche eines Spielers von gestern liegen
  await take(3, new ItemStack("kingdomsatwar:tabard"));
  ok(lore(3).includes("garment.plain"), `Wappenrock: ${lore(3)}`);
  await take(4, poster({ id: "probe", first: 0, epithet: 0, face: 0, x: 120, z: -340, reward: 90, loot: 9 }));
  ok(["wanted_poster.name", "wanted_poster.reward", "wanted_poster.loot"].every(key => lore(4).includes(key)), `Steckbrief: ${lore(4)}`);
  const before = lore(4);
  await take(4, bag(me).getItem(4));
  equal(lore(4), before, "nichts steht doppelt da");
  // Was gleich aussehen muss, damit es stapelt, sagt es über der Schnellleiste
  await take(5, new ItemStack("kingdomsatwar:silver_coin", 12));
  ok(line().includes("coin.stack_value"), `Münzen: ${line()}`);
  equal(lore(5), "[]", "an den Münzen selbst steht nichts, sonst stapelten sie nicht mehr");
  setCrystals(me, "heart", 3);
  await take(6, new ItemStack("kingdomsatwar:heart_crystal", 2));
  ok(line().includes("crystal.count") && line().includes("3") && line().includes("50"), `Kristalle: ${line()}`);
  await wait(60);
  equal(marked(me, "kaw:hudT"), undefined, "und geht von selbst");

  // Die Marken im Fach: Rune oben links, Fluch oben rechts; ein gelöster Fluch trägt keine mehr
  const signs = () => marked(me, "kaw:marken");
  bag(me).setItem(0, inscribe(new ItemStack("minecraft:iron_sword"), "kenaz"));
  bag(me).setItem(8, curse(new ItemStack("minecraft:iron_sword"), "blood"));
  await wait(6);
  equal(signs(), "m1b00000000000000001", "Rune im ersten, Fluch im neunten Fach");
  bag(me).setItem(8, lift(bag(me).getItem(8)));
  await wait(110);
  equal(signs(), "m0b00000000000000000", "der Fluch ist gelöst, die Rune bleibt");
  bag(me).setItem(0, undefined);
  await wait(6);
  equal(signs(), undefined, "nichts mehr da: keine Marke");

  // Schlichte Leisten: Farbe, Kerben, was fehlt; die mit der kleineren Nummer steht oben
  const bars = () => marked(me, "kaw:leiste");
  emit("plain_bar", { player: me, source: "a", content: ["Zug"], color: "red", share: 0.7, notches: 10, order: 5 });
  ok(/^l[01]1c203020a01000$/.test(bars()?.[0] ?? "") && JSON.stringify(bars()).includes("Zug"), `eine Leiste: ${JSON.stringify(bars())}`);
  emit("plain_bar", { player: me, source: "b", content: "Turnier", color: "yellow", share: 1, order: 1 });
  ok(/^l[01]1e000001c20302$/.test(bars()?.[0] ?? ""), `zwei: ${JSON.stringify(bars())}`);
  emit("plain_bar", { player: me, source: "a" });
  emit("plain_bar", { player: me, source: "b" });
  equal(bars(), undefined, "beide fort");
}, { seconds: 40 });
