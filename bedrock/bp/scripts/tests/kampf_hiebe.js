// Was ein Hieb des Spielers über den Schaden hinaus tut – gegen Java gehalten: der Rundschlag des Schwerts (core/attributes.js).
import { world } from "@minecraft/server";
import { setStats } from "../core/stats.js";
import { life, round, stage } from "./lib/fight.js";
import { probe } from "./lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);

probe("Hiebe: Rundschlag", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  world.setTimeOfDay(6000);
  /**
   * Ein Hieb auf einen Husk; daneben stehen noch ein Husk und eine Kuh. Gibt zurück, was die drei verloren. (Der andere Husk steht gut dreißig Grad neben der
   * Blickrichtung: Die Hellebarde durchbohrt wie in Java, was in einem Kegel von 22 Grad hinter dem Ziel steht – bei 24 Grad genügte ihm ein Schubs dafür.)
   */
  const blow = async weapon => {
    const all = [await s.dummy(2.2, 0, "minecraft:husk"), await s.dummy(2.2, 1.5, "minecraft:husk"), await s.dummy(2.4, -1.2)];
    await s.hold(weapon);
    await s.face(all[0]);
    const before = all.map(life);
    await act("attack", all[0].id);
    await wait(4);
    const lost = all.map((e, i) => round(before[i] - life(e)));
    say(weapon, lost);
    await s.reset();
    return lost;
  };
  // (wie viel das Ziel verliert, schwankt: Ein Husk trägt manchmal Rüstung)
  const plain = await blow("minecraft:iron_sword");
  ok(plain[0] > 2 && plain[1] > 0.5 && plain[1] <= 1.1 && plain[2] === 0, `Eisenschwert: ${plain} (ein Punkt für den Husk daneben, die Kuh bleibt verschont)`);
  const steel = await blow("steel_sword");
  ok(steel[1] > 0.5 && steel[1] <= 1.1, `Stahlschwert: ${steel}`);
  setStats(me, "probe", { sweep: 0.5 });
  const wide = await blow("minecraft:iron_sword");
  setStats(me, "probe");
  ok(wide[1] > 3 && wide[2] > 3, `mit Schwungschaden: ${wide}`);
  for (const weapon of ["titanium_dagger", "steel_halberd", "minecraft:iron_axe"]) {
    const straight = await blow(weapon);
    ok(straight[1] === 0 && straight[2] === 0, `${weapon} schwingt nicht zur Seite: ${straight}`);
  }
}, { seconds: 60 });
