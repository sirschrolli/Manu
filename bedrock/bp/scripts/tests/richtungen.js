// Was bedeuten die Zustände von Minecraft-Blöcken? Ein Probenspieler stellt jeden Block, der eine Richtung hat, aus allen vier Himmelsrichtungen hin: auf den Boden, an eine Wand,
// unter die Decke. Wohin der Block dann blickt, legt in beiden Fassungen des Spiels derselbe Handgriff fest (ein Ofen zeigt dem Spieler seine Öffnung, ein Endstab von der Wand weg).
// Das Protokoll nennt den Zustand, den Bedrock daraus macht; `python3 tools/zustaende.py PROTOKOLL` hält ihn gegen die Regel von Java. So ist die Tabelle, nach der die Bauwerke
// übersetzt werden, an Mojangs Server gemessen und nicht abgeschrieben. (Die Probe selbst prüft nur, dass genug zu messen war, dazu Türangeln, Treppenecken und Doppeltruhen.)
import { BlockPermutation, BlockVolume, ItemStack, system } from "@minecraft/server";
import { probe } from "./lib/probe.js";

const say = text => console.warn(`[KAW] ${text}`);
const act = (me, action, ...args) => system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: me.name, action, args }));
/** Blickrichtung -> [Schritt, Drehung des Spielers, Seite eines Blocks, auf die er dann schaut] */
const LOOKS = { north: [0, -1, 180, "South"], south: [0, 1, 0, "North"], west: [-1, 0, 90, "East"], east: [1, 0, -90, "West"] };
const PLACES = {
  Boden: "furnace blast_furnace smoker chest ender_chest loom stonecutter_block carved_pumpkin lit_pumpkin beehive bee_nest lectern chiseled_bookshelf yellow_glazed_terracotta campfire "
    + "soul_campfire anvil bell grindstone decorated_pot end_portal_frame oak_stairs trapdoor fence_gate wooden_door bed straw_bed oak_shelf leaf_litter pink_petals wildflowers dried_ghast "
    + "waxed_copper_golem_statue vault banner oak_sign end_rod lightning_rod amethyst_cluster lever stone_button",
  Wand: "barrel dispenser hopper ladder torch oak_sign oak_hanging_sign banner skeleton_skull frame stone_button lever tripwire_hook end_rod lightning_rod amethyst_cluster glow_lichen vine "
    + "brain_coral_fan bell grindstone trapdoor cocoa_beans oak_log iron_chain",
  Decke: "bell grindstone oak_hanging_sign end_rod lightning_rod amethyst_cluster stone_button lever",
};
/** Was einen besonderen Block braucht, an dem es hält */
const HOLDS = { pink_petals: "minecraft:grass_block", wildflowers: "minecraft:grass_block", leaf_litter: "minecraft:grass_block", cocoa_beans: "minecraft:jungle_log" };
/** Das macht er danach noch auf */
const OPENS = new Set(["trapdoor", "fence_gate", "wooden_door"]);

