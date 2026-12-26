// Aufträge an einem echten Spieler: beim Herold annehmen, jagen, bringen, abgeben – und eine ganze Questreihe mit Wagen, Lager und Hauptmann.
import { ItemStack, world } from "@minecraft/server";
import { answer, ask, emit, on } from "../core/bus.js";
import { total } from "../core/coins.js";
import { openBoard } from "../story/board.js";
import * as chains from "../story/chains.js";
import { accept, canTake, heroLevel, log, MAX_ACTIVE, matches, ready, refresh, resetQuests, roll, take, template, TEMPLATES, tiers, turnIn } from "../story/quests.js";
import { summonBoss } from "../boss/core/index.js";
import { reset } from "../progress/store.js";
import { CELL, enter, PEOPLED, placeById, strike } from "../world/places.js";
import { steel } from "./lib/boss.js";
import { answers, probe } from "./lib/probe.js";
import { away } from "./lib/wieder.js";

const known = id => {
  try {
    return !!new ItemStack(id);
  } catch {
    return false;
  }
};

probe("Aufträge", async ({ ok, equal, player, dimension, at, wait }) => {
  // --- die Regeln
  equal(TEMPLATES.length, 34, "Vorlagen");
  equal([tiers(0), tiers(30), tiers(80)], [[1, 1, 1], [1, 2, 2], [2, 3, 3]], "Stufen der Angebote");
  equal(TEMPLATES.filter(entry => entry.item && !known(entry.item)).map(entry => entry.item), [], "alle Waren gibt es");
  for (const entry of TEMPLATES) {
    const quest = roll(entry);
    ok(quest.amount >= entry.min && quest.amount <= entry.max && quest.coins >= 9 && quest.coins % 9 === 0 && quest.coins <= 190, `${entry.id}: ${JSON.stringify(quest)}`);
  }
  const small = TEMPLATES.filter(entry => entry.tier === 1).map(entry => [entry, roll(entry, 0.5)]);
  ok(small.every(([{ min, max }, quest]) => quest.amount >= min / 2 && quest.amount <= max / 2 + 1 && quest.coins === 9 && quest.xp <= 60 && quest.reputation === 2), `der allererste ist halb so groß: ${JSON.stringify(small.map(([, quest]) => quest))}`);
  const paid = { hero_xp: 0, reputation: 0 }, done = [], feats = [];
  for (const name of ["hero_xp", "reputation"]) on(name, ({ player, amount }) => player.name === "Auftrag" && (paid[name] += amount));
  on("quest_done", ({ player, id }) => player.name === "Auftrag" && done.push(id));
  on("feat", ({ player, id }) => player.name === "Auftrag" && feats.push(id));

  const { me, act } = await player({ name: "Auftrag" });
  await wait(20);
  resetQuests(me);
  chains.resetChains(me);
  const { container } = me.getComponent("minecraft:inventory");
  const herald = dimension.spawnEntity("kingdomsatwar:guild_herald", { x: at.x + 0.5, y: at.y, z: at.z + 3 });
  await wait(10);

  // --- antippen, Angebot ansehen, annehmen
  answers(me, [0, "gui.kingdomsatwar.quests.accept"]);
  await act("interactEntity", herald.id);
  await wait(10);
  const mine = log(me);
  equal([mine.offers.length, mine.active.length], [2, 1], "angenommen: zwei Angebote bleiben");
  equal(new Set([...mine.offers, ...mine.active].map(quest => quest.id)).size, 3, "drei verschiedene");
  equal(refresh(me).offers.length, 2, "am selben Tag nichts Neues");
  mine.day -= 1;
  equal(refresh(me).offers.length, 3, "am nächsten Tag drei neue");

  // --- bringen: erst zu wenig, dann genug, dann der Lohn
  mine.active = [];
  mine.offers = [];
  const wood = { id: "iron", amount: 12, progress: 0, coins: 27, xp: 100, reputation: 4 };
  mine.active.push(wood);
  const ware = template(wood).item;
  container.addItem(new ItemStack(ware, 11));
  ok(!ready(me, wood) && !turnIn(me, wood), "elf sind zu wenig");
  container.addItem(new ItemStack(ware, 3));
  const before = total(me);
  answers(me, ["quest.kingdomsatwar.iron", "gui.kingdomsatwar.quests.turn_in"]);
  await openBoard(me, herald);
  equal(total(me) - before, 27, "Münzen");
  equal([paid.hero_xp, paid.reputation], [100, 4], "Heldenerfahrung und Ansehen");
  equal(done, ["iron"], "angesagt");
  ok(feats.includes("kingdoms/quest"), "Fortschritt gemeldet");
  let left = 0;
  for (let i = 0; i < container.size; i++) if (container.getItem(i)?.typeId === ware) left += container.getItem(i).amount;
  equal(left, 2, "zwei bleiben übrig");

  // --- jagen
  const hunt = TEMPLATES.find(entry => entry.target === "undead") ?? TEMPLATES.find(entry => entry.target);
  const watch = { ...roll(hunt), amount: 2 };
  mine.active.push(watch);
  const zombie = dimension.spawnEntity("minecraft:zombie", { x: at.x - 5, y: at.y, z: at.z });
  const cow = dimension.spawnEntity("minecraft:cow", { x: at.x - 5, y: at.y, z: at.z + 2 });
  ok(matches("overworld", zombie) && matches("undead", zombie) && !matches("nether", zombie) && !matches("overworld", cow) && !matches("miniboss", zombie), "Beute erkannt");
  emit("enemy_killed", { player: me, entity: zombie, id: zombie.typeId });
  emit("enemy_killed", { player: me, entity: cow, id: cow.typeId });
  equal(watch.progress, 1, "nur der Wiedergänger zählt");
  emit("enemy_killed", { player: me, entity: zombie, id: zombie.typeId });
  ok(ready(me, watch) && turnIn(me, watch), "Jagd abgegeben");
  zombie.remove();
  cow.remove();
  // --- höchstens drei zugleich
  mine.active = [];
  for (const entry of TEMPLATES.slice(0, 3)) take(me, roll(entry));
  ok(mine.active.length === MAX_ACTIVE && !canTake(me, roll(TEMPLATES[5])) && !accept(me, mine.offers[0]), "drei sind genug");
  mine.active = [];

  // --- die Karawane: Spur, Bande, Schatulle
  const spot = { x: at.x + 36, y: at.y - 10, z: at.z + 36 };
  dimension.runCommand(`fill ${spot.x - 12} ${spot.y} ${spot.z - 12} ${spot.x + 12} ${spot.y} ${spot.z + 12} grass_block`);
  const caravan = chains.CHAINS.find(chain => chain.id === "caravan");
  answers(me, ["quest.kingdomsatwar.chain.caravan.title", "gui.kingdomsatwar.chains.start"]);
  await openBoard(me, herald);
  equal([chains.log(me).active, chains.stepOf(me).kind], ["caravan", "site"], "Reihe begonnen");
  const far = Math.hypot(chains.log(me).target.x - me.location.x, chains.log(me).target.z - me.location.z);
  ok(far > 295 && far < 505, `Spur ${Math.round(far)} Blöcke weit`);
  chains.log(me).target = { x: spot.x, z: spot.z, built: false };
  await wait(45);
  const wagon = chains.log(me).target;
  ok(wagon.built, "der Wagen ist entstanden");
  equal(dimension.getBlock(wagon)?.typeId, "minecraft:spruce_planks", "umgestürzter Wagen");
  equal(chains.stepOf(me).kind, "site", "erst wer davorsteht, hat ihn gefunden");
  me.teleport({ x: wagon.x + 0.5, y: wagon.y, z: wagon.z - 5 });
  await wait(30);
  equal(chains.stepOf(me).kind, "gang", "Spur gefunden, die Bande ist an der Reihe");
  chains.log(me).target = { x: spot.x, z: spot.z, built: false };
  me.addEffect("resistance", 600, { amplifier: 4, showParticles: false });
  await wait(45);
  const camp = chains.log(me).target;
  ok(camp.built && dimension.getBlock(camp)?.typeId === "minecraft:campfire", "das Lager steht");
  const captain = chains.log(me).gang.captain && world.getEntity(chains.log(me).gang.captain);
  ok(captain?.isValid && captain.typeId === "kingdomsatwar:bandit_captain", "der Hauptmann ist da");
  ok(/^§c\S+ \S+/.test(captain?.nameTag ?? ""), `mit Beinamen, wie ihn der Auftrag nennt (${captain?.nameTag})`);
  const box = dimension.getBlock({ x: camp.x - 3, y: camp.y, z: camp.z + 2 })?.getComponent("minecraft:inventory")?.container;
  ok(box && box.emptySlotsCount < box.size, "die Kiste der Bande ist gefüllt");
  equal([dimension.getEntities({ tags: ["kaw_quest_gang"], location: camp, maxDistance: 40 }).length, chains.crew(me)], [1 + chains.crew(me), 1 + Math.floor(heroLevel(me) / 8)], "der Hauptmann und, solange man allein und unerfahren ist, nur einer seiner Leute");
  captain?.kill();
  await wait(10);
  equal(chains.stepOf(me).kind, "bring", "Hauptmann gefallen");
  const loot = dimension.getEntities({ type: "minecraft:item", location: camp, maxDistance: 40 }).filter(item => item.getComponent("minecraft:item")?.itemStack.typeId === "kingdomsatwar:caravan_casket");
  equal(loot.length, 1, "die Schatulle liegt bei ihm");
  loot.forEach(item => item.remove());
  dimension.getEntities({ tags: ["kaw_quest_gang"] }).forEach(entity => entity.remove());
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  ok(!chains.turnIn(me), "ohne Schatulle keine Abgabe");
  container.addItem(new ItemStack("kingdomsatwar:caravan_casket"));
  herald.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 3 });
  answers(me, ["quest.kingdomsatwar.chain.caravan.title", "gui.kingdomsatwar.chains.turn_in"]);
  await openBoard(me, herald);
  equal([chains.log(me).active, chains.log(me).done], ["", ["caravan"]], "Reihe abgeschlossen");
  ok(feats.includes("kingdoms/quest_chain"), "Fortschritt der Reihe");
  equal(chains.stateOf(me, caravan), "done", "erledigt");
  equal(chains.stateOf(me, chains.CHAINS[2]), "locked", "die Meister prüfen nur Erfahrene");
  // --- das Auftragsbuch unterwegs (ohne Herold)
  answers(me, ["quest.kingdomsatwar.chain.crypt.title", "kaw.story.back"]);
  await openBoard(me);
  dimension.runCommand(`fill ${spot.x - 13} ${spot.y - 5} ${spot.z - 13} ${spot.x + 13} ${spot.y + 7} ${spot.z + 13} air`);
  dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 80 }).forEach(item => item.remove());
  resetQuests(me);
  chains.resetChains(me);
}, { seconds: 80 });

