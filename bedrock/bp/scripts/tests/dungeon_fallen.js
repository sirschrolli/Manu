// Ein Dungeon, durch einen echten Schlund betreten: jede Falle löst aus, die besonderen Räume tun, was sie sollen, die Spiegelkammer erwacht und
// zerspringt, nichts lässt sich abbauen – und zuletzt stürzt er ein, begräbt, wer darin ist, und verschüttet den Schlund.
import { BlockPermutation, BlockVolume, ItemStack, system, world } from "@minecraft/server";
import { trigger } from "../blocks/secrets.js";
import { gameTime } from "../core/clock.js";
import { heal } from "../core/combat.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { DungeonPlan_Kind as Kind } from "../dungeon/generated/plan.js";
import { DungeonFurnisher, DungeonTraps_Type as Type } from "../dungeon/generated/rooms.js";
import { prepareRoom } from "../dungeon/construction.js";
import { boxOf, doorsOf } from "../dungeon/floors.js";
import { mark, marked } from "../dungeon/loot.js";
import { arms } from "../dungeon/mirror/chamber.js";
import { gateAt, sendHome } from "../dungeon/passage.js";
import { entryOf } from "../dungeon/realm.js";
import { create, dungeonOf, forget } from "../dungeon/record.js";
import { tap, wish } from "../dungeon/rooms.js";
import { spotIn } from "../dungeon/spots.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { layoutOf } from "../dungeon/traps.js";
import { mayBreak } from "../dungeon/wards.js";
import { until } from "./lib/dungeon.js";
import { foot } from "./lib/foot.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
probe("Dungeon: Schlund, Fallen, Räume", async ({ ok, equal, player, wait, dimension: over, at: middle }) => {
  const { me, act } = await player(), life = me.getComponent("minecraft:health"), bag = me.getComponent("minecraft:inventory").container, worn = me.getComponent("minecraft:equippable");
  // (kleine Heilungen: Zählt das Spiel auch Bruchteile?)
  life.setCurrentValue(10);
  heal(me, 0.6);
  console.warn(`[KAW] Leben 10 und 0,6 dazu: ${life.currentValue}`);
  life.resetToMaxValue();

  // ---- Durch den Schlund: drei breit, vier hoch
  const x = Math.floor(middle.x) + 6, y = Math.floor(middle.y), z = Math.floor(middle.z), door = BlockPermutation.resolve(`${OWN}dungeon_gate`, { "kaw:axis": "x", "kaw:theme": "crypt" });
  for (let dx = -1; dx <= 1; dx++) for (let dy = 0; dy < 4; dy++) over.setBlockPermutation({ x: x + dx, y: y + dy, z }, door);
  // (derselbe Schlund, aber ein bekannter Grundriss: ein Irrgarten mit allen Fallen)
  const dungeon = create({ gate: { d: over.id, x, y, z, axis: "x" }, theme: DungeonTheme.CRYPT, seed: 9, banes: [DungeonBane.CAT_EYES], stage: 0 }), { dimension, plan, corner } = dungeon;
  me.teleport({ x: x + 0.5, y, z: z - 2.5 }, { rotation: { x: 0, y: 0 } });
  await wait(45);
  me.teleport({ x: x + 0.5, y, z: z + 0.2 });
  equal(gateAt(me)?.theme, "crypt", "Schlund");
  if (!ok(await until(() => dungeon.contains(me), 500), "Der Schlund führt nirgendwohin")) return forget(dungeon);
  await wait(15);
  const home = dungeon.returnOf(me);
  ok(home && home.z < z - 1 && home.yaw === 180 && home.d === over.id, `Rückweg: ${JSON.stringify(home)}`);

  // ---- Was ihn trifft, zählt nach Ursache; die Gegner bleiben draußen
  let wounds = [];
  const watcher = world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage, damageSource }) => hurtEntity.isValid && hurtEntity.id === me.id && wounds.push(damageSource.cause) && damage);
  const sweeper = system.runInterval(() => {
    for (const mob of dimension.getEntities({ tags: ["kaw_dungeon_mob"] })) if (mob.typeId !== `${OWN}mirror_image`) mob.remove();
  }, 5);
  const calm = async () => {
    for (const { typeId } of me.getEffects()) me.removeEffect(typeId);
    life.resetToMaxValue();
    wounds = [];
    await wait(12);
  };
  try {
    await inside();
  } finally {
    world.afterEvents.entityHurt.unsubscribe(watcher);
    system.clearRun(sweeper);
    if (dungeon.contains(me)) sendHome(me, dungeon);
    for (let dx = -1; dx <= 1; dx++) for (let dy = 0; dy < 4; dy++) over.setBlockType({ x: x + dx, y: y + dy, z }, "minecraft:air");
    forget(dungeon);
  }
  async function inside() {
    const rooms = plan.rooms().filter(room => room.floor === 0), find = type => rooms.find(room => layoutOf(dungeon, room)?.type === Type[type]), place = ({ x: lx, y: ly, z: lz }) => ({ x: corner.x + lx + 0.5, y: ly, z: corner.z + lz + 0.5 });
    const goInto = async (room, to) => {
      await prepareRoom(dungeon, room);
      await until(() => dungeon.built(room), 200);
      me.teleport(typeof to === "function" ? to() : to, { keepVelocity: false });
      await wait(4);
    };
    for (const [type, stand, cause, effect] of [["SPIKE_FIELD", l => l.spikes[l.spikes.length >> 1], "contact", "slowness"], ["CORRIDOR", l => l.spikes[l.spikes.length >> 1], "contact", "slowness"], ["VENTS", l => l.ventsA[0] && { ...l.ventsA[0], y: l.y0 }, "contact", "poison"],
      ["DART_GALLERY", l => ({ x: l.darts[0].pos.x + 2 * l.darts[0].facing.x, y: l.y0, z: l.darts[0].pos.z + 2 * l.darts[0].facing.z }), "projectile"]]) {
      const room = find(type), layout = room && layoutOf(dungeon, room);
      if (!ok(layout, `keine Falle ${type}`)) continue;
      await goInto(room, place(stand(layout)));
      await calm();
      ok(await until(() => wounds.includes(cause) && (!effect || me.getEffect(effect)), 200), `${type}: nichts geschieht (${wounds}, ${me.getEffects().map(e => e.typeId)}, ${dimension.getBlock(me.location)?.typeId}, y ${me.location.y} statt ${layout.y0})`);
    }
    const pit = find("PIT"), grave = pit && layoutOf(dungeon, pit);
    if (ok(grave, "keine Grube")) {
      const plate = place(grave.crumble[0]), below = { x: Math.floor(plate.x), y: grave.y0 - 1, z: Math.floor(plate.z) };
      await goInto(pit, { ...plate, y: grave.y0 });
      ok(await until(() => dimension.getBlock(below)?.isAir, 60), `Die Platte bricht nicht: ${dimension.getBlock(below)?.typeId}, Spieler ${JSON.stringify(me.location)}`);
      ok(await until(() => me.location.y < grave.y0 - 1.5, 60), `Er fällt nicht: ${me.location.y}`);
      me.teleport(entryOf(dungeon, 0));
      ok(await until(() => dimension.getBlock(below)?.isAir === false, 300), "Die Platte kommt nicht wieder");
    }
    me.teleport(entryOf(dungeon, 0), { keepVelocity: false });
    await calm();

    // ---- Unter dem Bann bricht nichts
    const wall = dimension.getBlock({ x: Math.floor(me.location.x), y: Math.floor(me.location.y) - 1, z: Math.floor(me.location.z) });
    ok(mayBreak(me, wall, undefined) !== true, "Der Boden lässt sich abbauen");
    await act("breakBlock", wall.location, "Up");
    await wait(60);
    equal(dimension.getBlock(wall.location)?.typeId, wall.typeId, "Der Boden ist fort");

    // ---- Altar, Brunnen, verschlossene Truhe (hierher gestellt: Sie stehen auch in eigenen Räumen)
    const here = entryOf(dungeon, 0), spot = { x: Math.floor(here.x) + 2, y: Math.floor(here.y), z: Math.floor(here.z) }, put = (id, states) => {
      dimension.setBlockPermutation(spot, BlockPermutation.resolve(OWN + id, states));
      return dimension.getBlock(spot);
    }, hand = stack => worn.setEquipment("Mainhand", stack);
    hand(undefined);
    equal(tap(me, put("sacrifice_altar", { "kaw:lit": true }), undefined), "blood", "Altar: Blut");
    await wait(2);
    equal([Math.round(life.currentValue), me.getEffect("strength")?.amplifier, dimension.getBlock(spot).permutation.getState("kaw:lit")], [14, 0, false], "Altar: Blut, Kraft, erloschen");
    equal(tap(me, dimension.getBlock(spot), undefined), undefined, "Altar: zweites Opfer");
    await calm();
    hand(new ItemStack("minecraft:diamond", 2));
    equal([tap(me, put("sacrifice_altar", { "kaw:lit": true }), worn.getEquipment("Mainhand")), me.getEffect("strength")?.amplifier, worn.getEquipment("Mainhand")?.amount], ["great", 1, 1], "Altar: Diamant");
    await calm();
    for (const wanted of ["blessing", "healing", "gift", "curse", "wrath"]) {
      hand(new ItemStack(`${OWN}silver_coin`, 3));
      equal([wish(me, put("wishing_well", { "kaw:wishes": 3 }), worn.getEquipment("Mainhand"), wanted), worn.getEquipment("Mainhand")?.amount, dimension.getBlock(spot).permutation.getState("kaw:wishes")], [wanted, wanted === "gift" ? 4 : 2, 2], `Brunnen: ${wanted}`);
      await wait(1);
    }
    equal(wish(me, put("wishing_well", { "kaw:wishes": 0 }), worn.getEquipment("Mainhand")), undefined, "Der leere Brunnen");
    for (const mob of dimension.getEntities({ location: here, maxDistance: 8, families: ["monster"] })) mob.remove();
    hand(undefined);
    equal(tap(me, put("dungeon_locked_chest", { "minecraft:cardinal_direction": "west" }), undefined), false, "Verschlossene Truhe ohne Schlüssel");
    hand(new ItemStack(`${OWN}vault_key`));
    equal(tap(me, dimension.getBlock(spot), worn.getEquipment("Mainhand")), true, "Verschlossene Truhe mit Schlüssel");
    const chest = dimension.getBlock(spot).getComponent("minecraft:inventory")?.container, loot = chest ? Array.from({ length: chest.size }, (_, i) => chest.getItem(i)).filter(s => s) : [];
    ok(loot.length && loot.every(marked) && !worn.getEquipment("Mainhand"), `Beute der verschlossenen Truhe: ${loot.length}`);
    chest?.clearAll();
    dimension.setBlockType(spot, "minecraft:air");
    await calm();

    // ---- Die Spiegelkammer
    const hall = rooms.find(room => room.kind === Kind.MIRROR);
    if (ok(hall, "keine Spiegelkammer")) {
      bag.clearAll();
      bag.setItem(4, new ItemStack("minecraft:iron_sword"));
      bag.setItem(5, new ItemStack("minecraft:bow"));
      equal(arms(me, 3, [], false).map(s => s?.typeId), ["minecraft:bow", "minecraft:iron_sword", undefined], "Womit sie kämpfen");
      const glass = DungeonFurnisher.mirrorDoor(plan, dungeon.index, hall).map(b => ({ x: b.x, y: b.y, z: b.z }));
      await goInto(hall, () => spotIn(dungeon, hall));
      const images = () => dimension.getEntities({ type: `${OWN}mirror_image`, tags: [`kaw_dungeon_mirror_${hall.id}`] }).filter(e => e.getComponent("minecraft:health")?.currentValue > 0);
      ok(await until(() => images().length === 1, 100), `Spiegelbilder: ${images().length}`);
      ok(glass.every(b => !dimension.getBlock(b)?.isAir), "Der große Spiegel fehlt");
      const [image] = images();
      me.addEffect("resistance", 2000, { amplifier: 4, showParticles: false });
      if (image) {
        await wait(8);                                                     // (sein Leben bekommt es ein paar Ticks nach dem Erscheinen)
        const health = image.getComponent("minecraft:health"), full = health.currentValue;
        hand(new ItemStack("minecraft:iron_sword"));
        image.applyDamage(5, { cause: "entityAttack", damagingEntity: me });
        equal(health.currentValue, full, "Spiegelbild: Das falsche Eisen verwundet es");
        await wait(12);
        hand(new ItemStack("minecraft:bow"));
        image.applyDamage(5, { cause: "entityAttack", damagingEntity: me });
        ok(health.currentValue < full, `Spiegelbild: Der eigene Bogen verwundet es nicht (${health.currentValue} von ${full})`);
        for (let i = 0; i < 10 && images().length; i++) {
          await wait(12);
          if (image.isValid) image.applyDamage(100, { cause: "entityAttack", damagingEntity: me });
        }
        ok(await until(() => glass.every(b => dimension.getBlock(b)?.isAir), 80), "Der große Spiegel zerspringt nicht");
      }
      me.teleport(here);
      await calm();
    }
    // ---- Die verborgene Kammer: Der Leuchter (oder das lockere Buch) nebenan öffnet sie, dann führt ein Weg hinein
    const secret = rooms.find(room => room.kind === Kind.SECRET);
    if (ok(secret, "keine verborgene Kammer")) {
      await goInto(secret, () => spotIn(dungeon, secret));
      const inside_ = { ...me.location }, boxes = [secret, ...[...doorsOf(plan, dungeon.index, secret)].map(door => door.other).filter(other => other)].map(room => boxOf(dungeon.index, room));
      const box = { x0: Math.min(...boxes.map(b => b.x0)), x1: Math.max(...boxes.map(b => b.x1)), z0: Math.min(...boxes.map(b => b.z0)), z1: Math.max(...boxes.map(b => b.z1)) }, y0 = boxes[0].y0;
      const switches = [...dimension.getBlocks(new BlockVolume({ x: box.x0, y: y0 - 1, z: box.z0 }, { x: box.x1, y: y0 + 5, z: box.z1 }), { includeTypes: ["candle_sconce", "torch_sconce", "loose_book"].map(name => OWN + name) }, true).getBlockLocationIterator()];
      const next = [...doorsOf(plan, dungeon.index, secret)].find(door => door.other)?.other, from = next && spotIn(dungeon, next);
      if (ok(switches.length && from, `kein Schalter neben der verborgenen Kammer (${switches.length})`)) {
        const shut = await foot(dimension, from, inside_, box);
        // (ein zweiter Schalter in Reichweite schlösse es wieder)
        for (const at of switches) if (trigger(dimension.getBlock(at)) === "opened") break;
        await wait(40);
        const free = await foot(dimension, from, inside_, box);
        equal([shut.reached, free.reached], [false, true], "Geheimgang zu, dann offen");
      }
      me.teleport(here);
      await calm();
    }
    const deep = rooms.find(room => room.kind === Kind.DARK) ?? plan.rooms().find(room => room.kind === Kind.DARK);
    if (deep) {
      await goInto(deep, () => spotIn(dungeon, deep));
      ok(await until(() => me.getEffect("darkness"), 60), "Dunkelkammer: Es ist hell");
      me.teleport(here);
      await calm();
    }

    // ---- Der Einsturz: Er begräbt, wer darin ist; die Beute ist fort, vom Mitgebrachten bleibt die Hälfte; der Schlund ist verschüttet
    bag.clearAll();
    bag.setItem(10, mark(new ItemStack("minecraft:gold_ingot", 5)));
    bag.setItem(11, new ItemStack("minecraft:dirt", 10));
    dungeon.data.doom = gameTime() + 50;
    ok(await until(() => life.currentValue <= 0, 200), `Der Einsturz begräbt niemanden: ${life.currentValue}, ${JSON.stringify(dungeon.data.doom - gameTime())}`);
    await wait(20);
    await act("respawn");
    ok(await until(() => me.isValid && me.dimension.id === over.id && life.currentValue > 0, 200), "Nach dem Tod nicht erwacht");
    await wait(15);
    ok(Math.hypot(me.location.x - home.x, me.location.z - home.z) < 2, `Er steht nicht vor dem Schlund: ${JSON.stringify(me.location)} statt ${JSON.stringify(home)}`);
    const after = me.getComponent("minecraft:inventory").container;
    equal([after.getItem(10)?.typeId, after.getItem(11)?.amount], [undefined, 5], "Nach dem Tod im Gepäck");
    ok(await until(() => dungeon.buried, 100) && over.getBlock({ x, y, z })?.typeId !== `${OWN}dungeon_gate`, "Der Schlund steht noch offen");
    equal(dungeonOf(me), undefined, "noch im Dungeon");
  }
}, { seconds: 150 });
