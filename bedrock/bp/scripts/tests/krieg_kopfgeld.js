// Kopfgeld mit einem echten Spieler: Steckbrief nehmen, das Lager der Bande finden, einen Räuber zur Aufgabe zwingen, fesseln, abführen, einsperren, den
// Hauptmann ausliefern oder seinen Ring zur Tafel bringen; Lösegeld; Piraten.
import { BlockPermutation, ItemStack, system, world } from "@minecraft/server";
import { unarmored } from "../core/armor.js";
import { ask, on } from "../core/bus.js";
import { count, total } from "../core/coins.js";
import { alive, health, hurt } from "../core/combat.js";
import { gameTime } from "../core/clock.js";
import { all } from "../core/kinds.js";
import { fightOf } from "../mobs/fight.js";
import { answers, probe } from "./lib/probe.js";
import { openBoard, openPoster } from "../war/bounty/board.js";
import { BOUND, JAILED, YIELDED, captiveOf, freeBandits, ledBy } from "../war/bounty/captive.js";
import { BROKEN, CAMPED, CAPTURED, CLOSED, RING, gangOf, gangs, offers, poster, reward, robbed, setState, turnIn, wantedOn } from "../war/bounty/gangs.js";
import { captain, member } from "../war/bounty/hideout.js";
import { bounty, deliver, freeBunks, offered, openLedger, prisoners, ransom } from "../war/bounty/jail.js";
import { throwKnife } from "../war/bounty/knives.js";
import { rally } from "../war/bounty/pirates.js";
import { stoneSword } from "../war/bounty/blades.js";
import { intruder } from "../war/realm/watch.js";
import { clearing } from "../story/ambush.js";

const say = (...x) => console.warn(`[KAW] Kopfgeld: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 100) / 100 : n)))).join(" ")}`);
const feats = [];
on("feat", ({ id, amount }) => feats.push(id, ...(amount > 1 ? [amount] : [])));
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
/** Hinterher ist keine Bande mehr gesucht: Andere Proben in derselben Welt sähen ihre Lager sonst auf der Karte. */
const forgive = () => gangs().forEach(gang => setState(gang, CLOSED));

