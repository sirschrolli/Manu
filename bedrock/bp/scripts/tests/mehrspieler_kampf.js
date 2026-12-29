// Zu mehreren gegen denselben Gegner: Schlagen Freunde abwechselnd zu, geht wie in Java höchstens alle vier Ticks ein Hieb durch das Fenster des anderen (das Spiel nähme nach
// jedem Treffer zehn Ticks lang keinen weiteren an), auch ein Zauber oder ein Pfeil. Bosse wachsen mit jedem, der dazukommt, jeder Mitstreiter bekommt seine eigene Beute, wer nur
// zusieht, keine. Auch der Herrscher eines Reichs ist ein gemeinsamer Kampf.
import { ItemStack, system, world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { hurt } from "../core/combat.js";
import { epitaph } from "../core/epitaph.js";
import { summonBoss } from "../boss/core/index.js";
import { count } from "../core/coins.js";
import { marked } from "../core/screen.js";
import { watchTexts } from "../core/text.js";
import { fullLife, setShare, share } from "../war/fighter.js";
import { realmOf } from "../war/realm/realms.js";
import { muster } from "../war/realm/warriors.js";
import { finish, isDown } from "../story/downed.js";
import { resetGroups } from "../story/group.js";
import { stage, steel } from "./lib/boss.js";
import { bars } from "./lib/leiste.js";
import { topple } from "./lib/herrscher.js";
import { probe } from "./lib/probe.js";

const life = entity => entity.getComponent("minecraft:health").currentValue, bag = player => player.getComponent("minecraft:inventory").container;
const send = (name, action, ...args) => system.sendScriptEvent("kawprobe:do", JSON.stringify({ name, action, args }));
const say = text => console.warn(`[KAW] ${text}`);
const heard = [];
for (const name of ["enemy_killed", "boss_defeated", "fight_music"]) on(name, data => heard.push({ name, ...data, who: data.player?.name, players: data.players?.map(p => p.name) }));

/** So viele gleich harte Treffer zählen in Java (group/Combos.java und das Trefferfenster): `blows` [Tick, wer] in ihrer Reihenfolge. */
function counted(blows) {
  let chain, last = -99, n = 0;
  for (const [tick, who] of blows) {
    let fresh = false;
    if (!chain || tick - chain.at > 50) chain = { who, at: tick, count: 1 };
    else if (chain.who !== who && tick - chain.at >= 4) {
      chain = { who, at: tick, count: chain.count + 1 };
      fresh = true;
      if (chain.count >= 8) chain = undefined;
    }
    if (!fresh && tick - last < 10) continue;
    last = tick;
    n++;
  }
  return n;
}

probe("Mehrspieler: Hiebe", async ({ ok, equal, player, dimension, at, wait }) => {
  resetGroups();
  const names = ["Anna", "Bert", "Cora", "Dora"], all = [];
  for (const [i, name] of names.entries()) {
    const { me } = await player({ name, at: { x: at.x + 0.5 + (i % 2 ? 2 : -2), y: at.y, z: at.z + 2.5 + (i > 1 ? 1.2 : 0) } });
    bag(me).setItem(0, new ItemStack("minecraft:iron_sword"));
    me.selectedSlotIndex = 0;
    all.push(me);
  }
  const [anna, bert] = all, spot = { x: at.x + 0.5, y: at.y, z: at.z + 2.5 }, landed = [];
  const victim = dimension.spawnEntity("minecraft:cow", spot);
  for (const [effect, amplifier] of [["health_boost", 100], ["slowness", 200]]) victim.addEffect(effect, 20000, { amplifier, showParticles: false });
  world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage, damageSource: { damagingEntity: by, cause } }) => void (hurtEntity.id === victim.id && landed.push([by?.name, damage, cause])));
  const put = async () => {
    victim.teleport(spot);
    victim.getComponent("minecraft:health").resetToMaxValue();
    all.forEach((me, i) => me.teleport({ x: spot.x + (i % 2 ? 2 : -2), y: at.y, z: spot.z + (i > 1 ? 1.2 : 0) }, { facingLocation: spot }));
    await wait(30);
    landed.length = 0;
  };
  await wait(10);
  // Jeder schlägt zehnmal zu, versetzt um drei Ticks
  const sums = [];
  for (const n of [1, 2, 4]) {
    await put();
    const blows = [];
    for (let i = 0; i < 120; i++) {
      for (let k = 0; k < n; k++) if ((i + k * 3) % 12 === 0) send(names[k], "attack", victim.id), blows.push([i, k]);
      if (i % 12 === 11) victim.teleport(spot);
      await wait(1);
    }
    await wait(5);
    const due = counted(blows);
    ok(Math.abs(landed.length - due) <= n - 1, `Zu ${n}: ${landed.length} von ${10 * n} Hieben zählten, in Java ${due}`);
    sums.push(landed.reduce((sum, [, damage]) => sum + damage, 0));
    say(`Zu ${n}: ${landed.length} von ${10 * n} Hieben zählten, in Java ${due}`);
  }
  say(`Schaden zu eins, zwei, vier: ${sums.map(n => n.toFixed(1)).join(", ")}`);
  ok(sums[1] > sums[0] * 1.5 && sums[2] > sums[1] * 1.2, `Zusammen richten sie so viel mehr aus: ${sums.map(n => n.toFixed(0))}`);
  // Wer selbst zu schnell schlägt, gewinnt nichts
  await put();
  for (let i = 0; i < 4; i++) {
    send("Anna", "attack", victim.id);
    await wait(4);
  }
  await wait(4);
  equal(landed.length, 2, "Vier Hiebe im Abstand von vier Ticks: Nur zwei zählen");
  // Ein Zauber im Fenster des anderen: Vier Ticks nach ihrem Hieb wechselt mit ihm die Kombo, und er zählt ganz – der zweite gleich danach nicht mehr
  // (die Kombo von eben muss erst verfallen sein: Fünfzig Ticks nach ihrem letzten Wechsel beginnt sie wie in Java neu, und ihr erster Hieb öffnet nichts)
  await wait(30);
  await put();
  send("Anna", "attack", victim.id);
  await wait(8);
  hurt(victim, 8, bert, "magic");
  hurt(victim, 8, bert, "magic");
  await wait(3);
  equal(landed.map(([name]) => name), ["Anna", "Bert"], "Sein Zauber geht durch ihr Fenster, der zweite gleich danach nicht mehr");
  ok(landed[1]?.[1] >= 8, `Sein Zauber zählt ganz: ${landed[1]?.[1]} von 8`);
  // … und kommt er früher, zählt wie in Java nur, was er härter trifft
  await wait(30);
  await put();
  hurt(victim, 5, anna, "magic");
  await wait(2);
  hurt(victim, 5, bert, "magic");
  hurt(victim, 8, bert, "magic");
  await wait(3);
  equal(landed.map(([name, damage]) => [name, Math.round(damage)]), [["Anna", 5], ["Bert", 3]], "Zwei Ticks nach ihr zählt nur sein Überschuss");
  // Brennt das Ziel, verschlucken die Flammen keinen Hieb
  await put();
  victim.setOnFire(20, false);
  for (let i = 0; i < 6; i++) {
    send("Anna", "attack", victim.id);
    await wait(12);
    victim.teleport(spot);
  }
  equal(landed.filter(([name]) => name === "Anna").length, 6, "Sechs Hiebe auf ein brennendes Ziel");
  victim.remove();
  // Sieg mit einem Hieb, der hindurchging: Er wird genannt, und womit er schlug, stimmt
  const prey = dimension.spawnEntity("minecraft:cow", spot);
  await wait(20);
  heard.length = 0;
  hurt(prey, 1, anna);
  await wait(2);
  hurt(prey, 500, bert);
  await wait(5);
  equal(heard.filter(e => e.name === "enemy_killed").map(e => [e.who, e.cause]), [["Bert", "entityAttack"]], "Wer gewann und womit");
}, { seconds: 90 });

