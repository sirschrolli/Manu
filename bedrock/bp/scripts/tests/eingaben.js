// Maus und Tastatur, wie sie ein Mensch wirklich drückt: einen Augenblick zu lang, einmal zu oft, weiter, obwohl es schon vorbei ist. Die anderen Proben spielen mit `hands`, also
// mit einer perfekten Taste; hier kommen Mausklicks an, so wie sie das Spiel meldet (`click`, `rodUsed`: ein Probenspieler selbst schlägt und benutzt höchstens zweimal je Sekunde).
import { InputPermissionCategory, ItemStack, system, world } from "@minecraft/server";
import { bot } from "./lib/bot.js";
import { life, round, stage } from "./lib/fight.js";
import { probe } from "./lib/probe.js";
import { hold } from "../core/text.js";
import { chop, heat } from "../craft/games.js";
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
  for (let i = 0; i < 80 && playing(me); i++) {
    const { fight } = session(me).game;
    hands(me, { held: fight.zone + fight.size / 2 < fight.fish });
    await wait(1);
  }
  const caught = !castOf(me) && justPlayed(me);
  await wait(3);
  await press();
  equal([caught, castOf(me)?.state ?? null], [true, null], "der Klick zu viel nach dem Fang wirft nicht");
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
    hands(me, { held: session(me).game.fight.fish < 0.5 });
    await wait(1);
  }
  hands(me, { held: false });
  await wait(3);
  await press();
  equal(castOf(me)?.state, "wait", "er entkam: Der Haken bleibt draußen, trotz des Klicks zu viel");
  if (castOf(me)) reelIn(castOf(me), true);
}, { seconds: 90 });

probe("eingaben_ofen", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  /** Beginnt ein Spiel und wartet, bis es läuft */
  const begin = async game => {
    let result;
    play(me, game).then(value => (result = value ?? -1));
    await wait(8);
    hands(me, { tap: true });
    await wait(2);
    return { result: () => result, state: () => session(me)?.game.state() };
  };
  // Wer ungeduldig drauflosklickt, ohne je eine Pause zu machen, für den begann bis 1.0.11 gar kein Spiel
  play(me, heat());
  for (let i = 0; i < 40 && !session(me).running; i += 5) click(me), await wait(5);
  ok(session(me).running, "auch wer ohne Pause klickt, kommt hinein");
  quit(me);
  await wait(12);
  // Ein Mausklick ist ein Stoß mit dem Blasebalg: Man sieht ihn, aber er wirft das Feuer nicht durch die ganze Röhre. Meldet er sich doppelt (Hieb und Benutzung), bleibt es einer
  const one = await begin(heat()), rises = [];
  for (const twice of [false, true]) {
    for (let i = 0; i < 60 && one.state().level > 0; i++) await wait(1);
    let high = 0;
    click(me);
    if (twice) click(me), await wait(1), click(me);
    for (let i = 0; i < 14; i++) await wait(1), high = Math.max(high, one.state().level);
    rises.push(high);
  }
  ok(rises[0] > 0.03 && rises[0] < 0.2 && rises[1] < rises[0] * 1.6, `ein Klick hebt die Hitze um ${rises[0].toFixed(3)}, doppelt gemeldet um ${rises[1].toFixed(3)}; das Feld ist ${(one.state().half * 2).toFixed(3)} hoch`);
  quit(me);
  await wait(2);
  // Mit der Maus allein, alle paar Ticks ein Klick, wenn das Feuer unter der Mitte ist: Das muss reichen
  const all = await begin(heat()), game = session(me).game;
  let clicks = 0;
  for (let last = -9; playing(me); await wait(1)) {
    const { level, speed } = all.state(), now = system.currentTick;
    if (now - last < 6 || level + speed * 0.3 > game.middle(session(me).me.t / 20)) continue;
    last = now;
    clicks++;
    click(me);
  }
  await wait(2);
  ok(all.result() >= 70, `Hitze nur mit Mausklicks: ${all.result()} Punkte mit ${clicks} Klicks`);

  // Schneiden: Nach dem fünften Schnitt klickt er noch einmal. Das ist kein Würzen
  const cutting = await begin(chop());
  for (let i = 0; i < 900 && !cutting.state().seasoning; i++) {
    const { knife, mark, way, pace } = cutting.state();
    hands(me, { tap: mark !== undefined && Math.abs(knife + way * pace - mark) <= pace });
    await wait(1);
  }
  await wait(8);
  click(me);
  await wait(12);
  equal([playing(me), cutting.state()?.salt, cutting.state()?.over], [true, 0, 0], "ein Klick zu viel würzt noch nicht");
  await bot(me, wait);
  await wait(2);
  ok(cutting.result() >= 60, `Schneiden nach dem Klick zu viel: ${cutting.result()} Punkte`);
  ok(me.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.Jump), "Springen ist wieder frei");
}, { seconds: 90 });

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
