// Zwei Spieler fragen im selben Augenblick nach verschiedenen Bauwerken (Wegweiser der Chronik, Karten, Aufträge): Jede Suche bekommt ihr eigenes Feld, keine überschreibt die andere.
import { world } from "@minecraft/server";
import { placeById, strike } from "../world/places.js";
import { nearest } from "../world/plan.js";
import { probe } from "./lib/probe.js";

probe("Bauwerkssuche: mehrere fragen zugleich", async ({ ok, equal }) => {
  // (weit draußen im Nether, wo sonst nichts vorgemerkt ist; diese Arten wachsen dort in jeder Landschaft)
  const nether = world.getDimension("nether"), from = { x: 5200, y: 64, z: -5200 }, KINDS = ["ash_forge", "flame_sanctuary", "broken_bridge"], all = kinds => Promise.all(kinds.map(kind => nearest(kind, nether, from, { within: 0 })));
  const found = await all(KINDS), twice = await all(["lost_gate", "lost_gate"]);
  equal(found.map(place => place && placeById(place.id)?.kind), KINDS, "Was in den Feldern vorgemerkt ist, die sie bekamen");
  // (fragen zwei nach demselben, bekommen beide denselben Ort – und was sich einer dazu merkt, weiß auch der andere)
  ok(twice.every(place => place && place.entry === placeById(place.id)?.entry), "Der Erste hält einen Ort in der Hand, den das Buch nicht mehr kennt");
  for (const { key } of new Map([...found, ...twice].filter(place => place).map(place => [place.id, place])).values()) strike("nether", ...key.split(",").map(Number));
}, { seconds: 60 });
