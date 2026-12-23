// Der Spielleiter-Eintrag: wer ihn sieht, Weltwechsel mit sicherem Platz, Bauwerk finden, Boss rufen, Erfahrung.
import { answers, probe } from "./lib/probe.js";
import { mayAdmin, openAdmin } from "../core/admin.js";
import { isFirm } from "../world/ground.js";

probe("Spielleiter", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ mode: "Survival" });
  equal(mayAdmin(me), false, "im Überlebensmodus ohne Rechte nicht zu sehen");
  me.setGameMode("Creative");
  equal(mayAdmin(me), true, "im Kreativmodus zu sehen");

  for (const [name, id] of [["nether", "minecraft:nether"], ["schattenwelt", "kingdomsatwar:shadow_world"], ["leere", "kingdomsatwar:the_void"], ["oberwelt", "minecraft:overworld"]]) {
    answers(me, ["kaw.admin.worlds", `kaw.admin.world.${name}`]);
    await openAdmin(me);
    await wait(10);
    equal(me.dimension.id, id, `Reise: ${name}`);
    const at = me.location, below = me.dimension.getBlock({ x: at.x, y: at.y - 0.5, z: at.z }), here = me.dimension.getBlock(at);
    ok(below && !below.isAir && !below.isLiquid, `${name}: steht auf ${below?.typeId}`);
    ok(here && !isFirm(here), `${name}: steckt in ${here?.typeId}`);
  }

  const foes = me.dimension.getEntities({ type: "kingdomsatwar:fire_mage" }).length;
  answers(me, ["kaw.admin.bosses", "fire_mage"]);
  await openAdmin(me);
  await wait(10);
  equal(me.dimension.getEntities({ type: "kingdomsatwar:fire_mage" }).length, foes + 1, "Boss gerufen");
  me.dimension.getEntities({ type: "kingdomsatwar:fire_mage" }).forEach(e => e.remove());

  answers(me, ["kaw.admin.places", "huenengrab", "kaw.admin.go"]);
  const before = me.location;
  await openAdmin(me);
  await wait(10);
  ok(Math.hypot(me.location.x - before.x, me.location.z - before.z) > 30, "Bauwerk gesucht und hingereist");
}, { seconds: 200 });
