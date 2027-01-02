// Der erste Start: Die Frage „allein oder gemeinsam?“, der Warteraum am Feuer, Schutz und stehende Uhr, Bereitmelden, der Start für alle zugleich.
import { CommandPermissionLevel, InputPermissionCategory as Input, system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { hurt } from "../core/combat.js";
import { partyOf, resetGroups } from "../story/group.js";
import { read } from "../core/store.js";
import { arrive, ask as ask_, forgetRoom, resetStart, skipStart, startState, waits } from "../story/start.js";
import { introOf, watching } from "../story/intro/index.js";
import { own, reach, resetPlayer } from "../story/state.js";
import { answers, probe } from "./lib/probe.js";

const life = entity => entity.getComponent("minecraft:health").currentValue;
/** Als wäre er noch nie in dieser Welt gewesen (`intro`: Dann läuft es auch; sonst kennt er es schon). */
const fresh = (player, intro = false) => {
  resetPlayer(player);
  own.of(player).flags = [];
  if (!intro) reach(player, "intro_seen");
};
const free = player => [Input.LateralMovement, Input.Jump].every(what => player.inputPermissions.isPermissionCategoryEnabled(what));

probe("Start", async ({ ok, equal, player, dimension, at, wait }) => {
  resetGroups();
  resetStart();
  skipStart(false);
  const cycle = world.gameRules.doDayLightCycle, spawning = world.gameRules.doMobSpawning;
  try {
    // --- allein: Die Frage kommt, die Welt hält an, eine Antwort genügt
    skipStart();
    const { me: anna, act } = await player({ name: "Annika" });
    const { me: bert, act: bertAct } = await player({ name: "Bertram", at: { x: at.x + 9.5, y: at.y, z: at.z + 0.5 } });
    skipStart(false);
    // (die Frage kommt nur, wenn sonst niemand da ist – Bertram gilt hier als noch nicht angekommen)
    const alone = person => ask_(person);
    fresh(anna, true);
    resetStart();
    world.gameRules.doDayLightCycle = true;
    world.gameRules.doMobSpawning = true;
    answers(anna, []);
    alone(anna);
    ok(waits(anna) && ask("waiting", { player: anna }) && startState().question === anna.id, "die Frage steht");
    ok(!world.gameRules.doDayLightCycle && !world.gameRules.doMobSpawning && !free(anna), "die Welt hält an");
    const before = life(anna);
    hurt(anna, 5);
    await wait(3);
    equal(life(anna), before, "dabei geschieht nichts");
    await wait(60);
    ok(waits(anna), "weggetippt: Die Frage kommt wieder");
    answers(anna, ["gui.kingdomsatwar.start.alone"]);
    for (let i = 0; i < 12 && !watching(anna); i++) await wait(5);
    ok(watching(anna) && waits(anna) && startState().stage === 2 && startState().held, "allein losgelegt: Das Intro läuft, die Welt steht noch");
    const skip = async (person, press) => {
      for (let i = 0; i < 100 && (introOf(person)?.t ?? 0) < 2; i++) await wait(5);
      await press("sneak", true);
      for (let i = 0; i < 20 && watching(person); i++) await wait(5);
      await press("sneak", false);
    };
    await skip(anna, act);
    ok(!watching(anna) && !waits(anna) && free(anna), "übersprungen: Es geht los");
    ok(world.gameRules.doDayLightCycle && world.gameRules.doMobSpawning && !startState().held, "die Welt läuft weiter");
    arrive(anna);
    ok(!waits(anna), "in einer begonnenen Welt fragt niemand mehr");
    fresh(bert, true);
    arrive(bert);
    ok(watching(bert) && !watching(anna) && !startState().held, "wer später kommt, sieht das Intro für sich; die Welt läuft weiter");
    await skip(bert, bertAct);
    ok(!watching(bert) && free(bert), "auch er spielt mit");

    // --- gemeinsam: Warteraum am Feuer; der Zweite kommt, meldet sich bereit, und es geht für beide los
    fresh(anna);
    resetStart();
    answers(anna, ["gui.kingdomsatwar.start.together"]);
    alone(anna);
    for (let i = 0; i < 16 && !startState().room; i++) await wait(5);
    const { fire } = startState().room ?? {};
    ok(startState().room?.host === anna.id && fire && dimension.getBlock(fire)?.typeId === "minecraft:campfire", "Warteraum mit Lagerfeuer");
    ok(Math.hypot(anna.location.x - fire.x - 0.5, anna.location.z - fire.z - 0.5) < 4, "sie sitzt am Feuer");
    answers(anna, []);
    fresh(bert);
    answers(bert, []);
    arrive(bert);
    await wait(5);
    equal(startState().room.players, [[anna.id, true], [bert.id, false]], "beide da, einer bereit");
    ok(waits(bert) && !free(bert) && Math.hypot(bert.location.x - fire.x - 0.5, bert.location.z - fire.z - 0.5) < 4, "auch er sitzt am Feuer");
    answers(bert, ["gui.kingdomsatwar.lobby.ready"]);
    for (let i = 0; i < 30 && !startState().room.players[1][1]; i++) await wait(5);
    ok(startState().room.players[1][1], "bereit");
    answers(bert, []);
    answers(anna, ["gui.kingdomsatwar.lobby.start"]);
    for (let i = 0; i < 40 && startState().room; i++) await wait(5);
    await wait(5);
    ok(!startState().room && !waits(anna) && !waits(bert) && free(anna) && free(bert), "gemeinsam losgelegt");
    equal(partyOf(anna)?.members.map(member => member.name), ["Annika", "Bertram"], "jetzt eine Gruppe");
    ok(dimension.getBlock(fire)?.typeId === "minecraft:air", "das Feuer ist wieder weg");
    ok(world.gameRules.doDayLightCycle && !startState().held, "die Uhr läuft");

    // --- die Welt geht zu, während alle am Feuer sitzen: Beim nächsten Mal kommen Feuer und Stämme weg, und was dort stand, steht wieder da
    resetGroups();
    fresh(anna);
    resetStart();
    // (Schnee: Er bleibt auch auf dem blanken Stein der Probe liegen; Gras fiele ab)
    const white = [anna.location.x, anna.location.z].map(Math.floor), snow = (id, more = "") => dimension.runCommand(`fill ${white[0] - 14} ${fire.y} ${white[1] - 14} ${white[0] + 14} ${fire.y} ${white[1] + 14} ${id} ${more}`);
    snow("snow_layer", "replace air");
    answers(anna, ["gui.kingdomsatwar.start.together"]);
    alone(anna);
    for (let i = 0; i < 16 && !startState().room; i++) await wait(5);
    const camp = startState().camp ?? [], kinds = () => [...new Set(camp.map(([x, y, z]) => dimension.getBlock({ x, y, z })?.typeId))].sort();
    equal([startState().room?.fire && dimension.getBlock(startState().room.fire).typeId, kinds()], ["minecraft:campfire", ["minecraft:campfire", "minecraft:spruce_log"]], "Feuer und Stämme stehen");
    answers(anna, []);
    await wait(50);
    equal(read(world, "kaw:start")?.camp?.length, camp.length, "was dort stand, liegt im Spielstand");
    forgetRoom();
    await wait(30);
    equal(camp.filter(([x, y, z, id]) => dimension.getBlock({ x, y, z })?.typeId !== id), [], "nach dem Neustart steht wieder, was vorher dort stand");
    ok(camp.some(([, , , id]) => id === "minecraft:snow_layer"), `auch der Schnee (vorher ${[...new Set(camp.map(one => one[3]))]})`);
    equal(startState().camp, undefined, "der Eintrag ist fort");
    ok(!waits(anna) && free(anna), "und niemand sitzt fest");
    ok(world.gameRules.doDayLightCycle && !startState().held, "auch die Uhr läuft weiter");
    snow("air", "replace snow_layer");

    // --- Bertram verwaltet die Welt: Er führt den Warteraum, auch wenn Annika zuerst da war
    resetGroups();
    fresh(anna);
    fresh(bert);
    resetStart();
    answers(anna, ["gui.kingdomsatwar.start.together"]);
    answers(bert, []);
    alone(anna);
    for (let i = 0; i < 16 && !startState().room; i++) await wait(5);
    const rank = bert.commandPermissionLevel;
    bert.commandPermissionLevel = CommandPermissionLevel.GameDirectors;
    arrive(bert);
    await wait(5);
    equal([startState().room?.host, startState().room?.players], [bert.id, [[anna.id, false], [bert.id, true]]], "wer die Welt verwaltet, ist Gastgeber");
    bert.commandPermissionLevel = rank;

    // --- zwei kommen fast zugleich (Realm): Auch dann wird gefragt, und sie treffen sich am Feuer
    resetGroups();
    fresh(anna, true);
    fresh(bert, true);
    resetStart();
    answers(anna, []);
    answers(bert, []);
    arrive(anna);
    equal(startState().question, anna.id, "der Erste wird gefragt, auch wenn der Zweite schon in der Tür steht");
    arrive(bert);
    await wait(5);
    equal([startState().room?.host, startState().room?.players], [anna.id, [[anna.id, true], [bert.id, false]]], "zwei zugleich treffen sich am Feuer");
    // --- spielt schon jemand (eine Welt aus der Zeit vor der Frage), fragt niemand mehr
    fresh(bert, true);
    resetStart();
    reach(anna, "chronicle_given");
    arrive(bert);
    ok(!startState().question && !startState().room && watching(bert), "spielt schon jemand, sieht der Neue das Intro für sich");
    await skip(bert, bertAct);

    // --- der Gastgeber geht: Der Nächste führt
    resetGroups();
    fresh(anna);
    fresh(bert);
    resetStart();
    answers(anna, ["gui.kingdomsatwar.start.together"]);
    answers(bert, []);
    alone(anna);
    for (let i = 0; i < 16 && !startState().room; i++) await wait(5);
    arrive(bert);
    await wait(5);
    system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: "Annika", action: "leave" }));
    await wait(15);
    equal([startState().room?.host, startState().room?.players], [bert.id, [[bert.id, true]]], "der Nächste ist Gastgeber");
    answers(bert, ["gui.kingdomsatwar.lobby.alone"]);
    for (let i = 0; i < 30 && startState().room; i++) await wait(5);
    ok(!waits(bert) && free(bert) && !startState().held, "doch allein losgelegt");
  } finally {
    skipStart();
    resetStart();
    resetGroups();
    world.gameRules.doDayLightCycle = cycle;
    world.gameRules.doMobSpawning = spawning;
  }
}, { seconds: 90 });
