// Maus und Tastatur, wie sie ein Mensch wirklich drückt: einen Augenblick zu lang, einmal zu oft, weiter, obwohl es schon vorbei ist. Die anderen Proben spielen mit `hands`, also
// mit einer perfekten Taste; hier kommen Mausklicks an, so wie sie das Spiel meldet (`click`, `rodUsed`: ein Probenspieler selbst schlägt und benutzt höchstens zweimal je Sekunde).
import { InputPermissionCategory, ItemStack, system, world } from "@minecraft/server";
import { bot } from "./lib/bot.js";
import { life, round, stage } from "./lib/fight.js";
import { probe } from "./lib/probe.js";
import { hold } from "../core/text.js";
import { chop, heat, stir } from "../craft/games.js";
import { click, hands, justPlayed, play, playing, quit, session } from "../craft/play.js";
import { castOf, next, reelIn, rodUsed } from "../fishing/cast.js";
import { find } from "../fishing/kinds.js";
import { resting } from "../gear/lib.js";
import { boost } from "../gear/wings.js";

const bagOf = player => player.getComponent("minecraft:inventory").container;

probe("eingaben_angel", async ({ ok, equal, player, dimension, wait }) => {
  dimension.runCommand("fill 3 117 -5 13 119 5 stone");
  dimension.runCommand("fill 4 118 -4 12 119 4 water");
  dimension.runCommand("fill 3 116 -5 13 116 5 stone");
  const { me, act } = await player();
  bagOf(me).setItem(0, new ItemStack("minecraft:fishing_rod"));
  me.selectedSlotIndex = 0;
  await wait(5);
  await act("lookAt", { x: 7, y: 120.4, z: 0.5 });
  /** Rechte Maustaste, so viele Meldungen lang gehalten (alle vier Ticks eine) */
  const press = async (times = 1) => {
    for (let i = 0; i < times; i++) {
      if (i) await wait(4);
      rodUsed(me);
    }
    await wait(2);
  };
  const until = async (state, most = 60) => {
    for (let i = 0; i < most && castOf(me)?.state !== state; i++) await wait(2);
    return castOf(me)?.state;
  };
  await press(3);
  const hook = castOf(me)?.hook.id;
  equal([!!hook, await until("wait"), castOf(me)?.hook.id], [true, "wait", hook], "drei Meldungen einer gehaltenen Taste: ein Wurf, und der Haken bleibt draußen");
  await wait(20);
  await press();
  equal(castOf(me) ?? null, null, "nach einer Pause holt ein Druck ihn ein");

  // Er wirft und lässt die Taste nicht mehr los: Der Haken bleibt draußen, und wenn einer beißt, gilt sie
  await wait(12);
  next.species = find("river_perch");
  let held = 0;
  for (; !playing(me) && held < 60; held++) {
    const cast = castOf(me);
    if (cast?.state === "wait" || cast?.state === "near") cast.left = 1;
    rodUsed(me);
    await wait(4);
    if (!castOf(me)) break;
  }
  ok(playing(me) && held > 3, `gehalten bis zum Biss: Der Drill läuft (${held} Meldungen, ${castOf(me)?.state})`);
  // … er fängt ihn und klickt noch einmal weiter
  if (playing(me)) session(me).game.fight.progress = 0.99;
  for (let i = 0; i < 120 && playing(me) && !session(me).game.shown; i++) {
    const { fight } = session(me).game;
    hands(me, { held: fight.zone + fight.size / 2 < fight.fish });
    await wait(1);
  }
  // auf dem Band steht, was es war – bis er klickt
  const caught = !castOf(me) && !!session(me)?.game.shown;
  await wait(20);
  click(me);
  await wait(3);
  const closed = !playing(me) && justPlayed(me);
  await press();
  equal([caught, closed, castOf(me)?.state ?? null], [true, true, null], "der Klick zu viel nach dem Fang wirft nicht");
  await wait(14);
  await press();
  equal(castOf(me)?.state, "fly", "danach wirft er wieder");
  // entkommen: Der Haken bleibt draußen, auch wenn er weiterklickt
  await until("wait");
  castOf(me).left = 2;
  await until("bite");
  next.species = find("river_perch");
  await press();
  if (ok(playing(me), "zweiter Drill läuft")) session(me).game.fight.progress = 0.001;
  // (die Hand zieht immer dorthin, wo der Fisch nicht ist: Sonst steht er manchmal von selbst im Feld und bleibt dran)
  for (let i = 0; i < 160 && playing(me); i++) {
    const { fight, shown } = session(me).game;
    if (!shown) hands(me, { held: fight.fish < 0.5 });
    await wait(1);
  }
  await wait(3);
  await press();
  equal(castOf(me)?.state, "wait", "er entkam: Der Haken bleibt draußen, trotz des Klicks zu viel");
  if (castOf(me)) reelIn(castOf(me), true);
}, { seconds: 90 });

