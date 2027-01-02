// Zu zweit und zu dritt: einladen, annehmen, gehen; Freunde verletzen einander nicht und teilen Erfahrung und Aufträge; Kombo-Schläge; am Boden
// liegen, aufhelfen, aufgeben, zu lange warten.
import { system, world } from "@minecraft/server";
import { ask, emit, on } from "../core/bus.js";
import { marked } from "../core/screen.js";
import { hurt } from "../core/combat.js";
import { count as chain, BURST } from "../story/combos.js";
import { fallOf, helpers, hold, hurry, isDown } from "../story/downed.js";
import { accept, chat, decline, invite, kick, lead, leave, MAX, offersFor, openGroup, partyOf, resetGroups, together } from "../story/group.js";
import { log, resetQuests, roll, TEMPLATES, accept as acceptQuest } from "../story/quests.js";
import { dummy } from "./lib/hero.js";
import { answers, probe } from "./lib/probe.js";

const life = entity => entity.getComponent("minecraft:health").currentValue;
const fill = entity => entity.getComponent("minecraft:health").resetToMaxValue();

probe("Gruppe", async ({ ok, equal, player, dimension, at, wait }) => {
  resetGroups();
  const { me: anna, act: actA } = await player({ name: "Anna", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } });
  const { me: bert } = await player({ name: "Bert", at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } });
  const { me: cora } = await player({ name: "Cora", at: { x: at.x - 6.5, y: at.y, z: at.z + 0.5 } });
  await wait(20);
  const heard = [];
  on("feat", ({ player: who, id }) => heard.push(`${who.name} ${id}`));
  const xp = [];
  on("hero_xp", ({ player: who, amount, reason }) => reason === "friend" && xp.push([who.name, amount]));

  // --- einladen und annehmen: erst über das Fenster, das von selbst aufgeht
  ok(!invite(anna, anna).ok, "sich selbst nicht");
  answers(bert, ["gui.kingdomsatwar.group.accept"]);
  ok(invite(anna, bert).ok, "eingeladen");
  await wait(12);
  equal(partyOf(anna)?.members.map(member => member.name), ["Anna", "Bert"], "zu zweit");
  ok(together(anna.id, bert.id) && !together(anna.id, cora.id) && ask("friends", { player: anna, other: bert }), "Freunde");
  equal([ask("meter", { player: anna, id: "group" }), ask("meter", { player: cora, id: "group" })], [2, 0], "Zahl für die Fortschritte");
  ok(!accept(cora, anna.id).ok, "ohne Einladung kein Beitritt");
  ok(!invite(anna, bert).ok, "schon dabei");
  ok(invite(cora, anna).ok === false, "gehört schon zu einer Gruppe");
  answers(cora, []);                       // das Fenster springt auf, und sie schließt es wieder
  invite(bert, cora);
  await wait(5);
  ok(decline(cora, bert.id).ok && !partyOf(cora), "abgelehnt");
  invite(bert, cora);
  await wait(5);
  ok(!partyOf(cora), "wer das Fenster nur schließt, sagt weder ja noch nein");
  answers(cora, ["gui.kingdomsatwar.group.invites_you", "gui.kingdomsatwar.group.accept"]);
  await openGroup(cora);
  equal(partyOf(cora)?.members.length, 3, "zu dritt");
  ok(!kick(bert, cora.id).ok && !lead(bert, bert.id).ok, "nur der Anführer entfernt und gibt weiter");
  ok(lead(anna, bert.id).ok && partyOf(anna).leader === bert.id && kick(bert, cora.id).ok && !partyOf(cora), "weitergegeben und entfernt");
  ok(!chat(cora, "hallo").ok && !chat(anna, "  ").ok && chat(anna, "hallo").ok, "Gruppenchat");
  ok(anna.runCommand('kingdomsatwar:g "los geht es"').successCount > 0, "Befehl für den Gruppenchat");
  await wait(12);
  ok(JSON.stringify(marked(anna, "kaw:gruppe") ?? "").includes("Bert") && marked(cora, "kaw:gruppe") === undefined, "Anzeige am Bildrand");

  // --- Freunde verletzen einander nicht, Fremde schon
  fill(bert);
  const before = life(bert);
  hurt(bert, 4, anna);
  await wait(3);
  equal(life(bert), before, "kein Schaden unter Freunden");
  await wait(12);
  hurt(bert, 4, cora);
  await wait(3);
  ok(life(bert) < before, "Fremde treffen");
  fill(bert);

  // --- ein Sieg: die Hälfte der Erfahrung für den Freund in der Nähe
  const zombie = dimension.spawnEntity("minecraft:zombie", { x: at.x + 0.5, y: at.y, z: at.z + 4 });
  await wait(15);
  const worth = ask("kill_xp", { entity: zombie }, 0);
  zombie.applyDamage(5000, { cause: "entityAttack", damagingEntity: anna });
  await wait(4);
  if (worth > 0) equal(xp, [["Bert", Math.max(1, Math.round(worth / 2))]], "halbe Erfahrung für Bert, nichts für Cora");
  else ok(!xp.length, "keine Erfahrung ohne Held");

  // --- gemeinsame Aufträge
  [anna, bert, cora].forEach(resetQuests);
  const quest = roll(TEMPLATES.find(entry => entry.target === "undead") ?? TEMPLATES.find(entry => entry.target));
  log(anna).offers = [quest];
  answers(bert, []);
  ok(acceptQuest(anna, quest), "Anna nimmt an");
  equal([offersFor(bert).length, offersFor(cora).length], [1, 0], "Bert kann mitmachen");
  answers(bert, ["kaw.group.join", "kaw.group.join"]);
  await openGroup(bert);
  equal(log(bert).active.map(entry => entry.id), [quest.id], "derselbe Auftrag");
  ok(heard.includes("Anna settlement/group_quest") && heard.includes("Bert settlement/group_quest"), "geteilte Arbeit");
  emit("enemy_killed", { player: anna, entity: anna, id: "nichts" });
  const prey = dimension.spawnEntity("minecraft:zombie", { x: at.x + 0.5, y: at.y, z: at.z + 4 });
  await wait(5);
  emit("enemy_killed", { player: anna, entity: prey, id: prey.typeId });
  equal([log(anna).active[0].progress, log(bert).active[0].progress], [1, 1], "die Beute zählt für beide");
  prey.remove();
  [anna, bert, cora].forEach(resetQuests);

  // --- Kombo: acht Hiebe im Wechsel, der letzte trifft auch den daneben
  // (ohne Rüstung und eigenen Kampfstil: Ein „zäher“ Zombie steckte mitten in der Kombo auf einmal ein Fünftel weg)
  const rinds = [0, 2].map(x => dummy(dimension, "minecraft:zombie", { x: at.x + 0.5 + x, y: at.y, z: at.z + 6 }));
  await wait(16);
  for (const one of rinds) {
    one.addEffect("health_boost", 2000, { amplifier: 60, showParticles: false });
    one.addEffect("slowness", 2000, { amplifier: 200, showParticles: false });
    one.addEffect("weakness", 2000, { amplifier: 200, showParticles: false });
    one.addEffect("fire_resistance", 2000, { showParticles: false });
  }
  await wait(4);
  rinds.forEach(fill);
  const [target, other] = rinds, lives = [life(target)], side = life(other), blows = [];
  for (let i = 0; i < BURST; i++) {
    target.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 6 });      // die Hiebe stoßen ihn sonst davon, und der andere wandert
    other.teleport({ x: at.x + 2.5, y: at.y, z: at.z + 6 });
    hurt(target, 6, i % 2 ? bert : anna);
    await wait(1);
    if (i < BURST - 1) equal(chain(target), i + 1, `Kombo ${i + 1}`);
    lives.push(life(target));
    blows.push(Math.round((lives.at(-2) - lives.at(-1)) * 100) / 100);
    await wait(11);
  }
  console.warn(`[KAW] Kombo: ${blows.join(" ")}, daneben ${Math.round((side - life(other)) * 100) / 100}`);
  ok(blows[7] > blows[0] * 1.6 && blows[3] > blows[0] * 1.1, `die Hiebe werden stärker (${blows.join(" ")})`);
  ok(life(other) < side, "der Kombo-Schlag trifft auch die Umstehenden");
  equal(heard.filter(entry => entry.endsWith("group/combo")).sort(), ["Anna group/combo", "Bert group/combo"], "beide waren dabei");
  equal(chain(target), 0, "danach beginnt sie von vorn");
  hurt(target, 6, anna);
  await wait(12);
  hurt(target, 6, anna);
  await wait(1);
  equal(chain(target), 1, "einer allein macht keine Kombo");
  for (const one of rinds) one.remove();

  // --- Gruppe auflösen
  ok(leave(bert).ok && !partyOf(anna) && !partyOf(bert), "aufgelöst");
  await wait(12);
  ok(marked(anna, "kaw:gruppe") === undefined, "Anzeige weg");
  ok(MAX === 8, "höchstens acht");
  resetGroups();
}, { seconds: 60 });

