// Maus und Tastatur, wie sie ein Mensch wirklich drückt: einen Augenblick zu lang, einmal zu oft, weiter, obwohl es schon vorbei ist. Die anderen Proben spielen mit `hands`, also
// mit einer perfekten Taste – hier klickt der Probenspieler selbst (`attack`: linke Maustaste, `use`: rechte).
import { InputPermissionCategory, ItemStack, system, world } from "@minecraft/server";
import { bot } from "./lib/bot.js";
import { probe } from "./lib/probe.js";
import { chop, heat } from "../craft/games.js";
import { hands, play, playing, quit, session } from "../craft/play.js";
import { castOf, next, reelIn } from "../fishing/cast.js";
import { find } from "../fishing/kinds.js";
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
  const uses = [];
  const count = world.beforeEvents.itemUse.subscribe(({ source }) => void (source.id === me.id && uses.push(system.currentTick)));
  /** Rechte Maustaste, so viele Meldungen lang gehalten: Das Gerät schickt alle vier bis fünf Ticks eine */
  const press = async (times = 1) => {
    for (let i = 0; i < times; i++) {
      while (i && system.currentTick - uses[uses.length - 1] < 4) await wait(1);
      await act("use", 0);
    }
    await act("stopUse");
  };
  const settled = async () => {
    for (let i = 0; i < 40 && castOf(me)?.state === "fly"; i++) await wait(2);
    return castOf(me)?.state;
  };
  await press(3);
  const hook = castOf(me)?.hook.id;
  equal([uses.length, uses.every((at, i) => !i || at - uses[i - 1] <= 6), !!hook], [3, true, true], `drei Meldungen einer gehaltenen Taste ${uses}: Der Haken ist draußen`);
  equal([await settled(), castOf(me)?.hook.id], ["wait", hook], "derselbe Haken treibt");
  await wait(20);
  await press();
  await wait(2);
  equal(castOf(me) ?? null, null, "nach einer Pause holt ein Druck ihn ein");

  // Er wirft und lässt die Taste nicht mehr los: Der Haken bleibt draußen, und wenn einer beißt, gilt sie
  await wait(12);
  next.species = find("river_perch");
  let held = 0;
  while (!playing(me) && held < 60 && (held < 2 || castOf(me))) {
    const cast = castOf(me);
    if (cast?.state === "wait" || cast?.state === "near") cast.left = 1;
    await press(1);
    held++;
    while (system.currentTick - uses[uses.length - 1] < 4) await wait(1);
  }
  ok(playing(me), `gehalten bis zum Biss: Der Drill läuft (${held} Meldungen, ${castOf(me)?.state})`);
  // … er fängt ihn und klickt noch einmal weiter
  if (playing(me)) session(me).game.fight.progress = 0.99;
  for (let i = 0; i < 60 && playing(me); i++) {
    const { fight } = session(me).game;
    hands(me, { held: fight.zone + fight.size / 2 < fight.fish });
    await wait(1);
  }
  const caught = !castOf(me);
  await wait(2);
  await press();
  await wait(2);
  equal([caught, castOf(me)?.state ?? null], [true, null], "der Klick zu viel nach dem Fang wirft nicht");
  await wait(14);
  await press();
  await wait(2);
  equal(castOf(me)?.state, "fly", "danach wirft er wieder");
  // entkommen: Der Haken bleibt draußen, auch wenn er weiterklickt
  await settled();
  castOf(me).left = 2;
  for (let i = 0; i < 60 && castOf(me)?.state !== "bite"; i++) await wait(2);
  next.species = find("river_perch");
  await press();
  await wait(3);
  if (ok(playing(me), "zweiter Drill läuft")) session(me).game.fight.progress = 0.001;
  for (let i = 0; i < 80 && playing(me); i++) await wait(1);
  await wait(2);
  await press();
  await wait(2);
  equal(castOf(me)?.state, "wait", "er entkam: Der Haken bleibt draußen, trotz des Klicks zu viel");
  world.beforeEvents.itemUse.unsubscribe(count);
  if (castOf(me)) reelIn(castOf(me), true);
}, { seconds: 90 });

