// Eine Welt aus der Fassung davor, in der jemand schon ein Stück einer Festung und eine Portalruine im Nether gesehen und in einer zweiten Festung das Endportal entzündet hat – und nun
// kommt diese Fassung. Alles davon bleibt ganz stehen; was noch niemand gesehen hat, verschwindet. Das frühere Paket liegt im Ordner „vorher“ und bringt tools/strecke/nachlass/festwelt.js mit; AKTE=1.0.4 SAMEN=7 TESTS=altfestung
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { count } from "../lib/gelaende.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { isSettled } from "../../world/places.js";
import { fortNear, spots, verdict } from "../../world/vanilla.js";

const say = text => console.warn(`[KAW] MESS ${text}`), ids = names => names.split(" ").map(id => `minecraft:${id}`);
const WALLS = ids("stone_bricks mossy_stone_bricks cracked_stone_bricks infested_stone_bricks end_portal_frame"), SIGNS = ids("obsidian crying_obsidian gold_block polished_blackstone_bricks polished_blackstone_brick_stairs polished_blackstone_brick_slab chest");
const total = many => Object.values(many).reduce((a, b) => a + b, 0);
probe("Alte Festung", async ({ ok, equal, player, wait }) => {
  const over = world.getDimension("overworld"), nether = world.getDimension("nether"), fort = fortNear(-137, 265), { me } = await player({ mode: "Creative" });
  if (!ok(fort, "falscher Weltsamen")) return;
  // Die Festung: Nach und nach entsteht auch der Rest von ihr – mit den Merksteinen dieser Fassung
  let whole = 0;
  const half = [[-8, -1], [0, 8]];
  for (const [a0, a1] of half) for (const [b0, b1] of half) {
    const box = { x0: (fort.cx + a0) * 16, z0: (fort.cz + b0) * 16, x1: (fort.cx + a1) * 16 + 15, z1: (fort.cz + b1) * 16 + 15 };
    await withLoaded(over, box, async () => {
      await wait(400);
      const many = count(over, { ...box, y0: -63, y1: 60 }, WALLS);
      whole += total(many);
      say(`Viertel ab ${box.x0} ${box.z0}: ${JSON.stringify(many)}, vorher erkundet: ${isSettled("overworld", Math.floor(box.x0 / 256), Math.floor(box.z0 / 256))}`);
    }, "probe");
  }
  ok(whole > 17000, `Von der Festung sind nur noch ${whole} Mauersteine da (17.528 waren es)`);
  // Simulierte Spieler laden selbst kein Land: Was hier entsteht, lädt die Probe – immer nur ein paar Chunks, denn der Räumer braucht zum Nachsehen Platz für 63 (von 300)
  const steps = [];
  let begun = Date.now();
  watchBuilding(text => /Festung|kaw_boden|lädt nicht/.test(text) && steps.length < 40 && steps.push(`${Math.round((Date.now() - begun) / 1000)} s ${text}`));
  const judged = async ({ cx, cz }, a0, a1) => {
    const fort = fortNear(cx, cz), before = verdict(fort);
    begun = Date.now();
    steps.length = 0;
    await withLoaded(over, { x0: (cx + a0) * 16, z0: (cz - 1) * 16, x1: (cx + a1) * 16 + 15, z1: (cz + 1) * 16 + 15 }, async () => {
      for (let i = 0; i < 90 && !verdict(fort); i++) await wait(20);
    }, "probe");
    say(`Festung ${cx * 16} ${cz * 16}: das Buch sagte ${before}, nach ${Math.round((Date.now() - begun) / 1000)} s ${verdict(fort)}; ${steps.join(" | ")}`);
    return verdict(fort);
  };
  // Die zweite Festung: In 1.0.4 war ihr Land da, kein Feld dort gilt als erledigt, jemand hat das Endportal entzündet und schläft daneben. Nun entsteht an ihrem Rand neues Land.
  const lit = JSON.parse(world.getDynamicProperty("kawprobe:festung") ?? "null");
  if (!ok(lit, "Das frühere Paket hat keine zweite Festung hinterlassen")) return;
  const second = fortNear(lit.x >> 4, lit.z >> 4);
  equal(await judged(second, 6, 8), 2, "Die Festung, in der das Endportal brennt, bleibt (Urteil)");
  const whole2 = async when => withLoaded(over, lit, async () => {
    await wait(100);
    const many = count(over, { ...lit, y0: -63, y1: 64 }, [...WALLS, "minecraft:end_portal", "minecraft:bed"]), { end_portal: gate, bed, ...stones } = many;
    say(`zweite Festung ${when}, in 1.0.4 waren es ${lit.stones}: ${JSON.stringify(many)}`);
    ok(gate === 9 && bed === 1, `${when}: Endportal ${gate} von 9, Betten ${bed}`);
    ok(total(stones) === lit.stones, `${when}: Von ${lit.stones} Mauersteinen sind ${total(stones)} da`);
  }, "probe");
  await whole2("nach dem Urteil");
  me.teleport({ x: lit.x + 0.5, y: lit.y + 3, z: lit.z - 1.5 }, { dimension: over });
  await wait(300);
  await whole2("als jemand am Portal stand");
  // Eine dritte, in der nie jemand war: Sie verschwindet
  const third = fortNear(317, -287), box = { x0: (third.cx - 7) * 16, z0: (third.cz - 7) * 16, x1: (third.cx + 7) * 16 + 15, z1: (third.cz + 7) * 16 + 15 };
  equal(await judged(third, -1, 1), 1, "Die Festung, die niemand kennt, verschwindet (Urteil)");
  watchBuilding(undefined);
  await withLoaded(over, box, async () => {
    let stones = 1;
    for (let i = 0; i < 20 && stones; i++) {
      await wait(60);
      stones = total(count(over, { ...box, y0: -63, y1: 64 }, WALLS));
    }
    say(`dritte Festung: ${stones} Mauersteine übrig`);
    ok(!stones, `Eine Festung, in der nie jemand war, steht noch: ${stones} Mauersteine`);
  }, "probe");
  // Die Ruine: Jemand kommt zurück
  const seen = [...spots("nether", { x0: 100, z0: -50, x1: 250, z1: 100 })][0], fresh = [...spots("nether", { x0: -700, z0: -50, x1: -550, z1: 100 })][0];
  const left = ({ x, z }) => withLoaded(nether, { x0: x - 32, z0: z - 32, x1: x + 31, z1: z + 31 }, () => total(count(nether, { x0: x - 18, z0: z - 18, x1: x + 18, z1: z + 18, y0: 5, y1: 122 }, SIGNS)), "probe");
  me.teleport({ x: seen.x + 100, y: 100, z: seen.z }, { dimension: nether });
  await wait(300);
  const kept = await left(seen);
  me.teleport({ x: fresh.x + 100, y: 100, z: fresh.z }, { dimension: nether });
  await wait(400);
  const gone = await left(fresh);
  say(`Ruine im erkundeten Nether ${seen.x} ${seen.z}: ${kept} Blöcke; im neuen ${fresh.x} ${fresh.z}: ${gone}`);
  ok(kept > 30, `Die Ruine im erkundeten Nether ist angetastet: ${kept}`);
  ok(!gone, `Die Ruine im neuen Nether steht noch: ${gone}`);
}, { seconds: 420 });
