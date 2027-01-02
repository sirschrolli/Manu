// Am Braustand: Jede der sieben Zutaten macht aus dem seltsamen Trank den unseren, in jeder der drei Flaschen – wie in Java, wo es dafür 21 Rezepte gibt. Eine
// Flasche Wasser bleibt, was sie ist.
import { ItemStack, Potions } from "@minecraft/server";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:", SHAPES = [["Consume", "potion"], ["ThrownSplash", "splash_potion"], ["ThrownLingering", "lingering_potion"]];
const REAGENTS = { glow_jelly: "deep_breath", salt: "stone_skin", chaos_beans: "chaos_frenzy", starfruit: "star_stride", fae_dust: "fae_fortune", ember_pepper: "ember_skin", rose_quartz: "purification" };

probe("brauen", async ({ equal, dimension, at, wait }) => {
  const rows = [...Object.keys(REAGENTS).map(reagent => [reagent, "awkward"]), ["salt", "water"], ["starfruit", "water"]];
  const boxes = rows.map(([reagent, potion], i) => {
    const block = dimension.getBlock({ x: at.x - 8 + i * 2, y: at.y, z: at.z });
    block.setType("minecraft:brewing_stand");
    const { container } = block.getComponent("minecraft:inventory");
    container.setItem(0, new ItemStack(MOD + reagent));
    for (const [slot, [delivery]] of SHAPES.entries()) container.setItem(slot + 1, Potions.resolve(`minecraft:${potion}`, delivery));
    container.setItem(4, new ItemStack("minecraft:blaze_powder"));
    return container;
  });
  await wait(450);
  for (const [i, [reagent, potion]] of rows.entries()) {
    const found = SHAPES.map((_, slot) => boxes[i].getItem(slot + 1)?.typeId), want = SHAPES.map(([, shape]) => (potion === "awkward" ? `${MOD}${shape}_${REAGENTS[reagent]}` : `minecraft:${shape}`));
    equal(found, want, `${potion} mit ${reagent}`);
    boxes[i].clearAll();
    dimension.setBlockType({ x: at.x - 8 + i * 2, y: at.y, z: at.z }, "minecraft:air");
  }
}, { seconds: 60 });