probe("Aufhelfen", async ({ ok, equal, player, dimension, at, wait }) => {
  resetGroups();
  const { me: anna, act: actA } = await player({ name: "Anton", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } });
  const { me: bert, act: actB } = await player({ name: "Berta", at: { x: at.x + 8.5, y: at.y, z: at.z + 0.5 } });
  await wait(20);
  const heard = [], deaths = [];
  on("feat", ({ player: who, id }) => heard.push(`${who.name} ${id}`));
  world.afterEvents.entityDie.subscribe(({ deadEntity }) => deadEntity.typeId === "minecraft:player" && deaths.push(deadEntity.name));
  const slay = async (who, cause = "entityAttack") => {
    const wolf = dimension.spawnEntity("minecraft:zombie", { x: at.x - 6, y: at.y, z: at.z - 6 });
    wolf.addEffect("slowness", 400, { amplifier: 200, showParticles: false });
    who.applyDamage(500, cause === "entityAttack" ? { cause, damagingEntity: wolf } : { cause });
    await wait(3);
    return wolf;
  };

  // --- der Freund ist da: Er fällt, statt zu sterben
  equal(helpers(anna).map(other => other.name), ["Berta"], "Berta könnte helfen");
  let wolf = await slay(anna);
  ok(isDown(anna) && life(anna) === 1 && !deaths.length, `liegt am Boden (Leben ${life(anna)}, Tode ${deaths})`);
  ok(ask("downed", { player: anna }) && !ask("downed", { player: bert }), "alle wissen es");
  equal(ask("downed", { player: anna, seconds: true }), 30, "dreißig Sekunden");
  ok(!helpers(bert).length, "wer liegt, hilft niemandem");
  ok(JSON.stringify(marked(anna, "kaw:boden") ?? "").includes("downed.title"), "Anzeige für den Gefallenen");
  hurt(anna, 5, wolf);
  await wait(3);
  equal(life(anna), 1, "unverwundbar");
  const hurtBefore = life(wolf);
  await actA("attack", wolf.id);
  equal(life(wolf), hurtBefore, "wer liegt, schlägt nicht zu");
  await wait(20);
  ok(Math.abs(anna.getComponent("minecraft:movement").currentValue - 0.02) < 0.011, `kriecht (${anna.getComponent("minecraft:movement").currentValue})`);

  // --- aufhelfen: danebenstehen genügt nicht, ducken schon
  bert.teleport({ x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
  await wait(20);
  equal(fallOf(anna)?.help, 0, "danebenstehen genügt nicht");
  ok(JSON.stringify(marked(bert, "kaw:hilfe") ?? "").includes("downed.help"), "Hinweis für den Helfer");
  const left = fallOf(anna).left;
  await actB("sneak", true);
  await wait(30);
  ok(fallOf(anna)?.help > 15 && fallOf(anna).left > left - 8, `Hilfe läuft, die Uhr steht (${fallOf(anna)?.help}, ${left} -> ${fallOf(anna)?.left})`);
  for (let i = 0; i < 10 && isDown(anna); i++) await wait(8);          // (wann der Server das Ducken eines Testspielers merkt, schwankt)
  ok(!isDown(anna) && life(anna) >= 6 && life(anna) <= 10, `steht wieder (${life(anna)})`);
  await actB("sneak", false);
  ok(heard.includes("Berta group/helped") && heard.includes("Anton settlement/rescued"), "beiden angerechnet");
  equal(deaths, [], "niemand ist gestorben");
  await wait(10);
  ok(marked(anna, "kaw:boden") === undefined && marked(bert, "kaw:hilfe") === undefined, "Anzeigen weg");
  wolf.remove();

  // --- oder die Benutzen-Taste auf ihm gedrückt halten: Ein Gerät meldet sie alle vier, fünf Ticks wieder
  await wait(70);
  ok(!hold(bert, anna), "wer steht, dem hilft niemand auf");
  wolf = await slay(anna);
  let held = 0;
  for (; held < 120 && isDown(anna); held += 5) {
    hold(bert, anna);
    await wait(5);
  }
  ok(!isDown(anna) && held >= 55 && held <= 90, `die gehaltene Taste hilft ihm auf (${held} Ticks)`);
  equal(deaths, [], "auch dabei stirbt niemand");
  wolf.remove();

  // --- aufgeben: zwei Sekunden ducken
  await wait(70);
  wolf = await slay(anna);
  ok(isDown(anna), "liegt wieder");
  await actA("sneak", true);
  await wait(30);
  ok(isDown(anna), "noch nicht");
  await wait(20);
  equal(deaths, ["Anton"], "aufgegeben");
  await actA("sneak", false);
  await actA("respawn");
  await wait(20);
  anna.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(10);
  wolf.remove();

  // --- zu lange gewartet
  await slay(anna, "lava");
  ok(isDown(anna), "auch Lava wirft ihn nur um");
  hurry(anna, 20);
  await wait(30);
  equal(deaths.length, 2, "die Zeit ist um");
  await actA("respawn");
  await wait(20);
  anna.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(10);

  // --- in der Leere und gegen einen fremden Spieler gibt es kein Aufhelfen
  anna.applyDamage(500, { cause: "void" });
  await wait(4);
  equal(deaths.length, 3, "das Nichts verschont niemanden");
  await actA("respawn");
  await wait(20);
  anna.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(10);
  anna.applyDamage(500, { cause: "entityAttack", damagingEntity: bert });
  await wait(4);
  equal(deaths.length, 4, "der Hieb eines Fremden ist tödlich");
  await actA("respawn");
  await wait(20);

  // --- allein stirbt man wie immer
  await actB("leave");
  await wait(20);
  anna.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(10);
  await slay(anna);
  equal([isDown(anna), deaths.length], [false, 5], "allein stirbt man wie immer");
  await actA("respawn");
  await wait(10);
  void system;
}, { seconds: 70 });