// Die beiden anderen Reihen mit ihren echten Gegnern: Der Gruftkönig, der Runenwächter und die Brutmutter müssen fallen, und jeder Sieg zählt.
probe("Questreihen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Kunibert" }), body = steel(me), feats = [];
  on("feat", ({ player: who, id }) => who.name === "Kunibert" && feats.push(id));
  on("achievement", ({ player: who, id }) => who.name === "Kunibert" && feats.push(id));
  chains.resetChains(me);
  reset(me);
  const steps = [];
  for (const id of ["crypt", "masters"]) {
    const chain = chains.CHAINS.find(one => one.id === id);
    Object.assign(chains.log(me), { active: id, chapter: 0, progress: 0, target: null, gang: null });
    for (let guard = 0; guard < 8 && chains.log(me).active === id; guard++) {
      const step = chains.stepOf(me);
      steps.push(step.kind);
      if (step.kind === "hunt") {
        for (let i = 0; i < step.amount; i++) {
          const zombie = dimension.spawnEntity("minecraft:zombie", { x: at.x + 6, y: at.y, z: at.z + 6 });
          await wait(1);
          zombie.applyDamage(1000, { cause: "entityAttack", damagingEntity: me });
          await wait(1);
        }
      } else if (step.kind === "bring") {
        me.getComponent("minecraft:inventory").container.addItem(new ItemStack(step.item, step.amount));
        ok(chains.turnIn(me), `${id}: abgegeben`);
      } else if (step.kind === "report") ok(chains.turnIn(me), `${id}: berichtet`);
      else {
        const home = { x: at.x + 0.5, y: at.y, z: at.z - 8.5 };
        me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 2.5 });
        const boss = summonBoss(step.foe, dimension, home, { home, target: me });
        if (!ok(boss, `${step.foe}: gibt es nicht`)) break;
        for (let i = 0; i < 80 && boss.valid && !boss.fighting; i++) await wait(5);
        body.heal();
        boss.phase = 4;
        boss.lastStand = true;
        boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
        for (let i = 0; i < 100 && boss.valid; i++) await wait(5);
        ok(!boss.valid, `${step.foe}: fällt nicht (${boss.state})`);
        body.heal();
      }
      await wait(6);
      if (!ok(chains.stepOf(me) !== step, `${id}: „${step.id}“ zählt nicht`)) break;
    }
    ok(chains.log(me).done.includes(id), `${id}: zu Ende gebracht`);
    for (const entity of dimension.getEntities({ location: at, maxDistance: 60, excludeTypes: ["minecraft:player"] })) if (entity.isValid) entity.remove();
  }
  equal(steps, ["hunt", "slay", "report", "bring", "slay", "slay", "report"], "alle Kapitel");
  ok(feats.includes("hunt/fist") && feats.includes("hunt/naked_boss"), `Kunststücke am Boss (${feats.filter(id => id.startsWith("hunt/"))})`);
  chains.resetChains(me);
  reset(me);
}, { seconds: 150 });

