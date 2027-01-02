// Der Dunst der Gegenden nach einem Weltwechsel: Er wird dem Gerät noch einmal gesagt (worlds/air.js, remind), und danach ist der Stapel wieder wie zuvor.
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";

probe("Dunst nach dem Weltwechsel", async ({ ok, equal, player, wait }) => {
  const { me } = await player(), fog = me.fogSettings, own = () => fog.getStack().filter(name => name.includes("land_")).join(" ");
  await wait(360);                                                          // (auch wer die Welt betritt, wird erinnert: das abwarten)
  fog.push("kingdomsatwar:land_soul_marsh", "probe_unten");
  fog.push("kingdomsatwar:land_pale_wastes", "probe_oben");
  const usual = "kingdomsatwar:land_soul_marsh kingdomsatwar:land_pale_wastes", doubled = `${usual} kingdomsatwar:land_pale_wastes`;
  equal(own(), usual, "der zuletzt aufgelegte steht hinten");
  me.teleport({ x: 0.5, y: 100, z: 0.5 }, { dimension: world.getDimension("nether") });
  const seen = [];
  for (let i = 0; i < 380; i++) {
    await wait(1);
    if (own() !== seen.at(-1)) seen.push(own());
  }
  equal(me.dimension.id, "minecraft:nether", "er ist drüben");
  equal(seen, [usual, doubled, usual, doubled, usual, doubled, usual], "dreimal liegt das oberste Blatt kurz doppelt");
  ok(!fog.getTags().includes("kaw_weck"), "nichts bleibt liegen");
  fog.remove("probe_unten"), fog.remove("probe_oben");
}, { seconds: 90 });