probe("Mehrspieler: Boss", async ({ ok, equal, player, dimension, wait }) => {
  resetGroups();
  const place = await stage(dimension, { x: 700, size: 24 }), { at } = place, all = [];
  for (const [i, name] of ["Anna", "Bert", "Cora", "Dora"].entries()) {
    const { me } = await player({ name, at: { x: at.x + 5, y: at.y, z: at.z - 3 + i * 2 } });
    steel(me).heal();
    all.push(me);
  }
  const [anna, bert, cora, dora] = all;
  // Dora ist beim Erwachen noch weit weg, Cora und Bert auch
  for (const me of [bert, cora, dora]) me.teleport({ x: at.x + 23, y: at.y, z: at.z + 23 });
  // (ein Hüter: Mini-Bosse haben wie in Java keine Gruppenstärke, siehe „Mehrspieler: Mini-Boss“)
  const ID = "kingdomsatwar:stone_keeper", boss = summonBoss(ID, dimension, at, { home: at });
  if (!ok(boss, "Der Boss erscheint nicht")) return;
  const hold = () => {
    boss.idle = 1e6;
    boss.fury?.hold(1e6);
  };
  for (let i = 0; i < 80 && !boss.fighting; i++) await wait(5);
  hold();
  equal(boss.members.size, 0, "Wer nur in der Nähe steht, kämpft noch nicht mit");
  hurt(boss.entity, 1, anna);
  await wait(3);
  equal(boss.members.size, 1, "Wer ihn trifft, schon");
  // Der Kampf läuft schon, da kommt Bert dazu, dann Cora: Er wird zäher, der Anteil bleibt
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.7);
  await wait(4);
  const steps = [[boss.tough, boss.share]];
  for (const me of [bert, cora]) {
    me.teleport({ x: at.x + 6, y: at.y, z: at.z });
    await wait(12);
    hold();
    const before = boss.share;
    hurt(boss.entity, 1, me);
    await wait(3);
    steps.push([boss.tough, boss.share]);
    ok(Math.abs(before - boss.share) < 0.03, `Sein Anteil springt nicht (${before.toFixed(2)} -> ${boss.share.toFixed(2)})`);
  }
  equal(steps.map(([tough]) => Math.round(tough * 100)), [200, 235, 270], "Mit jedem weiteren um ein gutes Drittel seines Grundlebens zäher");
  equal(boss.members.size, 3, "Mitstreiter");
  await wait(40);
  const shows = me => (bars(me) ?? []).length > 0;
  equal([anna, bert, cora].map(shows), [true, true, true], "Auch wer später dazukam, sieht die Leiste des Bosses");
  equal([...new Set(heard.filter(e => e.name === "fight_music" && e.theme).map(e => e.who))].filter(name => name !== "Dora").sort(), ["Anna", "Bert", "Cora"], "… und hört seine Musik");
  // Er fällt: Anna trifft zuletzt, Dora sieht nur zu
  dora.teleport({ x: at.x + 8, y: at.y, z: at.z + 4 });
  for (const me of all) for (let i = 0; i < bag(me).size; i++) bag(me).setItem(i, undefined);
  hold();
  await wait(12);
  heard.length = 0;
  for (let i = 0; i < 40 && boss.valid && boss.state !== "dying"; i++) {
    boss.health.setCurrentValue(1);
    hurt(boss.entity, 1e5, anna);
    await wait(12);
  }
  for (let i = 0; i < 60 && boss.valid; i++) await wait(5);
  await wait(10);
  const won = heard.find(e => e.name === "boss_defeated");
  equal(won?.players?.sort(), ["Anna", "Bert", "Cora"], "Der Sieg zählt für die drei, die mitgekämpft haben");
  equal(heard.filter(e => e.name === "enemy_killed").map(e => e.who).sort(), ["Anna", "Bert", "Cora"], "… für jeden genau einmal");
  const filled = me => Array.from({ length: bag(me).size }, (_, i) => bag(me).getItem(i)).filter(Boolean).length;
  ok(filled(bert) > 0 && filled(cora) > 0, `Beute im Inventar: Bert ${filled(bert)}, Cora ${filled(cora)} Stapel`);
  // (die Chronik bekommt jeder, der eine Weile da ist)
  equal(Array.from({ length: bag(dora).size }, (_, i) => bag(dora).getItem(i)).filter(item => item && item.typeId !== "kingdomsatwar:chronicle").map(item => `${item.amount} ${item.typeId}`), [], "Wer nur zusah, bekommt nichts");
  place.clean();
}, { seconds: 150 });

