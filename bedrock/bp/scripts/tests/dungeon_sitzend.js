// In den Räumen der Dungeons stehen Stühle und Bänke. Wer darauf sitzt, sitzt für das Spiel auf einem (unsichtbaren) Reittier – und wer reitend in eine andere Welt gesetzt wird, den zieht es
// an seine alten Koordinaten. Mit der Schriftrolle der Heimkehr muss er trotzdem vor seinem Schlund stehen.
import { DungeonBane } from "../dungeon/generated/bane.js";
import { escape, sendHome, travel } from "../dungeon/passage.js";
import { create, forget } from "../dungeon/record.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { mountBelow } from "../core/riding.js";
import { until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

const CHAIR = "kingdomsatwar:oak_chair", show = ({ x, y, z }) => [x, y, z].map(v => v.toFixed(1)).join(" ");

probe("Dungeon: sitzend heim", async ({ ok, player, wait }) => {
  const { me, act } = await player({ name: "Sitzer" }), home = { d: me.dimension.id, ...me.location, yaw: 0 };
  const dungeon = create({ theme: DungeonTheme.CRYPT, seed: 195, banes: [DungeonBane.CAT_EYES], stage: 0 }), { dimension } = dungeon;
  me.addEffect("resistance", 20000, { amplifier: 4, showParticles: false });
  for (const [how, before] of [["steht vorher auf", () => mountBelow(me)?.getComponent("minecraft:rideable")?.ejectRider(me)], ["bleibt sitzen", () => undefined]]) {
    await travel(me, dungeon, home);
    await wait(20);
    const { x, y, z } = me.location, chair = { x: Math.floor(x) + 1, y: Math.floor(y + 0.1), z: Math.floor(z) };
    dimension.setBlockType(chair, CHAIR);
    await wait(2);
    await act("interactBlock", chair, "Up");
    if (!ok(await until(() => mountBelow(me), 60), `${how}: Er setzt sich nicht (${dimension.getBlock(chair)?.typeId})`)) continue;
    before();
    escape(me);
    await until(() => me.dimension.id === home.d, 200);
    await wait(20);
    const at = me.location, far = Math.hypot(at.x - home.x, at.y - home.y, at.z - home.z);
    console.warn(`[KAW] MESS sitzend heim, ${how}: soll ${show(home)}, steht ${me.dimension.id} ${show(at)}, Stuhl bei ${show(chair)}`);
    ok(me.dimension.id === home.d && far < 3, `${how}: Er kommt ${far.toFixed(0)} Blöcke neben seinem Rückweg an, bei ${show(at)}`);
    me.teleport(home);
    await wait(50);
  }
  if (dungeon.contains(me)) sendHome(me, dungeon);
  forget(dungeon);
}, { seconds: 60 });