probe("Kopfgeld: Steckbrief und Lager", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), board = { x: at.x + 3, y: at.y, z: at.z + 3 };
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  equal([reward(0), reward(400), reward(1000)], [18, 28, 43], "Kopfgeld nach Entfernung");
  const list = offers(dimension, board), again = offers(dimension, board);
  say("Steckbriefe", list);
  ok(list.length >= 2, `nur ${list.length} Steckbriefe`);
  equal(again, list, "dieselben Steckbriefe beim zweiten Hinsehen");
  ok(list.every(o => flat(o, { x: 512, z: 512 }) > 250 && flat(o, { x: 512, z: 512 }) < 1250 && o.state === -1), "Lager außerhalb der Gegend");
  answers(me, [0, "gui.kingdomsatwar.wanted_board.take"]);
  await openBoard(me, dimension, board);
  const paper = [...Array(36).keys()].map(i => me.getComponent("minecraft:inventory").container.getItem(i)).find(s => s?.typeId === "kingdomsatwar:wanted_poster"), wanted = wantedOn(paper), gang = gangOf(wanted?.gang);
  ok(!!gang && gang.reward === list[0].reward && feats.includes("kingdoms/wanted"), `Steckbrief ${JSON.stringify(wanted)}`);
  if (!gang) return;
  equal(offers(dimension, board)[0].state, 0, "vergeben");
  // der Söldner in der Schänke weiß davon; eine überfallene Karawane bringt den Steckbrief ihrer Räuber heim
  const next = ask("wanted", { from: at, radius: 2000 }), note = ask("robbed_caravan", { dimension, table: board, target: { x: at.x + 1500, z: at.z }, loot: 120 }), thief = gangOf(wantedOn(note)?.gang);
  equal([next?.x, next?.z, next?.reward], [gang.x, gang.z, gang.reward], "der nächste Gesuchte");
  ok(thief?.loot === 120 && thief.id !== gang.id && flat(thief, at) > 300, `kein Steckbrief der Karawanenräuber: ${JSON.stringify(thief ?? null)}`);
  await openPoster(me, paper);
  equal(ask("trail", { player: me, poster: paper })?.gang, gang.id, "der Spürhund kennt die Fährte");
  // das Lager entsteht, wenn man näher kommt
  // (im Meer zöge die Bande erst eine Weile umher, bis sie Land findet: Hier soll sie gleich welches haben)
  const land = ["plains", "forest", "savanna", "taiga"].map(id => dimension.calculateClosestBiomeFromSeed({ x: gang.x, y: 64, z: gang.z }, `minecraft:${id}`, { boundingSize: { x: 4096, y: 128, z: 4096 } })).find(Boolean);
  if (land) Object.assign(gang, { x: Math.round(land.x), z: Math.round(land.z) });
  me.addEffect("slow_falling", 20000, { amplifier: 1, showParticles: false });
  me.teleport({ x: gang.x + 12, y: 200, z: gang.z });
  // (ein simulierter Spieler lädt ferne Gegenden nur, solange vor ihm keiner weit weg war: Eine Tickfläche hilft nach)
  // (und findet die Bande dort nur Wasser, zieht sie in irgendeine Richtung weiter: Dann muss das Land mit)
  let held;
  // (kommt das Land nicht in der Zeit, bricht die Probe ab – das Gebiet darf dann nicht liegen bleiben und den nächsten den Platz nehmen)
  system.runTimeout(() => world.tickingAreaManager.getAllTickingAreas().some(area => area.identifier === "kaw_lager") && world.tickingAreaManager.removeTickingArea("kaw_lager"), 160 * 20);
  const hold = () => {
    if (held) world.tickingAreaManager.removeTickingArea("kaw_lager");
    held = { x: gang.x, z: gang.z };
    return world.tickingAreaManager.createTickingArea("kaw_lager", { dimension, from: { x: gang.x - 40, y: 0, z: gang.z - 40 }, to: { x: gang.x + 40, y: 0, z: gang.z + 40 } });
  };
  await hold();
  for (let i = 0; i < 50 && gang.s < CAMPED; i++) {
    await wait(20);
    if (gang.s < CAMPED && (gang.x !== held.x || gang.z !== held.z)) await hold();
    me.teleport({ x: gang.x + 12, y: 200, z: gang.z });
  }
  if (gang.s < CAMPED) world.tickingAreaManager.removeTickingArea("kaw_lager");
  if (!ok(gang.s === CAMPED, `kein Lager: ${JSON.stringify(gang)}, ich ${JSON.stringify({ lebt: alive(me), wo: me.location, Welt: me.dimension.id })}, geladen ${[[0, 0], [20, 20], [-20, 20], [20, -20], [-20, -20]].map(([x, z]) => dimension.isChunkLoaded({ x: gang.x + x, y: 64, z: gang.z + z }))}, Lichtung ${JSON.stringify(clearing(dimension, gang.x, gang.z, 6, 60))}`)) return;
  await wait(20);
  const near = dimension.getEntities({ location: gang, maxDistance: 24, families: ["kaw_bandit"] }), chief = near.find(e => e.id === gang.captain);
  const camp = { Feuer: dimension.getBlock(gang)?.typeId, Kiste: dimension.getBlock({ x: gang.x - 3, y: gang.y, z: gang.z + 2 })?.typeId, Beute: dimension.getBlock({ x: gang.x - 3, y: gang.y, z: gang.z + 2 })?.getComponent("minecraft:inventory")?.container };
  say("Lager", [gang.x, gang.y, gang.z], camp.Feuer, camp.Kiste, `Beute ${camp.Beute ? camp.Beute.size - camp.Beute.emptySlotsCount : "?"}`, near.map(e => `${e.typeId.slice(14)} ${e.nameTag}`));
  ok(camp.Feuer === "minecraft:campfire" && [1, 2, 3].every(up => dimension.getBlock({ x: gang.x, y: gang.y + up, z: gang.z })?.isAir) && !dimension.getBlock({ x: gang.x + 9, y: gang.y + 2, z: gang.z })?.isLiquid, `das Lager steht nicht auf trockenem Land: ${[1, 2, 3].map(up => dimension.getBlock({ x: gang.x, y: gang.y + up, z: gang.z })?.typeId)}`);
  ok(!!chief && near.length >= 3 && near.length <= 5, `Bande: ${near.length}`);
  equal([camp.Feuer, camp.Kiste], ["minecraft:campfire", "minecraft:chest"], "Feuer und Kiste");
  ok(camp.Beute && camp.Beute.emptySlotsCount < camp.Beute.size, "die Kiste ist leer");
  // zwei niedrige Zelte aus Wolltreppen, der First aus Stufen – wie in Java
  const part = (dx, dy, dz) => dimension.getBlock({ x: gang.x + dx, y: gang.y + dy, z: gang.z + dz }), stair = (...p) => [part(...p)?.typeId, part(...p)?.permutation.getState("weirdo_direction")];
  equal([stair(-3, 0, -4), stair(-1, 0, -2), part(-2, 1, -3)?.typeId, stair(2, 0, -2), stair(4, 0, 0), part(3, 1, -1)?.typeId, part(-2, 0, -3)?.typeId, part(3, 1, 3)?.typeId],
    [["minecraft:brown_wool_stairs", 2], ["minecraft:brown_wool_stairs", 3], "minecraft:brown_wool_slab", ["minecraft:light_gray_wool_stairs", 0], ["minecraft:light_gray_wool_stairs", 1], "minecraft:light_gray_wool_slab", "minecraft:red_carpet", "minecraft:lantern"], "Zelte, Decke und Laterne");
  // fällt der Hauptmann, bleibt sein Ring
  for (const e of near) if (e.id !== gang.captain) e.remove();
  chief.addTag("kaw_quest_gang");                                           // (der ergibt sich nicht)
  hurt(chief, 500, me);
  await wait(5);
  const ring = dimension.getEntities({ location: gang, maxDistance: 24, type: "minecraft:item" }).map(e => e.getComponent("minecraft:item")?.itemStack).find(s => s?.typeId === RING);
  ok(!!ring && gang.s === BROKEN, `kein Ring (Zustand ${gang.s})`);
  const before = total(me);
  if (ring) equal(turnIn(me, ring), true, "Ring abgegeben");
  equal([total(me) - before, gang.s, wantedOn(paper).state], [gang.reward, CLOSED, CLOSED], "Kopfgeld ausgezahlt");
  equal(ring && turnIn(me, ring), false, "zweimal gibt es nichts");
  world.tickingAreaManager.removeTickingArea("kaw_lager");
  forgive();
}, { seconds: 150 });