probe("Mehrspieler: Mini-Boss", async ({ ok, equal, player, dimension, wait }) => {
  resetGroups();
  const place = await stage(dimension, { x: 780, size: 24 }), { at } = place, all = [];
  for (const [i, name] of ["Anna", "Bert"].entries()) {
    const { me } = await player({ name, at: { x: at.x + 5, y: at.y, z: at.z - 2 + i * 3 } });
    steel(me).heal();
    for (let k = 0; k < bag(me).size; k++) bag(me).setItem(k, undefined);
    all.push(me);
  }
  const [anna, bert] = all, boss = summonBoss("kingdomsatwar:crypt_king", dimension, at, { home: at });
  if (!ok(boss, "Der Mini-Boss erscheint nicht")) return;
  for (let i = 0; i < 80 && !boss.fighting; i++) await wait(5);
  for (const me of [bert, anna]) {
    boss.idle = 1e6;
    hurt(boss.entity, 1, me);
    await wait(12);
  }
  equal([boss.members.size, Math.round(boss.tough * 100)], [2, 125], "Mini-Boss: zwei kämpfen, er wird nicht zäher");
  heard.length = 0;
  bert.teleport({ x: at.x - 18, y: at.y, z: at.z + 18 });                      // (was am Boden liegt, darf jeder aufheben – hier zählt, was ihm gegeben wird)
  for (let i = 0; i < 40 && boss.valid && boss.state !== "dying"; i++) {
    boss.health.setCurrentValue(1);
    hurt(boss.entity, 1e5, anna);
    await wait(12);
  }
  for (let i = 0; i < 60 && boss.valid; i++) await wait(5);
  await wait(10);
  equal(heard.filter(e => e.name !== "fight_music").map(e => [e.name, e.who ?? e.players]), [["enemy_killed", "Anna"], ["boss_defeated", ["Anna"]]], "Sieg und Beute hat, wer zuletzt traf");
  equal(Array.from({ length: bag(bert).size }, (_, i) => bag(bert).getItem(i)).filter(item => item && item.typeId !== "kingdomsatwar:chronicle").length, 0, "Bert bekommt nichts in die Hand");
  place.clean();
}, { seconds: 90 });