probe("Richtungen", async ({ ok, dimension, at, player, wait }) => {
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), bag = me.getComponent("minecraft:inventory").container;
  const clear = () => {
    dimension.fillBlocks(new BlockVolume({ x: at.x - 5, y: at.y, z: at.z - 5 }, { x: at.x + 5, y: at.y + 4, z: at.z + 5 }), "minecraft:air");
    dimension.fillBlocks(new BlockVolume({ x: at.x - 5, y: at.y - 1, z: at.z - 5 }, { x: at.x + 5, y: at.y - 1, z: at.z + 5 }), "minecraft:stone");
  };
  const look = (cell, hold) => {
    const found = [];
    for (let x = -4; x <= 4; x++) for (let y = 0; y < 5; y++) for (let z = -4; z <= 4; z++) {
      const spot = { x: at.x + x, y: at.y + y, z: at.z + z }, block = dimension.getBlock(spot);
      if (!block.isAir && !(spot.x === hold.x && spot.y === hold.y && spot.z === hold.z)) found.push([[spot.x - cell.x, spot.y - cell.y, spot.z - cell.z], block.typeId, block.permutation.getAllStates()]);
    }
    return found;
  };
  me.selectedSlotIndex = 0;
  let put = 0, tried = 0;
  for (const [where, items] of Object.entries(PLACES)) {
    for (const item of items.split(" ")) for (const [way, [dx, dz, yaw, face]] of Object.entries(LOOKS)) {
      const cell = { x: at.x + 2 * dx, y: at.y + (where === "Boden" ? 0 : where === "Wand" ? 1 : 2), z: at.z + 2 * dz };
      const hold = where === "Boden" ? { ...cell, y: cell.y - 1 } : where === "Wand" ? { ...cell, x: cell.x + dx, z: cell.z + dz } : { ...cell, y: cell.y + 1 };
      clear();
      dimension.setBlockType(hold, HOLDS[item] ?? "minecraft:stone");
      me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { rotation: { x: where === "Boden" ? 40 : where === "Wand" ? 0 : -40, y: yaw } });
      try {
        bag.setItem(0, new ItemStack(`minecraft:${item}`, 1));
      } catch (error) {
        if (way === "north") say(`RICHTUNG? ${where} ${item}: ${String(error).slice(0, 80)}`);
        continue;
      }
      // (zwischen zwei Griffen braucht das Spiel eine halbe Sekunde, sonst zählt der zweite nicht)
      await wait(5);
      act(me, "useOnBlock", 0, hold, where === "Boden" ? "Up" : where === "Wand" ? face : "Down");
      await wait(6);
      tried++;
      const found = look(cell, hold), line = [where, item, way, found];
      if (found.length) put++;
      if (found.length && OPENS.has(item)) {
        bag.setItem(0, undefined);
        await wait(5);
        act(me, "interactBlock", cell, face);
        await wait(6);
        line.push(look(cell, hold));
      }
      say(`RICHTUNG ${JSON.stringify(line)}`);
    }
  }
  clear();
  ok(put > tried * 0.95, `nur ${put} von ${tried} Blöcken ließen sich hinstellen`);

  // Türangel: Steht links schon eine Tür, hat die nächste ihre Angel rechts (DoorBlock.getHinge)
  const north = LOOKS.north, first = { x: at.x, y: at.y, z: at.z - 2 };
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { rotation: { x: 40, y: north[2] } });
  for (const [i, dx] of [0, 1].entries()) {
    bag.setItem(0, new ItemStack("minecraft:wooden_door", 1));
    await wait(5);
    act(me, "useOnBlock", 0, { ...first, x: first.x + dx, y: first.y - 1 }, "Up");
    await wait(6);
    // (von selbst gesetzt steht die Angel nur in der oberen Hälfte; die Kacheln nennen sie in beiden)
    const halves = [0, 1].map(up => dimension.getBlock({ ...first, x: first.x + dx, y: first.y + up })), hinges = halves.map(half => half.permutation.getState("door_hinge_bit"));
    ok(halves[1].typeId === "minecraft:wooden_door" && hinges[1] === (i === 1), `Tür ${i + 1}: Angeln unten und oben ${hinges}`);
  }
  clear();
  bag.setItem(0, undefined);

  // Treppenecken: vor der Stufe eine quer (außen), hinter ihr eine quer (innen) – StairBlock.getStairsShape
  const STAIR = { east: 0, west: 1, south: 2, north: 3 }, LEFT = { north: "west", west: "south", south: "east", east: "north" }, BACK = { north: "south", south: "north", east: "west", west: "east" };
  const stair = way => BlockPermutation.resolve("minecraft:oak_stairs", { weirdo_direction: STAIR[way] }), spot = { x: at.x, y: at.y, z: at.z - 3 };
  for (const [way, [dx, dz]] of Object.entries(LOOKS)) for (const [side, sign] of [["outer", 1], ["inner", -1]]) for (const hand of ["left", "right"]) {
    clear();
    dimension.setBlockPermutation(spot, stair(way));
    dimension.setBlockPermutation({ x: spot.x + sign * dx, y: spot.y, z: spot.z + sign * dz }, stair(hand === "left" ? LEFT[way] : BACK[LEFT[way]]));
    await wait(2);
    const shape = dimension.getBlock(spot).permutation.getState("minecraft:corner");
    ok(shape === `${side}_${hand}`, `Treppe nach ${way}, ${side} ${hand}: ${shape}`);
    // Läuft neben ihr eine gleiche weiter, bleibt sie gerade; ist die aus anderem Stoff, wird sie hier trotzdem zur Ecke (in Java nicht: Stairs.natural in kaw/structures.py)
    const other = hand === "left" ? LEFT[way] : BACK[LEFT[way]], [ax, az] = LOOKS[side === "outer" ? BACK[other] : other];
    for (const [stuff, wanted] of [["oak", "none"], ["spruce", `${side}_${hand}`]]) {
      dimension.setBlockPermutation({ x: spot.x + ax, y: spot.y, z: spot.z + az }, BlockPermutation.resolve(`minecraft:${stuff}_stairs`, { weirdo_direction: STAIR[way] }));
      await wait(2);
      const now = dimension.getBlock(spot).permutation.getState("minecraft:corner");
      ok(now === wanted, `Treppe nach ${way}, ${side} ${hand}, daneben ${stuff}: ${now}`);
    }
  }
  clear();

  // Zwei gleiche Truhen nebeneinander verbinden sich, sobald die zweite steht (so baut die Siedlung ihre Doppeltruhen); vier in einer Reihe werden zwei Paare
  for (const way of Object.keys(LOOKS)) {
    const along = way === "north" || way === "south" ? "x" : "z", chest = BlockPermutation.resolve("minecraft:chest", { "minecraft:cardinal_direction": way });
    const cells = [0, 1, 2, 3].map(i => ({ ...at, [along]: at[along] - 4 + i })), box = i => dimension.getBlock(cells[i]).getComponent("minecraft:inventory").container;
    clear();
    for (const cell of cells) dimension.getBlock(cell).setPermutation(chest);
    await wait(4);
    box(0).setItem(0, new ItemStack("minecraft:stick", 1));
    box(3).setItem(0, new ItemStack("minecraft:apple", 1));
    ok(box(0).size === 54 && box(1).contains(new ItemStack("minecraft:stick", 1)) && box(2).contains(new ItemStack("minecraft:apple", 1)), `Truhen nach ${way}: ${[0, 1, 2, 3].map(i => box(i).size)}`);
  }
  clear();
}, { seconds: 300 });