probe("Kopfgeld: Fesseln und Kerker", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  const ledger = { x: at.x - 6, y: at.y, z: at.z - 6 };
  dimension.setBlockType(ledger, "kingdomsatwar:jail_ledger");
  for (const x of [-9, -11]) dimension.setBlockPermutation({ x: at.x + x, y: at.y, z: at.z - 9 }, BlockPermutation.resolve("kingdomsatwar:prison_bunk", { "minecraft:cardinal_direction": "south" }));
  equal(freeBunks(dimension, ledger).length, 2, "zwei freie Pritschen");
  // schwer verwundet ergibt er sich
  const bandit = dimension.spawnEntity("kingdomsatwar:bandit", { x: at.x + 3.5, y: at.y, z: at.z + 0.5 });
  bandit.setDynamicProperty("kaw:yields", true);
  await wait(12);
  const most = health(bandit).effectiveMax;
  const reported = [intruder({ owner: me.id }, bandit)];                    // meldet ihn die Wache einer Siedlung?
  hurt(bandit, most * 3, me);
  await wait(4);
  reported.push(intruder({ owner: me.id }, bandit));
  ok(bandit.isValid && alive(bandit) && captiveOf(bandit)?.s === YIELDED, `ergibt sich nicht: ${JSON.stringify(captiveOf(bandit) ?? null)}`);
  say("ergeben", { Leben: health(bandit).currentValue, von: most, Haltung: [bandit.getProperty("kingdomsatwar:hands"), bandit.getProperty("kingdomsatwar:poses")] });
  await wait(12);                                                          // (der Hieb hat ihn noch geschoben)
  const spot = { ...bandit.location };
  await wait(60);
  ok(flat(bandit.location, spot) < 0.6, "er läuft davon");
  // Fesseln
  me.selectedSlotIndex = 0;
  bag.setItem(0, new ItemStack("kingdomsatwar:shackles", 2));
  me.teleport({ x: bandit.location.x - 1.6, y: at.y, z: bandit.location.z });
  await wait(3);
  await act("lookAtEntity", bandit.id);
  await act("interactEntity", bandit.id);
  await wait(6);
  equal([captiveOf(bandit)?.s, bag.getItem(0)?.amount, bandit.getProperty("kingdomsatwar:hands"), ledBy(me).length], [BOUND, 1, 7, 1], "gefesselt an der Kette");
  // abführen
  for (let i = 0; i < 14; i++) {
    me.teleport({ x: me.location.x - 0.7, y: at.y, z: me.location.z - 0.45 });
    await wait(5);
  }
  await wait(20);
  const behind = flat(bandit.location, me.location);
  const chain = ["x", "y", "z"].map(k => bandit.getProperty(`kingdomsatwar:chain_${k}`)), off = ["x", "y", "z"].map((k, i) => (((chain[i] - me.location[k]) % 128) + 192) % 128 - 64);
  say("abgeführt", { ich: me.location, er: bandit.location, Abstand: behind, Kette: off.map(v => v.toFixed(2)) });
  ok(behind < 5, `er bleibt zurück: ${behind.toFixed(1)}`);
  // an der Eisenkette (die zeichnet er selbst), nicht am Strick des Spiels
  equal([bandit.getProperty("kingdomsatwar:chain"), !!bandit.getComponent("minecraft:leashable")?.isLeashed, Math.hypot(off[0], off[2]) < 0.6 && off[1] > 0.8 && off[1] < 1.3], [1, false, true], `die Kette liegt in seiner Hand (${off})`);
  equal(deliver(me, ledger), 1, "abgeliefert");
  await wait(30);
  equal(bandit.getProperty("kingdomsatwar:chain"), 0, "im Kerker ohne Kette");
  equal([captiveOf(bandit)?.s, bandit.getProperty("kingdomsatwar:rest"), prisoners(dimension, ledger).length, freeBunks(dimension, ledger).length], [JAILED, 2, 1, 1], "sitzt auf der Pritsche");
  equal([...reported, intruder({ owner: me.id }, bandit)], [true, false, false], "die Wache meldet ihn nur, solange er frei ist");
  ok(flat(bandit.location, { x: at.x - 8.5, z: at.z - 8.5 }) < 0.6 && bandit.location.y - at.y < 0.8, `sitzt bei ${JSON.stringify(bandit.location)}`);
  ok(feats.includes("kingdoms/jailer"), "Kerkermeister");
  equal(count(me, "minecraft:lead") + dimension.getEntities({ type: "minecraft:item" }).filter(e => e.getComponent("minecraft:item").itemStack.typeId === "minecraft:lead").length, 0, "eine Leine liegt herum");
  // Lösegeld erst nach einem Tag
  equal([offered(bandit), ransom(bandit), bounty(bandit)], [false, 7, 4], "noch kein Angebot");
  captiveOf(bandit).at = gameTime() - 24001;
  let purse = total(me);
  answers(me, [0, "gui.kingdomsatwar.jail.ransom"]);
  await openLedger(me, dimension, ledger);
  await wait(2);
  equal([total(me) - purse, bandit.isValid], [7, false], "Lösegeld");
  // der gesuchte Hauptmann: allein ergibt er sich, der Richter zahlt sein Kopfgeld samt der Beute der Karawane
  const gang = robbed(dimension, { x: at.x, y: at.y, z: at.z }, { x: 900, z: 300 }, 120), post = poster(gang);
  Object.assign(gang, { x: at.x + 4, y: at.y, z: at.z + 4, s: CAMPED });
  const mate = member(dimension, gang, "bandit", { x: at.x + 8.5, y: at.y, z: at.z + 6.5 }), chief = captain(dimension, gang, gang);
  await wait(12);
  hurt(mate, 1, me);
  fightOf(chief)?.setStyle({ temper: null, move: null, tempo: 1 });
  hurt(chief, unarmored(health(chief).currentValue * 0.8, 8, 2), me);          // (acht Punkte Rüstung, zwei Härte)
  await wait(4);
  ok(!captiveOf(chief), "er ergibt sich, obwohl sein Mann noch steht");
  mate.remove();
  await wait(12);
  hurt(chief, 3, me);
  await wait(4);
  equal(captiveOf(chief)?.s, YIELDED, "der Hauptmann streckt die Waffen");
  me.teleport({ x: chief.location.x - 1.6, y: at.y, z: chief.location.z });
  await wait(3);
  await act("lookAtEntity", chief.id);
  await act("interactEntity", chief.id);
  await wait(6);
  equal([captiveOf(chief)?.s, gang.s, wantedOn(post).state], [BOUND, CAPTURED, CAPTURED], "gefangen");
  equal(deliver(me, ledger), 1, "in den Kerker");
  await wait(5);
  equal([ransom(chief), bounty(chief)], [Math.round(gang.reward * 1.5), gang.reward + 120], "was er wert ist");
  purse = total(me);
  answers(me, [0, "gui.kingdomsatwar.jail.hand_over"]);
  await openLedger(me, dimension, ledger);
  await wait(2);
  equal([total(me) - purse, gang.s, chief.isValid], [gang.reward + 120, CLOSED, false], "ausgeliefert");
  ok(["kingdoms/bounty", "kingdoms/avenged"].every(id => feats.includes(id)), `Fortschritte ${feats}`);
  forgive();
}, { seconds: 90 });

