// Das Tiefe Dunkel in neuem Land (SAMEN=29 --proben tiefes_dunkel … 420): Wächst auch in unserem Zwilling (tools/kaw/lands.py) Minecrafts Sculk mit Sensoren, Katalysatoren und
// Kreischern, und kommt der Wärter, wenn man einen zu oft weckt? (Gemessen am 26.12.2026: ja, ohne eigene Regel; Kreischer sind selten, in Welt 4711 stand in 150 Chunks keiner.)
// Läuft nur, wenn man die Probe nennt.
import { BlockVolume, world } from "@minecraft/server";
import { withLoaded } from "../../world/load.js";
import { probe } from "../lib/probe.js";

const KINDS = ["sculk", "sculk_vein", "sculk_catalyst", "sculk_sensor", "sculk_shrieker"].map(name => `minecraft:${name}`);
probe("Tiefes Dunkel", async ({ ok, player, wait }) => {
  const { me } = await player({ mode: "Survival" }), over = world.getDimension("overworld"), total = new Map();
  me.addEffect("resistance", 20000, { amplifier: 4, showParticles: false });
  let shrieker, chunks = 0, waking = 0;
  for (const [x0, z0] of [[0, 0], [1800, 1800], [-1800, 1800], [1800, -1800], [-1800, -1800], [3600, 0]]) {
    const at = over.calculateClosestBiomeFromSeed({ x: x0, y: -50, z: z0 }, "minecraft:deep_dark", { boundingSize: { x: 3400, y: 128, z: 3400 } });
    if (!at) continue;
    const x1 = Math.floor(at.x / 16) * 16 - 32, z1 = Math.floor(at.z / 16) * 16 - 32, here = new Map();
    await withLoaded(over, { x0: x1, z0: z1, x1: x1 + 79, z1: z1 + 79 }, async () => {
      for (let dx = 0; dx < 80; dx += 16) for (let dz = 0; dz < 80; dz += 16) {
        chunks++;
        for (let y = -64; y < 16; y += 16) {
          for (const kind of KINDS) {
            const found = over.getBlocks(new BlockVolume({ x: x1 + dx, y, z: z1 + dz }, { x: x1 + dx + 15, y: y + 15, z: z1 + dz + 15 }), { includeTypes: [kind] }, true);
            here.set(kind, (here.get(kind) ?? 0) + found.getCapacity());
            if (kind === "minecraft:sculk_shrieker") for (const spot of found.getBlockLocationIterator()) {
              const wakes = over.getBlock(spot).permutation.getState("can_summon");
              if (wakes) waking++;
              if (wakes && !shrieker) shrieker = { ...spot };
            }
          }
        }
        await wait(1);
      }
    });
    for (const [kind, n] of here) total.set(kind, (total.get(kind) ?? 0) + n);
    // was ist dort unten wirklich: das Biom, offene Höhlen, und greift eine Regel mit derselben Bedingung (Echokristall)?
    const lands = new Map();
    let air = 0, echo = 0;
    await withLoaded(over, { x0: x1, z0: z1, x1: x1 + 79, z1: z1 + 79 }, () => {
      for (let dx = 8; dx < 80; dx += 16) for (let dz = 8; dz < 80; dz += 16) {
        for (const y of [-55, -40, -25, -10]) {
          const name = `${y}:${over.getBiome({ x: x1 + dx, y, z: z1 + dz })?.id.replace("minecraft:", "")}`;
          lands.set(name, (lands.get(name) ?? 0) + 1);
        }
        for (let y = -60; y < 4; y += 16) {
          const box = new BlockVolume({ x: x1 + dx - 8, y, z: z1 + dz - 8 }, { x: x1 + dx + 7, y: y + 15, z: z1 + dz + 7 });
          air += over.getBlocks(box, { includeTypes: ["minecraft:air"] }, true).getCapacity();
          echo += over.getBlocks(box, { includeTypes: ["kingdomsatwar:echo_crystal_ore"] }, true).getCapacity();
        }
      }
    });
    console.warn(`[KAW] TIEFES DUNKEL dort unten: ${[...lands].sort().map(([name, n]) => `${name} ${n}`).join(", ")}; Luft ${(air / (80 * 80 * 64) * 100).toFixed(1)} %, Echokristall ${echo}`);
    console.warn(`[KAW] TIEFES DUNKEL bei ${at.x} ${at.y} ${at.z}: ${[...here].map(([kind, n]) => `${kind.slice(10)} ${n}`).join(", ")}`);
  }
  console.warn(`[KAW] TIEFES DUNKEL zusammen in ${chunks} Chunks: ${[...total].map(([kind, n]) => `${kind.slice(10)} ${n}`).join(", ")}; ${waking} Kreischer rufen den Wärter`);
  ok(KINDS.every(kind => total.get(kind) > 0), `es fehlt etwas: ${KINDS.filter(kind => !(total.get(kind) > 0))}`);
  if (!ok(shrieker, "kein Kreischer, der den Wärter ruft")) return;
  // viermal geweckt, dann kommt er (nach jedem Schrei ruht der Kreischer eine Weile)
  over.runCommand(`tickingarea add circle ${shrieker.x} ${shrieker.y} ${shrieker.z} 3 kaw_dunkel true`);
  me.teleport({ x: shrieker.x + 0.5, y: shrieker.y + 1, z: shrieker.z + 0.5 });
  await wait(60);
  const warden = () => over.getEntities({ type: "minecraft:warden", location: shrieker, maxDistance: 40 })[0];
  let cries = 0;
  for (; cries < 8 && !warden(); cries++) {
    me.teleport({ x: shrieker.x + 0.5, y: shrieker.y + 1.6, z: shrieker.z + 0.5 });
    for (let i = 0; i < 26 && !warden(); i++) await wait(10);
  }
  ok(warden(), `nach ${cries} Schreien kein Wärter (${over.getBlock(shrieker)?.typeId} ${JSON.stringify(over.getBlock(shrieker)?.permutation.getAllStates())})`);
  console.warn(`[KAW] TIEFES DUNKEL: der Wärter kam nach ${cries} Schreien`);
  warden()?.remove();
  over.runCommand("tickingarea remove kaw_dunkel");
}, { seconds: 330 });