/** Stellt ihn vor eine Kochstelle: Dort liegt sein Fadenkreuz auf dem Block, wie bei einem, der sie eben angeklickt hat. */
async function before(type, { me, act, dimension, at, wait }) {
  const block = dimension.getBlock({ x: at.x + 2, y: at.y, z: at.z });
  block.setType(`kingdomsatwar:${type}`);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  await wait(3);
  await act("lookAt", block.center());
  return block;
}
probe("eingaben_ofen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), oven = await before("bake_oven", { me, act, dimension, at, wait });
  /** Beginnt ein Spiel und wartet, bis es läuft */
  const begin = async game => {
    let result;
    play(me, game, { at: oven.location, block: oven }).then(value => (result = value ?? -1));
    await wait(8);
    hands(me, { tap: true });
    await wait(2);
    return { result: () => result, state: () => session(me)?.game.state() };
  };
  // Die Titelkarte steht beim ersten Mal lange genug zum Lesen da und geht dann von selbst; danach steht sie so lange wie in Java
  play(me, heat(), { at: oven.location, block: oven });
  let first = 0, again = 0;
  for (; first < 120 && !session(me).running; first++) await wait(1);
  quit(me);
  await wait(2);
  play(me, heat(), { at: oven.location, block: oven });
  for (; again < 120 && !session(me).running; again++) await wait(1);
  ok(first >= 85 && first <= 95 && again >= 31 && again <= 37, `Titelkarte: beim ersten Mal ${first} Ticks, danach ${again}`);
  quit(me);
  await wait(12);

  // Die linke Maustaste am Block vor ihm: Solange sie unten ist, facht er an, auf den Tick genau. Der Ofen bleibt stehen
  const one = await begin(heat()), speeds = [];
  await wait(6);
  await act("breakBlock", oven.location, "West");
  for (let i = 0; i < 12; i++) await wait(1), speeds.push(one.state().speed);
  await act("stopBreak");
  for (let i = 0; i < 12; i++) await wait(1), speeds.push(one.state().speed);
  const shown = speeds.map(v => v.toFixed(2)).join(" ");
  ok(speeds[11] > 0.25 && speeds.slice(1, 12).every((v, i) => v > speeds[i] - 0.15) && speeds[23] < speeds[11] - 0.3, `gehalten steigt die Hitze, losgelassen sinkt sie: ${shown}`);
  equal(oven.typeId, "kingdomsatwar:bake_oven", "der Ofen steht noch");
  quit(me);
  await wait(12);

  // Ein Mausklick ist ein kurzer Stoß mit dem Blasebalg. Meldet er sich doppelt (Hieb und Benutzung), bleibt es einer
  const two = await begin(heat({ calm: true })), rises = [];               // (ein Windstoß im selben Augenblick verfälschte die Messung)
  for (const twice of [false, true]) {
    for (let i = 0; i < 60 && two.state().level > 0; i++) await wait(1);
    let high = 0;
    click(me);
    if (twice) click(me), await wait(1), click(me);
    for (let i = 0; i < 14; i++) await wait(1), high = Math.max(high, two.state()?.level ?? 0);
    rises.push(high);
  }
  ok(rises[0] > 0.004 && rises[0] < 0.12 && rises[1] < rises[0] * 1.6 + 0.01, `ein Klick hebt die Hitze um ${rises[0].toFixed(3)}, doppelt gemeldet um ${rises[1].toFixed(3)}; das Feld ist ${((two.state()?.half ?? 0) * 2).toFixed(3)} hoch`);
  quit(me);
  await wait(12);
  // Die rechte Maustaste am Block: gemeldet alle vier Ticks (`first`: nur das erste Mal neu gedrückt). Damit allein muss es reichen
  const all = await begin(heat()), game = session(me).game;
  let last = -9, was = false, presses = 0;
  for (; playing(me); await wait(1)) {
    const { level, speed } = all.state() ?? {}, now = system.currentTick;
    if (level === undefined) break;
    const wants = level + speed * 0.4 < game.middle(session(me).me.t / 20);
    if (wants && (!was || now - last >= 4)) click(me, !was), last = now, presses += was ? 0 : 1;
    was = wants;
  }
  await wait(2);
  ok(all.result() >= 70, `Hitze mit der rechten Maustaste: ${all.result()} Punkte, ${presses}-mal gedrückt`);

  // Schneiden: Nach dem fünften Schnitt klickt er noch einmal. Das ist kein Würzen
  const cutting = await begin(chop());
  for (let i = 0; i < 1200 && !cutting.state().seasoning; i++) {
    const { knife, mark, way, pace, rest } = cutting.state();
    hands(me, { tap: !rest && mark !== undefined && Math.abs(knife + way * pace - mark) <= pace });
    await wait(1);
  }
  await wait(8);
  click(me);
  await wait(14);
  equal([playing(me), cutting.state()?.salt, cutting.state()?.over], [true, 0, 0], "ein Klick zu viel würzt noch nicht");
  await bot(me, wait);
  await wait(2);
  ok(cutting.result() >= 60, `Schneiden nach dem Klick zu viel: ${cutting.result()} Punkte`);
  ok([InputPermissionCategory.Jump, InputPermissionCategory.Camera, InputPermissionCategory.LateralMovement].every(kind => me.inputPermissions.isPermissionCategoryEnabled(kind)), "Springen, Umschauen und Laufen sind wieder frei");
}, { seconds: 110 });