probe("Piraten", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x - 4.5, y: at.y, z: at.z + 0.5 } });
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  const chief = dimension.spawnEntity("kingdomsatwar:pirate_captain", { x: at.x + 5.5, y: at.y, z: at.z + 0.5 }), crew = [-6, -2, 2, 6].map(z => dimension.spawnEntity("kingdomsatwar:pirate", { x: at.x + 8.5, y: at.y, z: at.z + z + 0.5 }));
  await wait(5);
  ok(/^Kapitän /.test(chief.nameTag), `der Kapitän heißt „${chief.nameTag}“`);
  // auf zehn Blöcke: Das Messer verlässt seine Hand und trifft den Spieler
  const struckBy = [], onHit = world.afterEvents.projectileHitEntity.subscribe(e => e.projectile?.isValid !== false && e.getEntityHit()?.entity?.id === me.id && struckBy.push(e.source?.id));
  const knife = throwKnife(chief, me), hand = { ...knife.location };
  await wait(2);
  ok(!knife.isValid || flat(knife.location, hand) > 1.5, `das Messer fliegt nicht: ${JSON.stringify(knife.isValid && knife.location)}`);
  for (let i = 0; i < 6 && !struckBy.length; i++) {
    await wait(8);
    if (!struckBy.length) throwKnife(chief, me);
  }
  world.afterEvents.projectileHitEntity.unsubscribe(onHit);
  ok(struckBy[0] === chief.id, `kein Messer trifft: ${JSON.stringify(struckBy)}`);
  rally(chief, me);
  const came = new Set();
  for (let i = 0; i < 40 && came.size < 4; i++) {
    await wait(5);
    for (const e of crew) if (e.isValid && flat(e.location, me.location) < 5) came.add(e.id);
  }
  const close = came.size;
  say("Mannschaft", { nah: close, Leben: health(me).currentValue });
  ok(close >= 3, `nur ${close} von vier greifen an`);
  hurt(crew[0], 30, me);
  await wait(3);
  ok(!crew[0].isValid || !alive(crew[0]) || !captiveOf(crew[0]), "ein Pirat ergibt sich");
  equal(freeBandits(dimension, at, 40).length, 0, "Piraten sind keine Räuber für den Kerker");
  for (const e of [chief, ...crew]) if (e.isValid) e.remove();
  ok(all("kingdomsatwar:pirate_captain").length === 0, "");
}, { seconds: 40 });