// Wo haust der Gegner? Der Herold muss es wissen (das Suchen dauert), auch wenn er im nächsten Bauwerk schon gefallen ist – und wer vor einem leeren steht, wird
// weitergeschickt. Dazu: Ein Boss, den zwei Freunde besiegen, zählt für jeden einmal.
probe("Questreihen: wohin", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Sucherin" }), mine = chains.log(me);
  const until = async (test, steps = 80) => {
    for (let i = 0; i < steps && !test(); i++) await wait(5);
    return test();
  };
  const clear = place => {
    const [cell, extra = ""] = place.key.split("/");
    strike(place.world, ...cell.split(",").map(Number), extra);
  };
  for (const [id, chapter] of [["crypt", 1], ["masters", 1], ["masters", 2]]) {
    chains.resetChains(me);
    Object.assign(mine, { active: id, chapter });
    const { foe, lair } = chains.stepOf(me), start = Date.now();
    await until(() => mine.target);
    const first = mine.target && placeById(mine.target.id);
    if (!ok(first?.kind === lair, `${foe}: niemand weiß, wo (${JSON.stringify(mine.target)})`)) continue;
    equal([ask("quest_target", { player: me })?.x, !!chains.whereOf(me)], [mine.target.x, true], `${foe}: Wegweiser und Buch zeigen hin (${Math.round(first.distance(me.location))} Blöcke, ${Date.now() - start} ms)`);
    first.data.slain = true;                                               // dort fiel er schon
    await until(() => mine.target.id !== first.id);
    const second = placeById(mine.target.id);
    ok(second.kind === lair && second.id !== first.id, `${foe}: noch einmal ins leere Bauwerk geschickt`);
    [first, second].forEach(clear);
  }
  // Sie geht mitten in der Suche und kommt wieder: Die Reihe steht noch im Buch, und der Herold sucht von selbst weiter
  const { me: gone } = await player({ name: "Heimkehrerin" });
  chains.resetChains(gone);
  Object.assign(chains.log(gone), { active: "masters", chapter: 1 });
  const back = await away(gone, () => wait(20));
  await until(() => chains.log(back).target);
  ok(chains.log(back).active === "masters" && placeById(chains.log(back).target?.id)?.kind === "dwarf_hall", `nach der Rückkehr geht die Reihe weiter (${JSON.stringify(chains.log(back))})`);
  if (chains.log(back).target) clear(placeById(chains.log(back).target.id));
  chains.resetChains(back);
  // Er steht vor einem leeren (von früher: niemand hat aufgeschrieben, dass der Gegner fiel)
  chains.resetChains(me);
  const [cx, cz] = [me.location.x, me.location.z].map(v => Math.floor(v / CELL));
  const empty = enter("overworld", cx, cz, { k: "crypt", p: [at.x + 6, at.y, at.z + 6], s: PEOPLED, v: 0 });
  Object.assign(mine, { active: "crypt", chapter: 1, target: { x: at.x + 6, z: at.z + 6, id: empty.id } });
  await until(() => mine.target.id !== empty.id, 120);
  ok(empty.data.slain && mine.target.id !== empty.id && placeById(mine.target.id)?.kind === "crypt", `vor der leeren Gruft weitergeschickt (${JSON.stringify(mine.target)})`);
  clear(placeById(mine.target.id));
  // Und wo er jetzt fällt, haust danach keiner mehr
  empty.data.slain = false;
  mine.target = { x: at.x + 6, z: at.z + 6, id: empty.id };
  emit("boss_defeated", { id: "kingdomsatwar:crypt_king", dimension, at: { x: at.x + 6, y: at.y + 1, z: at.z + 6 } });
  equal([chains.stepOf(me)?.kind, empty.data.slain], ["report", true], "der Sieg zählt, die Gruft ist leer");
  clear(empty);
  chains.resetChains(me);

  // Zu zweit gegen einen Mini-Boss (untot): Er zählt für jeden einmal, ein gewöhnlicher Gegner auch für den Freund daneben
  const { me: friend } = await player({ name: "Freundin", at: { x: at.x + 2.5, y: at.y, z: at.z + 0.5 } });
  answer("friends", ({ player: a, other: b }) => [a, b].every(one => one.id === me.id || one.id === friend.id) || undefined);
  const hunts = [me, friend].map(one => {
    resetQuests(one);
    log(one).active.push({ ...roll(TEMPLATES.find(entry => entry.target === "undead")), amount: 9 });
    return log(one).active[0];
  });
  const zombie = dimension.spawnEntity("minecraft:zombie", { x: at.x - 5, y: at.y, z: at.z });
  for (const one of [me, friend]) emit("enemy_killed", { player: one, entity: zombie, id: zombie.typeId, boss: true });
  equal(hunts.map(quest => quest.progress), [1, 1], "ein Boss zählt für jeden einmal");
  emit("enemy_killed", { player: me, entity: zombie, id: zombie.typeId });
  equal(hunts.map(quest => quest.progress), [2, 2], "ein Zombie zählt auch für die Freundin daneben");
  zombie.remove();
  [me, friend].forEach(resetQuests);
}, { seconds: 120 });