probe("eingaben_ruehren", async ({ ok, equal, player, dimension, at, wait }) => {
  // Gerührt wird mit der Maus: Seine Figur dreht sich, sein Bild steht still, und danach schaut er wieder dorthin, wohin er schaute
  const { me, act } = await player(), stove = await before("kitchen_stove", { me, act, dimension, at, wait }), look = me.getRotation();
  let score;
  play(me, stir(), { at: stove.location, block: stove }).then(value => (score = value ?? -1));
  await wait(2);
  ok(me.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.Camera), "beim Rühren darf er die Maus bewegen");
  await wait(8);
  hands(me, { tap: true });
  await wait(2);
  // … wirklich gedreht, nicht nur so getan: Der Löffel geht nach rechts, wenn er nach rechts schaut
  const from = session(me).game.state().spoon, turned = me.getRotation();
  me.teleport(me.location, { rotation: { x: turned.x, y: turned.y + 6 } });
  await wait(2);
  const to = session(me).game.state().spoon;
  ok(to.x > from.x + 3 || from.x > 34, `sechs Grad nach rechts: Der Löffel geht von ${from.x.toFixed(1)} nach ${to.x.toFixed(1)}`);
  await bot(me, wait);
  await wait(2);
  ok(score >= 60, `mit der Maus gerührt: ${score} Punkte`);
  const now = me.getRotation();
  ok(Math.abs(now.x - look.x) < 2 && Math.abs(((now.y - look.y + 540) % 360) - 180) < 2, `danach schaut er wie vorher: ${JSON.stringify(look)} -> ${JSON.stringify(now)}`);
  // mit Stick oder WASD geht es auch
  let sticks;
  play(me, stir(), { at: stove.location, block: stove }).then(value => (sticks = value ?? -1));
  await wait(8);
  for (let i = 0; i < 400 && playing(me); i++) {
    const s = session(me), { aim, state } = s.game;
    if (!s.running) hands(me, { tap: s.wait > 8 });
    else {
      const { x, y } = aim(s.me), { spoon } = state(), goal = { x: spoon.x + x, y: spoon.y + y }, far = Math.hypot(goal.x, goal.y) || 1;
      hands(me, { x: goal.x / far, y: -goal.y / far });
    }
    await wait(1);
  }
  await wait(2);
  ok(sticks >= 60, `mit dem Stick gerührt: ${sticks} Punkte`);
  equal(me.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.LateralMovement), true, "Laufen ist wieder frei");
}, { seconds: 60 });