// Hinter einer Mauer sehen sie den Spieler nicht; auf den Ruf des anderen kommen sie trotzdem – und ohne dass sie dafür selbst einen Hieb abbekämen
probe("Räuber rufen einander", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x - 8.5, y: at.y, z: at.z + 0.5 } });
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  dimension.runCommand(`fill ${at.x + 4} ${at.y} ${at.z - 3} ${at.x + 4} ${at.y + 3} ${at.z + 3} stone`);
  for (const [kind, other] of [["bandit_archer", "bandit"], ["pirate", "pirate"]]) {
    const man = dimension.spawnEntity(`kingdomsatwar:${kind}`, { x: at.x + 1.5, y: at.y, z: at.z + 0.5 }), mate = dimension.spawnEntity(`kingdomsatwar:${other}`, { x: at.x + 7.5, y: at.y, z: at.z + 0.5 });
    if (kind !== "pirate") man.setDynamicProperty("kaw:yields", false);
    let struck = 0, took, gone;
    const trail = [], start = system.currentTick, mark = () => mate.isValid && [mate.location.x - at.x, mate.location.y - at.y, mate.location.z - at.z].map(v => Math.round(v * 10) / 10);
    const watch = world.afterEvents.entityHurt.subscribe(e => void (e.hurtEntity.id === mate.id && struck++));
    const loss = world.beforeEvents.entityRemove.subscribe(({ removedEntity: e }) => void (e.id === mate.id && !gone && (gone = { Tick: system.currentTick - start, wo: { ...e.location }, Leben: health(e)?.currentValue, von: new Error().stack?.split("\n").slice(1, 6).join(" < ") })));
    await wait(3);
    hurt(man, 1, me);
    for (let i = 1; i <= 36 && !took; i++) {
      await wait(5);
      if (i % 4 === 0) trail.push(mark());
      if (mate.isValid && flat(mate.location, me.location) < 4.5) took = i * 5;
    }
    world.afterEvents.entityHurt.unsubscribe(watch);
    world.beforeEvents.entityRemove.unsubscribe(loss);
    say("gerufen", { wer: other, Ticks: took ?? null, Hiebe: struck, Weg: trail, fort: gone ?? null });
    ok(took && !struck, `${other} kommt nicht auf den Ruf (${took} Ticks, ${struck} Hiebe): ${JSON.stringify(mark())}`);
    for (const e of [man, mate]) if (e.isValid) e.remove();
  }
}, { seconds: 40 });

