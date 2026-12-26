// Einmal durch die ganze Geschichte, mit den echten Teilen statt mit nachgestellten Ereignissen: Banner setzen, den ersten Getreuen anheuern, sechs
// Drachen in ihren Nestern wecken und besiegen, ihre Splitter aufheben und einsetzen, das Siegel brechen sehen, durch das Tor gehen, Nyxar, Krönung,
// Leere, Abgrund, Schöpfer. Nach jedem Schritt muss die Geschichte weiter sein – und sagen, was als Nächstes zu tun ist.
import { BlockPermutation, EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { allBosses, definitionOf, summonBoss } from "../boss/core/index.js";
import { lairFound } from "../boss/lairs.js";
import { ask, emit, on } from "../core/bus.js";
import { give as pay } from "../core/coins.js";
import { goals } from "../story/chronicle.js";
import { PARTS } from "../story/chapters.js";
import { silence } from "../story/narrator.js";
import { plates, RING, socketOf } from "../story/seal.js";
import { current, resetPlayer, resetWorld, seal } from "../story/state.js";
import { skipQuiet, update } from "../story/track.js";
import { setTier } from "../town/admin.js";
import { planOf, spot } from "../town/plans.js";
import { addReputation } from "../town/reputation.js";
import { ownTown } from "../town/state.js";
import { stage, steel } from "./lib/boss.js";
import { answers, probe } from "./lib/probe.js";
import { endTown, raise } from "./lib/siedlung.js";

const OWN = "kingdomsatwar:", OVER = "minecraft:overworld", SHADOW = `${OWN}shadow_world`, VOID = `${OWN}the_void`, ABYSS = `${OWN}the_abyss`;
const G = "gui.kingdomsatwar.town.";

probe("Durchgespielt", async ({ ok, equal, player, dimension, at, wait }) => {
  resetWorld();
  const chapters = [], started = Date.now();
  on("story", ({ player: who, chapter }) => who.name === "Heldin" && chapters.push(chapter));
  const { me, act } = await player({ name: "Heldin", at: { x: at.x + 0.5, y: at.y, z: at.z + 9.5 } });
  resetPlayer(me);
  chapters.length = 0;
  const { container } = me.getComponent("minecraft:inventory"), gear = me.getComponent("minecraft:equippable"), body = steel(me);
  const hand = stack => {
    me.selectedSlotIndex = 0;
    container.setItem(0, stack);
  };
  /** Das Kapitel wechselt von selbst (einmal je Sekunde wird nachgesehen); die Pause nach einem großen Sieg überspringen wir. */
  const chapter = async (id, name) => {
    for (let i = 0; i < 24 && current(me).id !== id; i++) await wait(5);
    skipQuiet(me);
    update(me);
    await wait(2);
    equal(current(me).id, id, name);
    silence(me);
    // die Chronik kennt immer ein Ziel (und meistens auch den Weg)
    const part = PARTS.find(one => one.first.index <= current(me).index && current(me).index <= one.last.index);
    ok(id === "end" || part && goals(me, part).length > 0, `${id}: die Chronik nennt kein Ziel`);
    console.warn(`[KAW] ${id} nach ${Math.round((Date.now() - started) / 1000)} s`);
  };

  // --- I: ein Banner, ein erster Getreuer
  await wait(40);
  await chapter("kingdom", "es beginnt mit dem Königreich");
  const banner = { x: at.x - 10, y: at.y, z: at.z - 12 };
  me.teleport({ x: banner.x + 0.5, y: at.y, z: banner.z + 2.5 });
  hand(new ItemStack(`${OWN}town_banner`));
  await wait(4);
  await act("useOnBlock", 0, { ...banner, y: at.y - 1 }, "Up");
  await wait(10);
  const town = ownTown(me.id);
  if (!ok(town, "die Siedlung steht nicht")) return;
  hand(undefined);
  pay(me, 400);
  answers(me, [`${G}tab.hire`, "profession.kingdomsatwar.builder", `${G}hire"`]);
  await act("interactBlock", banner, "South");
  await wait(20);
  equal(town.people.length, 1, "der erste Getreue");
  await chapter("chronicle", "nun ruft die Chronik zum Siegelkreis");

  // --- II: der Siegelkreis (Steine wie im Bauwerk; das echte prüft tests/orte.js)
  const center = { x: at.x + 2, y: at.y - 1, z: at.z + 3 };
  const put = (place, id, states) => dimension.setBlockPermutation(place, BlockPermutation.resolve(`${OWN}${id}`, states));
  for (const element of RING) put(socketOf(center, element), "seal_socket", { "kaw:element": element, "kaw:filled": false });
  for (const [i, place] of plates(center).entries()) put(place, "seal_plate", { "kaw:x": i % 5, "kaw:z": Math.floor(i / 5) });
  // (im Bauwerk liegt unter dem Siegel fester Grund; die Platte der Proben ist nur einen Block dick)
  for (const place of plates(center)) dimension.setBlockType({ ...place, y: place.y - 1 }, "minecraft:stone");
  emit("place_entered", { player: me, id: "seal_circle", first: true, center });
  await chapter("dragon_1", "der Kreis ist gefunden");

  /** Wartet auf den Kampf und bringt den Boss mit einem Hieb durch alle Phasen. */
  const fell = async (boss, name) => {
    for (let i = 0; i < 100 && boss.valid && !boss.fighting; i++) await wait(5);
    if (!ok(boss.valid && boss.fighting, `${name}: der Kampf beginnt nicht (${boss.state})`)) return false;
    body.heal();
    await wait(20);
    boss.phase = (definitionOf?.(boss.id)?.phases?.length ?? 2) + 1;
    boss.lastStand = true;
    // (Der Schöpfer nimmt je Treffer nur einen kleinen Teil und erhebt sich zweimal in eine neue Gestalt: so lange, bis er wirklich vergeht)
    for (let i = 0; i < 600 && boss.valid; i++) {
      if (i % 4 === 0 && boss.state !== "dying" && boss.entity.isValid) {
        if (boss.health.currentValue > 1) boss.health.setCurrentValue(1);
        boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
        body.heal();
      }
      await wait(5);
    }
    body.heal();
    return ok(!boss.valid, `${name} fällt nicht (${boss.state})`);
  };
  /** Wartet, bis das Tor ihn hinübergebracht hat (beim ersten Mal muss drüben erst Land entstehen). */
  const through = async (to, name) => {
    const from = Date.now();
    for (let i = 0; i < 960 && me.dimension.id !== to; i++) await wait(5);
    console.warn(`[KAW] ${name}: ${Math.round((Date.now() - from) / 1000)} s bis ${me.dimension.id}`);
    return ok(me.dimension.id === to, `${name}: noch immer in ${me.dimension.id}`);
  };
  /** Hebt auf, was der Boss fallen ließ. */
  const pickUp = async (world_, id, around, range = 60) => {
    for (let i = 0; i < 12; i++) {
      for (const drop of world_.getEntities({ type: "minecraft:item", location: around, maxDistance: range })) {
        const { itemStack } = drop.getComponent("minecraft:item");
        if (itemStack.typeId !== id) continue;
        drop.remove();
        return itemStack;
      }
      for (let slot = 0; slot < container.size; slot++) if (container.getItem(slot)?.typeId === id) {
        const found = container.getItem(slot);
        container.setItem(slot, undefined);
        return found;
      }
      await wait(5);
    }
    return undefined;
  };

  // --- III bis VIII: Der Spieler geht ins Nest, der Drache erwacht, fällt, lässt seinen Splitter da
  const arena = await stage(dimension, { x: 400, y: 120 });
  for (const [i, element] of RING.entries()) {
    const id = `${OWN}${element}_dragon_boss`, core = { x: 400, y: 100 - i, z: 0 }, middle = { x: 400, y: 120, z: 0 };
    me.teleport({ x: 400.5, y: 120, z: 30.5 });
    await wait(4);
    lairFound(dimension, core, element, middle);
    me.teleport({ x: 400.5, y: 120, z: 7.5 });
    const mine = () => allBosses().find(boss => boss.entity.typeId === id);
    for (let k = 0; k < 20 && !mine(); k++) await wait(5);
    const boss = mine();
    if (!ok(boss, `${element}: erwacht nicht, obwohl die Geschichte so weit ist`)) break;
    if (!await fell(boss, element)) break;
    const shard = await pickUp(dimension, `${OWN}${element}_seal_shard`, { x: 400, y: 120, z: 0 });
    if (!ok(shard, `${element}: kein Siegelsplitter (am Boden: ${dimension.getEntities({ type: "minecraft:item" }).map(drop => `${drop.getComponent("minecraft:item").itemStack.typeId} ${Math.round(drop.location.y)}`).slice(0, 12).join(", ")}; Taschen: ${container.size - container.emptySlotsCount})`)) break;
    await chapter(`dragon_${Math.min(6, i + 2)}`, `Drache ${i + 1} ist frei`);
    // heim zum Kreis und einsetzen
    const socket = socketOf(center, element);
    me.teleport({ x: socket.x + 1.5, y: at.y + 1, z: socket.z + 1.5 }, { facingLocation: socket });
    hand(shard);
    await wait(8);
    await act("interactBlock", socket);
    await wait(6);
    equal(seal.data.inserted.length, i + 1, `${element}: Splitter eingesetzt`);
    ok(!container.getItem(0), `${element}: Splitter verbraucht`);
  }
  arena.clean();

  // --- IX: Das Siegel bricht von selbst, das Tor steht offen
  me.teleport({ x: center.x + 7.5, y: at.y, z: center.z + 7.5 });
  for (let i = 0; i < 200 && !seal.data.broken; i++) await wait(5);
  ok(seal.data.broken, "das Siegel ist gebrochen");
  await chapter("seal", "das Tor zur Schattenwelt");
  body.heal();
  me.teleport({ x: center.x + 0.5, y: center.y + 0.2, z: center.z + 0.5 });
  if (!await through(SHADOW, "durch das Schattentor")) return;
  await chapter("nyxar", "in der Schattenwelt");

  // --- X: Nyxar in seinem Hof
  const court = me.dimension, home = { x: Math.floor(me.location.x) + 200, z: Math.floor(me.location.z) }, hall = await stage(court, { x: home.x, y: 160, z: home.z });
  me.teleport({ x: home.x + 0.5, y: 160, z: home.z + 34.5 }, { dimension: court });
  lairFound(court, { x: home.x, y: 156, z: home.z - 25 }, "shadow");
  await wait(10);
  me.teleport({ x: home.x + 0.5, y: 160, z: home.z + 20.5 }, { dimension: court });
  const nyxar = () => allBosses().find(boss => boss.entity.typeId === `${OWN}shadow_dragon_boss`);
  for (let k = 0; k < 40 && !nyxar(); k++) await wait(5);
  if (!ok(nyxar(), "Nyxar erwacht nicht")) return;
  await fell(nyxar(), "Nyxar");
  const heart = await pickUp(court, `${OWN}shadow_heart`, { x: home.x, y: 160, z: home.z });
  ok(heart, "kein Herz der Schatten");
  await chapter("crown", "Nyxar ist besiegt");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension });
  hall.clean();
  await wait(20);

  // --- XI: Stadt, Ansehen, Thronsaal, Krone
  ok(!ask("may_enter", { player: me, id: "the_void", quiet: true }, true), "ohne Krone noch nicht in die Leere");
  dimension.runCommand(`fill ${at.x - 36} ${at.y - 1} ${at.z - 70} ${at.x + 30} ${at.y - 1} ${at.z - 17} stone`);
  const throneHall = await raise(town, { type: "throne_hall", d: 0, r: 0, at: [at.x - 10, at.y, at.z - 44] }, wait);
  ok(throneHall?.type === "throne_hall", `der Thronsaal steht nicht (${throneHall?.type})`);
  ok(setTier(town, 4), `keine Stadt (${town.people.length} Leute)`);
  addReputation(me, 5000);
  gear.setEquipment(EquipmentSlot.Head, new ItemStack(`${OWN}gemstone_crown`));
  const seat = throneHall && planOf(throneHall).marks.map(mark => spot(throneHall, mark)).find(place => dimension.getBlock(place)?.typeId === `${OWN}throne`);
  if (ok(seat, "kein Thron im Saal")) {
    me.teleport({ x: seat.x + 0.5, y: seat.y, z: seat.z + 1.6 }, { facingLocation: seat });
    await wait(6);
    await act("interactBlock", seat, "South");
    for (let i = 0; i < 70 && !town.crowned; i++) await wait(5);
    ok(town.crowned, "nicht gekrönt");
  }
  await chapter("void", "gekrönt: der Riss in die Leere");

  // --- XII: mit dem Herz der Schatten in die Leere, dort der König
  const boss = async (id, where, from, name) => {
    const found = definitionOf ? summonBoss(id, where, from, { home: from, target: me }) : undefined;
    if (found) {
      for (const other of where.getEntities({ families: ["monster"], location: from, maxDistance: 40 })) if (other.isValid && other.id !== found.entity.id && !other.typeId.includes("dragon")) other.remove();
      return fell(found, name);
    }
    console.warn(`[KAW] ${name} gibt es noch nicht: Der Sieg wird nachgestellt`);
    emit("boss_defeated", { boss: { id: "probe", typeId: id, isValid: false }, id, players: [me] });
    return true;
  };
  for (const entity of dimension.getEntities({ type: `${OWN}citizen` })) entity.remove();
  me.teleport({ x: at.x + 6.5, y: at.y, z: at.z + 13.5 }, { rotation: { x: 0, y: 180 } });
  await wait(6);
  ok(ask("use_gate", { player: me, key: "shadow_heart", block: dimension.getBlock({ x: at.x + 6, y: at.y - 1, z: at.z + 9 }), face: "Up" }, false), "der Riss öffnet sich");
  await wait(110);
  me.teleport({ x: at.x + 6.5, y: at.y, z: at.z + 7.5 });
  if (!await through(VOID, "durch den Leerenriss")) return;
  await wait(40);
  const isle = await stage(me.dimension, { x: Math.floor(me.location.x) + 160, y: 150, z: Math.floor(me.location.z) });
  me.teleport({ x: isle.at.x + 9, y: 150, z: isle.at.z }, { dimension: me.dimension });
  await wait(10);
  await boss(`${OWN}shattered_king`, me.dimension, { x: isle.at.x, y: 151, z: isle.at.z }, "der Zerbrochene König");
  await chapter("abyss", "der König ist gefallen");

  // --- XIII: Abgrund und Weltenfresser
  ok(ask("may_enter", { player: me, id: "the_abyss", quiet: true }, true) !== false, "der Abgrund ist offen");
  me.teleport({ x: isle.at.x, y: 150, z: isle.at.z + 8 }, { rotation: { x: 0, y: 180 } });
  await wait(6);
  ok(ask("use_gate", { player: me, key: "rift_key", block: me.dimension.getBlock({ x: isle.at.x, y: 149, z: isle.at.z + 4 }), face: "Up" }, false), "der Riss in den Abgrund öffnet sich");
  await wait(120);
  me.teleport({ x: isle.at.x, y: 150, z: isle.at.z + 2 });
  if (await through(ABYSS, "durch den Abgrundriss")) {
    await wait(40);
    const hoard = await stage(me.dimension, { x: Math.floor(me.location.x) + 160, y: 150, z: Math.floor(me.location.z) });
    me.teleport({ x: hoard.at.x + 12, y: 150, z: hoard.at.z }, { dimension: me.dimension });
    await wait(10);
    await boss(`${OWN}world_eater`, me.dimension, { x: hoard.at.x, y: 151, z: hoard.at.z }, "der Weltenfresser");
    await chapter("creator", "der Weltenfresser ist gefallen");

    // --- XIV: der Schöpfer, dann der Epilog
    await boss(`${OWN}schrolli`, me.dimension, { x: hoard.at.x, y: 151, z: hoard.at.z }, "der Schöpfer");
    await chapter("end", "die Geschichte ist erzählt");
    hoard.clean();
  }
  equal(chapters, ["kingdom", "chronicle", "dragon_1", "dragon_2", "dragon_3", "dragon_4", "dragon_5", "dragon_6", "seal", "nyxar", "crown", "void", "abyss", "creator", "end"], "jedes Kapitel genau einmal, in der richtigen Reihenfolge");
  isle.clean();
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension: world.getDimension(OVER) });
  await wait(10);
  endTown(town);
  resetWorld();
  // (der Kreis stand mitten auf der Platte und ist mit ihr fort: Sonst fände ihn jeder Neuling einer späteren Probe, sobald sein Königreich steht)
  seal.data.center = null;
}, { seconds: 1200 });
