// Was an Blöcken etwas tut (Vermessungsstab, Feenstaub), muss auch gehen, wenn das Spiel nur sagt, dass jemand auf den Block klickte – und nur einmal, wenn es mehrfach davon spricht.
// Dazu: Eine Kunst, aus der nichts wird, sagt warum; und wer mit einer schweren Waffe zu schnell schlägt, erfährt es.
import { ItemStack, system } from "@minecraft/server";
import { taps } from "../core/press.js";
import { hold, watchTexts } from "../core/text.js";
import { life, stage } from "./lib/fight.js";
import { bag } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
const now = (me, action, ...args) => system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: me.name, action, args }));

probe("Hand: auf Blöcke tippen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  me.selectedSlotIndex = 0;
  bag(me).setItem(0, new ItemStack(`${OWN}surveyors_rod`));
  await wait(4);
  const rod = () => bag(me).getItem(0), marks = () => ["kaw:first", "kaw:second"].map(key => rod().getDynamicProperty(key)?.split("|").slice(1).map(Number));
  const spot = (x, z) => ({ x: at.x + x, y: at.y - 1, z: at.z + z });
  /** Was das Spiel bei jedem Klick auf einen Block sagt (ein Probenspieler löst `playerInteractWithBlock` nicht aus); `first`: neu gedrückt */
  const tap = (where, first = true, face = "Up") => taps(me, bag(me).getItem(0), dimension.getBlock(where), face, first);
  // Ein Klick, der sich dreimal meldet: davor, danach und als Benutzen
  tap(spot(2, 2));
  now(me, "useOnBlock", 0, spot(2, 2), "Up");
  now(me, "use", 0);
  now(me, "stopUse");
  await wait(4);
  equal(marks(), [[at.x + 2, at.y - 1, at.z + 2], undefined], "erste Ecke, einmal");
  tap(spot(2, 2), false);
  await wait(5);
  tap(spot(5, 6), false);
  await wait(5);
  equal(marks(), [[at.x + 2, at.y - 1, at.z + 2], undefined], "die Taste gehalten: noch keine zweite");
  // Früher geschah hier nichts: Das Spiel sagt nur, dass er auf den Block klickte
  tap(spot(5, 6));
  await wait(3);
  equal(marks(), [[at.x + 2, at.y - 1, at.z + 2], [at.x + 5, at.y - 1, at.z + 6]], "zweite Ecke");
  await wait(6);

  // Eine Axt an einem Stamm der Mod: Bei Axt und Hacke meldet das Spiel den Klick nach Microsofts Beschreibung nie von selbst
  const log = { x: at.x + 3, y: at.y, z: at.z + 3 };
  dimension.setBlockType(log, `${OWN}glimmerwood_log`);
  bag(me).setItem(0, new ItemStack(`${OWN}steel_axe`));
  await wait(4);
  tap(log, true, "North");
  await wait(3);
  equal(dimension.getBlock(log).typeId, `${OWN}stripped_glimmerwood_log`, "entrindet");
  dimension.setBlockType(log, "minecraft:air");

  // Feenstaub auf einem Rahmen aus Mondsteinziegeln
  const base = { x: at.x - 6, y: at.y, z: at.z + 6 };
  for (let x = 0; x < 4; x++) for (let y = 0; y < 5; y++) if (x === 0 || x === 3 || y === 0 || y === 4) dimension.setBlockType({ x: base.x + x, y: base.y + y, z: base.z }, `${OWN}moonstone_bricks`);
  bag(me).setItem(0, new ItemStack(`${OWN}fae_dust`, 3));
  await wait(4);
  tap({ ...base, x: base.x + 1 });
  await wait(5);
  tap({ ...base, x: base.x + 1 }, false);
  await wait(20);
  const veil = dimension.getBlock({ x: base.x + 1, y: base.y + 1, z: base.z })?.typeId;
  ok(veil !== "minecraft:air" && bag(me).getItem(0)?.amount === 2, `das Tor geht auf und kostet einmal Staub: ${veil}, noch ${bag(me).getItem(0)?.amount}`);
  for (let x = 0; x < 4; x++) for (let y = 0; y < 5; y++) dimension.setBlockType({ x: base.x + x, y: base.y + y, z: base.z }, "minecraft:air");
  await wait(4);
  await act("sneak", false);
});

probe("Hand: warum nichts geschieht", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), told = [];
  await s.reset();
  watchTexts((who, kind, part) => who.id === me.id && kind === "bar" && told.push(JSON.stringify(part)));
  const said = key => told.some(line => line.includes(`kaw.ausruestung.${key}`));
  const use = async name => {
    await s.hold(name);
    told.length = 0;
    await act("use", 0);
    await act("stopUse");
    await wait(3);
  };
  try {
    await use("shepherd_crook");
    ok(said("miss.target") && !s.cooldown("shepherd_crook"), `Hirtenstab ohne Ziel: ${told}`);
    for (let y = 0; y < 3; y++) for (let x = -1; x <= 1; x++) dimension.setBlockType({ x: at.x + x, y: at.y + y, z: at.z + 1 }, "minecraft:stone");
    for (const name of ["phase_blade", "soul_scythe", "minute_hand"]) {
      await use(name);
      ok(said("miss.room") && !s.cooldown(name), `${name} vor einer Wand: ${told}`);
    }
    for (let y = 0; y < 3; y++) for (let x = -1; x <= 1; x++) dimension.setBlockType({ x: at.x + x, y: at.y + y, z: at.z + 1 }, "minecraft:air");
    await use("sapphire_spear");
    await wait(20);
    await use("sapphire_spear");
    ok(said("miss.rest"), `Wasserschild ruht: ${told}`);
    // Dreimal zu schnell mit dem Morgenstern
    const cow = await s.dummy(2.4);
    await s.hold("morning_star");
    await s.face(cow);
    told.length = 0;
    const lost = [], hints = () => told.filter(line => line.includes("kaw.ausruestung.hasty")).length;
    const strike = async () => {
      hold(me, 0);                                          // (der Erzähler des Spielbeginns spricht, wann er will)
      const before = life(cow);
      cow.teleport(s.spot(2.4), { keepVelocity: false });
      await act("attack", cow.id);
      await wait(9);
      lost.push(Math.round((before - life(cow)) * 10) / 10);
    };
    // (spricht gerade jemand anderes in dieser Zeile, kommt der Hinweis beim nächsten Hieb: Er darf nicht verloren gehen)
    for (let i = 0; i < 14 && (i < 4 || !hints()); i++) await strike();
    for (let i = 0; i < 3; i++) await strike();
    ok(lost[0] > 8 && lost[3] < 6 && hints() === 1, `Morgenstern, alle elf Ticks: ${lost}, gesagt: ${told}`);
  } finally {
    watchTexts(undefined);
  }
  await s.reset();
});