probe("Räuber: Axt oder Steinschwert", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  me.setGameMode("Creative");
  const men = Array.from({ length: 24 }, (_, i) => dimension.spawnEntity("kingdomsatwar:bandit", { x: at.x - 6 + (i % 8) * 1.5, y: at.y, z: at.z + 4 + Math.floor(i / 8) * 1.5 }));
  await wait(4);
  const holds = (man, item) => man.isValid && man.runCommand(`testfor @s[hasitem={item=${item},location=slot.weapon.mainhand}]`).successCount > 0;
  const swords = men.filter(man => holds(man, "stone_sword")), axes = men.filter(man => holds(man, "iron_axe"));
  equal([swords.length + axes.length, swords.length > 1 && swords.length < 17], [24, true], `etwa ein Drittel trägt das Steinschwert (${swords.length} von 24)`);
  // derselbe Hieb: sieben statt elf Punkte
  for (const man of men.slice(1)) man.remove();
  const [man] = men, cow = dimension.spawnEntity("minecraft:cow", { x: at.x + 0.5, y: at.y, z: at.z + 1.5 }), life = cow.getComponent("minecraft:health");
  cow.addEffect("health_boost", 400, { amplifier: 40, showParticles: false });
  await wait(4);
  const hit = async () => {
    life.resetToMaxValue();
    await wait(12);
    const full = life.currentValue;
    cow.applyDamage(11, { cause: "entityAttack", damagingEntity: man });
    return full - life.currentValue;
  };
  man.removeTag("kaw_steinschwert");
  const axe = await hit();
  stoneSword(man);
  const sword = await hit();
  ok(axe > 0 && Math.abs(sword / axe - 7 / 11) < 0.02, `das Schwert trifft schwächer: ${axe} und ${sword}`);
  man.remove();
  cow.remove();
}, { seconds: 30 });
