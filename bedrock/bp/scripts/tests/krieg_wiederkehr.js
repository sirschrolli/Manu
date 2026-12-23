// Bleibt die Besatzung einer Burg da, wenn man fortgeht und wiederkommt?
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { settleCell } from "../world/plan.js";
import { garrisonOf } from "../war/realm/diplomacy.js";
import { look as lookForFlag } from "../war/realm/flag.js";
import { castlePlace } from "../war/realm/castle.js";
import { realmsAround, size } from "../war/realm/realms.js";
import { warriorsOf } from "../war/realm/warriors.js";
import { placesNear } from "../world/places.js";

const say = (...x) => console.warn(`[KAW] Wiederkehr: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`);
probe("Burg: fort und zurück", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player();
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  me.addEffect("slow_falling", 20000, { amplifier: 1, showParticles: false });
  // mit der weißen Fahne: Wer ungebeten über dem Hof schwebt, den schießen die Wachen herunter
  me.runCommand("replaceitem entity @s slot.weapon.mainhand 0 banner 1 15");
  lookForFlag(me);
  // (eine Burg, die noch keiner kennt: Wo eine frühere Probe gekämpft hat, fehlt die Besatzung)
  let realm, place;
  const passed = new Set();
  for (let i = 0; i < 6 && !place; i++) {
    realm = realmsAround(0, 0, 3000).filter(r => !r.great && !passed.has(r.id) && !castlePlace(r)).sort((a, b) => size(a) - size(b) || Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z))[0];
    me.teleport({ x: realm.x, y: 220, z: realm.z });
    await settleCell("overworld", Math.floor(realm.x / 256), Math.floor(realm.z / 256));
    place = castlePlace(realm);
    passed.add(realm.id);
  }
  if (!ok(!!place, "keine Burg")) return;
  const over = { x: place.x, y: place.y + 45, z: place.z };
  // ein simulierter Spieler hält keine Gegend geladen: Das macht, solange er da ist, eine Tickfläche
  const come = () => world.tickingAreaManager.createTickingArea("kaw_wiederkehr", { dimension, from: { x: place.x - 40, y: 0, z: place.z - 40 }, to: { x: place.x + 40, y: 0, z: place.z + 40 } }), go = () => world.tickingAreaManager.removeTickingArea("kaw_wiederkehr");
  await come();
  const look = name => {
    const all = dimension.getEntities({ families: ["kaw_realm"] });
    say(name, { geladen: dimension.isChunkLoaded(place), Krieger: warriorsOf(realm.id).length, Wesen: all.length, nah: all.filter(e => Math.hypot(e.location.x - place.x, e.location.z - place.z) < 80).length, alle: dimension.getEntities().length });
    return warriorsOf(realm.id).length;
  };
  for (let i = 0; i < 40 && place.entry.s < 3; i++) {
    me.teleport(over);
    await wait(20);
  }
  await wait(40);
  equal(look("da"), garrisonOf(realm).length, "Besatzung");
  for (const e of dimension.getEntities({ families: ["kaw_realm"] })) say("vorher", e.typeId.slice(14), [Math.floor(e.location.x), Math.floor(e.location.y), Math.floor(e.location.z)], e.getDynamicProperty("kaw:warrior") ?? "ohne Auftrag");
  say("Orte", placesNear(dimension, place, 120).map(p => [p.kind, p.id, Math.round(p.x), Math.round(p.y), Math.round(p.z), p.entry.s]));
  go();
  me.teleport({ x: 0.5, y: 121, z: 0.5 });
  for (const n of [40, 100, 200]) {
    await wait(n);
    look(`fort ${n}`);
  }
  await come();
  me.teleport(over);
  for (let i = 0; i < 6; i++) {
    await wait(40);
    me.teleport(over);
    look(`zurück ${i * 2 + 2} s`);
  }
  go();
  equal(warriorsOf(realm.id).length, garrisonOf(realm).length, "Besatzung nach der Rückkehr");
}, { seconds: 200 });