probe("eingaben_rute", async ({ ok, equal, player, dimension, wait }) => {
  // Unsere Ruten lassen sich halten: Im Drill gilt die rechte Maustaste auf den Tick genau
  dimension.runCommand("fill 3 117 -5 13 119 5 stone");
  dimension.runCommand("fill 4 118 -4 12 119 4 water");
  dimension.runCommand("fill 3 116 -5 13 116 5 stone");
  const { me, act } = await player();
  bagOf(me).setItem(0, new ItemStack("kingdomsatwar:iron_fishing_rod"));
  me.selectedSlotIndex = 0;
  await wait(5);
  await act("lookAt", { x: 7, y: 120.4, z: 0.5 });
  await act("use", 0);
  for (let i = 0; i < 60 && castOf(me)?.state !== "wait"; i++) await wait(2);
  if (!ok(castOf(me)?.state === "wait", `mit der Taste ausgeworfen: ${castOf(me)?.state}`)) return;
  await act("stopUse");
  castOf(me).left = 2;
  for (let i = 0; i < 80 && castOf(me)?.state !== "bite"; i++) await wait(2);
  next.species = find("river_perch");
  await wait(8);
  await act("use", 0);
  await wait(2);
  if (!ok(playing(me), `beim Biss gedrückt: Der Drill läuft (${castOf(me)?.state})`)) return;
  await act("stopUse");
  await wait(16);                                                      // („Biss!“ steht eine halbe Sekunde da)
  const { fight } = session(me).game, speeds = [];
  const watch = async n => {
    for (let i = 0; i < n; i++) fight.progress = 0.5, await wait(1), speeds.push(Number(fight.speed.toFixed(2)));
  };
  await act("use", 0);
  await watch(9);
  await act("stopUse");
  await watch(8);
  ok(speeds[8] > 0.45 && speeds[16] < speeds[8] - 0.4, `gehalten steigt die Zone, losgelassen sinkt sie: ${speeds}`);
  equal(castOf(me)?.state, "fight", "der Haken ist noch draußen");
  quit(me);
  await wait(3);
  if (castOf(me)) reelIn(castOf(me), true);
}, { seconds: 60 });

probe("eingaben_schwingen", async ({ equal, player, at, wait }) => {
  // Die Sprungtaste faltet in Bedrock die Schwingen mitten im Flug zusammen; der Flügelschlag, für den sie gedrückt wurde, gilt trotzdem – aber nur gleich danach
  const flown = [];
  for (const rest of [0, 10]) {
    const { me, act } = await player({ name: `Flug${rest}` });
    me.getComponent("minecraft:equippable").setEquipment("Chest", new ItemStack("kingdomsatwar:fae_elytra"));
    await wait(6);
    me.teleport({ x: at.x - 10, y: at.y + 60, z: at.z - 14 }, { rotation: { x: 0, y: 0 } });
    await wait(10);
    // (der Probenspieler breitet die Schwingen nicht jedes Mal gleich aus: Daran, nicht am Flügelschlag, lag es, wenn diese Probe rot war)
    for (let i = 0; i < 5 && !me.isGliding; i++) {
      await act("glide", true);
      await wait(12);
    }
    const soared = me.isGliding;
    await act("glide", false);
    if (rest) await wait(rest);
    flown.push([soared, me.isGliding, boost(me)]);
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  }
  equal(flown, [[true, false, true], [true, false, false]], "Flügelschlag im Augenblick des Zusammenfaltens, zehn Ticks später nicht mehr");
}, { seconds: 40 });

probe("eingaben_waffen", async ({ ok, player, dimension, at, wait }) => {
  // Eine schwere Waffe muss ausholen. Ein Klick in einen Block (hohes Gras, die Wand hinter dem Gegner) hat damit nichts zu tun, und wer losklickt wie mit jedem Schwert, erfährt, warum es nichts hilft
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), sources = [];
  const seen = world.afterEvents.playerSwingStart.subscribe(({ player: { id }, swingSource }) => void (id === me.id && sources.push(swingSource)));
  await s.reset();
  const target = await s.dummy(2.4), rock = { x: at.x - 1, y: at.y, z: at.z };
  dimension.getBlock(rock).setType("minecraft:obsidian");
  await s.hold("draconium_warhammer");
  const blow = async () => {
    await s.face(target);
    const before = life(target);
    hold(me, 0);                                            // (der Erzähler des Spielbeginns spricht, wann er will; solange wartet der Hinweis)
    await act("attack", target.id);
    await wait(1);
    const lost = before - life(target);
    target.teleport(s.spot(2.4), { keepVelocity: false });
    return round(lost);
  };
  await wait(40);
  const full = await blow();
  await wait(40);
  await act("breakBlock", rock, "East");
  await wait(2);
  await act("stopBreak");
  const mined = sources.includes("Mine"), after = await blow();
  ok(mined && Math.abs(after - full) < 1, `Kriegshammer: ausgeholt ${full}, gleich nach einem Hieb in den Stein ${after} (${[...new Set(sources)]})`);
  const hurried = [];
  await wait(40);
  for (let i = 0; i < 4; i++) hurried.push(await blow()), await wait(3);
  ok(hurried[0] > full - 1 && hurried[3] < full * 0.5 && resting(me, "hasty_draconium_warhammer") > 0, `losgeklickt: ${hurried}, und er erfährt es (${resting(me, "hasty_draconium_warhammer")})`);
  world.afterEvents.playerSwingStart.unsubscribe(seen);
  dimension.getBlock(rock).setType("minecraft:air");
  await s.reset();
}, { seconds: 60 });