probe("eingaben_ofen", async ({ ok, equal, player, wait }) => {
  const { me, act } = await player();
  // Geklickt wird mit der rechten Maustaste und einer Angel in der Hand: Schlägt ein Probenspieler zu, während sein Arm noch schwingt, meldet er nichts
  bagOf(me).setItem(0, new ItemStack("minecraft:fishing_rod"));
  me.selectedSlotIndex = 0;
  await wait(4);
  const click = () => act("use", 0);
  /** Beginnt ein Spiel und wartet, bis es läuft */
  const begin = async game => {
    let result;
    play(me, game).then(value => (result = value ?? -1));
    await wait(8);
    hands(me, { tap: true });
    await wait(2);
    return { over: () => result !== undefined, result: () => result, state: () => session(me)?.game.state() };
  };
  // Wer ungeduldig drauflosklickt, ohne je eine Pause zu machen, für den begann bis 1.0.11 gar kein Spiel
  play(me, heat());
  for (let i = 0; i < 10 && !session(me).running; i++) await click(), await wait(2);
  ok(session(me)?.running, "auch wer ohne Pause klickt, kommt hinein");
  quit(me);
  await wait(12);
  // Ein Mausklick ist ein Stoß mit dem Blasebalg: Man sieht ihn, aber er wirft das Feuer nicht durch die ganze Röhre
  const one = await begin(heat());
  for (let i = 0; i < 60 && one.state().level > 0; i++) await wait(1);
  let high = 0;
  await click();
  for (let i = 0; i < 14; i++) await wait(1), high = Math.max(high, one.state().level);
  ok(high > 0.04 && high < 0.3, `ein Klick hebt die Hitze um ${high.toFixed(3)}, das Feld ist ${(one.state().half * 2).toFixed(3)} hoch`);
  quit(me);
  await wait(2);
  // Mit der Maus allein, alle paar Ticks ein Klick, wenn das Feuer unter der Mitte ist: Das muss reichen
  const all = await begin(heat()), game = session(me).game;
  let clicks = 0;
  for (let last = -9; playing(me);) {
    const { level, speed } = all.state(), now = system.currentTick;
    if (now - last > 6 && level + speed * 0.3 < game.middle(session(me).me.t / 20)) {
      last = now;
      clicks++;
      await click();
    } else await wait(1);
  }
  await wait(2);
  ok(all.result() >= 65, `Hitze nur mit Mausklicks: ${all.result()} Punkte mit ${clicks} Klicks`);

  // Schneiden: Nach dem fünften Schnitt klickt er noch einmal. Das ist kein Würzen
  const cutting = await begin(chop());
  for (let i = 0; i < 900 && !cutting.state().seasoning; i++) {
    const { knife, mark, way, pace } = cutting.state();
    hands(me, { tap: mark !== undefined && Math.abs(knife + way * pace - mark) <= pace });
    await wait(1);
  }
  await wait(8);
  await click();
  await wait(12);
  equal([playing(me), cutting.state()?.salt, cutting.state()?.over], [true, 0, 0], "ein Klick zu viel würzt noch nicht");
  await bot(me, wait);
  await wait(2);
  ok(cutting.result() >= 60, `Schneiden nach dem Klick zu viel: ${cutting.result()} Punkte`);
  ok(me.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.Jump), "Springen ist wieder frei");
}, { seconds: 90 });

probe("eingaben_schwingen", async ({ equal, player, at, wait }) => {
  // Die Sprungtaste faltet in Bedrock die Schwingen mitten im Flug zusammen; der Flügelschlag, für den sie gedrückt wurde, gilt trotzdem – aber nur in der Luft und gleich danach
  const { me, act } = await player();
  me.getComponent("minecraft:equippable").setEquipment("Chest", new ItemStack("kingdomsatwar:fae_elytra"));
  await wait(6);
  const fly = async rest => {
    me.teleport({ x: at.x - 10, y: at.y + 60, z: at.z - 14 }, { rotation: { x: 0, y: 0 } });
    await wait(10);
    await act("glide", true);
    await wait(12);
    const soared = me.isGliding;
    await act("glide", false);
    await wait(rest);
    return [soared, me.isGliding, boost(me)];
  };
  const soon = await fly(1);
  await wait(60);
  equal([soon, await fly(10)], [[true, false, true], [true, false, false]], "Flügelschlag im Augenblick des Zusammenfaltens, zehn Ticks später nicht mehr");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
}, { seconds: 40 });