probe("Mehrspieler: Herrscher", async ({ ok, equal, player, dimension, at, wait }) => {
  resetGroups();
  const all = [];
  for (const [i, name] of ["Anna", "Bert", "Cora"].entries()) {
    const { me } = await player({ name, at: { x: at.x + 6.5, y: at.y, z: at.z - 3 + i * 3 } });
    steel(me).heal();
    for (let k = 0; k < bag(me).size; k++) bag(me).setItem(k, undefined);
    all.push(me);
  }
  const [anna, bert, cora] = all, realm = realmOf("eisenmark");
  const f = muster(dimension, "lord", realm, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  if (!ok(f, "Der Herrscher erscheint nicht")) return;
  await wait(10);
  setShare(f, 0.8);
  const steps = [];
  for (const me of all) {
    hurt(f.entity, 1, me);
    await wait(12);
    steps.push([fullLife(f), share(f)]);
  }
  equal(steps.map(([full]) => Math.round(full / steps[0][0] * 100)), [100, 135, 170], "Der Herrscher hält mit jedem mehr aus");
  ok(steps.every(([, part]) => part > 0.74 && part < 0.82), `Sein Anteil bleibt: ${steps.map(([, part]) => part.toFixed(2))}`);
  await wait(25);
  ok(f.gauge?.name === "eisenmark", "Oben steht seine Leiste");
  heard.length = 0;
  const told = [];
  watchTexts((who, kind, text) => JSON.stringify(text).includes("dynasty.kingdomsatwar.kneels.hint") && told.push(who.name));
  equal(await topple(f, anna, wait, undefined), 1, "Er kniet");
  await wait(5);
  watchTexts(undefined);
  const swords = [...dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 24 }).map(e => e.getComponent("minecraft:item").itemStack), ...all.flatMap(me => Array.from({ length: bag(me).size }, (_, i) => bag(me).getItem(i)))]
    .filter(stack => stack?.typeId === "kingdomsatwar:steel_sword");
  equal([told.sort(), swords.length], [["Anna", "Bert", "Cora"], 1], "Alle lesen, dass er kniet, und sein Schwert bleibt liegen (genau eines)");
  equal(heard.filter(e => e.name === "enemy_killed" && e.id === "kingdomsatwar:realm_lord").map(e => e.who).sort(), ["Anna", "Bert", "Cora"], "Sein Fall zählt für alle drei, für jeden einmal");
  f.entity.remove();
  const coins = all.map(me => count(me, "kingdomsatwar:bronze_coin"));
  ok(coins[1] >= 12 && coins[2] >= 12, `Bert und Cora haben eigene Beute (Bronze ${coins})`);
}, { seconds: 60 });

probe("Mehrspieler: Gefallene finden", async ({ ok, equal, player, at, wait }) => {
  resetGroups();
  const { me: anna } = await player({ name: "Anna", at: { x: at.x - 12.5, y: at.y, z: at.z + 0.5 } }), { me: bert } = await player({ name: "Bert", at: { x: at.x + 12.5, y: at.y, z: at.z + 0.5 } });
  await wait(20);
  hurt(anna, 1000, undefined, "magic");
  await wait(12);
  const hint = () => JSON.stringify(marked(bert, "kaw:hilfe") ?? "");
  ok(isDown(anna) && hint().includes("kaw.group.down.far") && hint().includes("Anna") && /§725/.test(hint()), `Weit weg: Name, Zeit, Pfeil und Entfernung – auch ohne Gruppe (${hint()})`);
  bert.teleport({ x: at.x - 10, y: at.y, z: at.z + 0.5 });
  await wait(12);
  ok(hint().includes("downed.help") && !hint().includes("down.far"), `Ganz nah: was er tun soll (${hint()})`);
  send("Bert", "sneak", true);
  await wait(80);
  send("Bert", "sneak", false);
  await wait(10);
  equal([isDown(anna), hint()], [false, '""'], "Aufgeholfen: Der Hinweis ist fort");
}, { seconds: 40 });

probe("Mehrspieler: Todesmeldungen", async ({ ok, equal, player, dimension, at, wait }) => {
  resetGroups();
  const said = [], full = [], spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  const { me: anna } = await player({ name: "Anna", at: spot });
  const { me: bert } = await player({ name: "Bert", at: { ...spot, x: spot.x + 2 } });
  watchTexts((who, kind, text) => kind === "chat" && JSON.stringify(text).includes("death.attack.kingdomsatwar") && full.push(JSON.stringify(text))
    && said.push(`${who.name}: ${/kingdomsatwar\.(\w+)/.exec(JSON.stringify(text))[1]}`));
  const news = () => said.splice(0).sort(), all = death => [`Anna: ${death}`, `Bert: ${death}`], dead = [];
  const grave = world.afterEvents.entityDie.subscribe(({ deadEntity }) => deadEntity.isValid && deadEntity.typeId === "minecraft:player" && dead.push(deadEntity.name)), buried = () => dead.splice(0).join();
  const again = async (me, name) => {
    if (life(me) <= 0) send(name, "respawn");
    for (let i = 0; i < 100 && life(me) <= 0; i++) await wait(1);
    me.teleport(spot);
    await wait(30);
  };
  try {
    // Ein Freund steht daneben: Sie liegt erst am Boden, und die Falle nennt erst der Tod
    await wait(30);
    hurt(anna, 1000, undefined, "contact", { death: "rolling_boulder" });
    await wait(6);
    equal([ask("downed", { player: anna }), buried(), news()], [true, "", []], "Am Boden: Noch meldet niemand ihren Tod");
    finish(anna);
    await wait(6);
    equal([buried(), news()], ["Anna", all("rolling_boulder")], "Niemand half: Alle lesen, woran sie starb");
    await again(anna, "Anna");
    // Allein stirbt man gleich
    bert.teleport({ ...spot, x: spot.x + 160 });
    // (dort drüben ist kein Boden gelegt: Auf manchem Samen fiele er sonst tief und stürbe selbst)
    bert.addEffect("slow_falling", 1200, { showParticles: false });
    await wait(20);
    hurt(anna, 1000, undefined, "contact", { death: "quicksand" });
    await wait(6);
    equal([buried(), news()], ["Anna", all("quicksand")], "Allein: sofort, für alle");
    await again(anna, "Anna");
    // Durch das Fenster eines anderen: Der Treffer auf ein Monster meldet nichts, der auf einen Spieler mit Täter schon
    const foe = dimension.spawnEntity("minecraft:ravager", { ...spot, z: spot.z + 3 });
    foe.addEffect("slowness", 2000, { amplifier: 20, showParticles: false });
    await wait(2);
    hurt(foe, 1, bert);
    const before = life(foe);
    hurt(foe, 5, anna, undefined, { death: "divine" });
    ok(before - life(foe) > 3, `Annas Treffer geht durch Berts Fenster (${(before - life(foe)).toFixed(1)} von 5)`);
    equal(news(), [], "… und ein Monster bekommt keinen Nachruf");
    hurt(anna, 1000, foe, "blockExplosion", { death: "siege_stone" });
    await wait(6);
    equal([buried(), news()], ["Anna", all("siege_stone")], "Ein Geschoss mit Schützen: Auch der Täter steht dabei");
    foe.remove();
    await again(anna, "Anna");
    // Wer sie eben noch traf, steht dabei, auch wenn der Treibsand sie holt – nach fünf Sekunden nicht mehr
    const hunter = dimension.spawnEntity("minecraft:ravager", { ...spot, z: spot.z + 3 });
    hunter.nameTag = "Grimm";
    hunter.addEffect("slowness", 2000, { amplifier: 20, showParticles: false });
    await wait(12);
    hurt(anna, 1, hunter);
    await wait(12);
    full.length = 0;
    hurt(anna, 1000, undefined, "contact", { death: "quicksand" });
    await wait(6);
    ok(full.length === 2 && full.every(text => text.includes("quicksand.player") && text.includes("Grimm")), `Auf der Flucht: ${full[0]}`);
    // … und eine Waffe mit Namen
    const blade = new ItemStack("minecraft:iron_sword");
    blade.nameTag = "Zahn";
    bert.getComponent("minecraft:equippable").setEquipment("Mainhand", blade);
    full.length = 0;
    epitaph(anna, "ballista_bolt", bert);
    ok(full.length === 2 && full.every(text => text.includes("ballista_bolt.item") && text.includes("[Zahn]")), `Mit benannter Waffe: ${full[0]}`);
    hunter.remove();
    await again(anna, "Anna");
    await wait(110);
    full.length = 0;
    hurt(anna, 1000, undefined, "contact", { death: "quicksand" });
    await wait(6);
    ok(full.length === 2 && full.every(text => !text.includes("quicksand.player")), `Später war es nur der Sand: ${full[0]}`);
    news(), buried();
    await again(anna, "Anna");
  } finally {
    world.afterEvents.entityDie.unsubscribe(grave);
    watchTexts(undefined);
  }
}, { seconds: 130 });
