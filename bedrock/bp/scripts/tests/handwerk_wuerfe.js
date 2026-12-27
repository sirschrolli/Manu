// Geworfen, und dann ist das Land fort, ehe es herunterkommt (der Werfer reist mit dem Wegstein, durch ein Portal, in eine Kampfwelt): Der Sturmdreizack kommt trotzdem zurück, und
// nirgends steht später einer ohne Herrn. Ein Wurfspeer fällt weiter, sobald wieder jemand da ist, bleibt stecken und lässt sich aufheben. Und wer stirbt, während sein Dreizack
// fliegt, bekommt ihn, sobald er wieder lebt.
import { ItemStack } from "@minecraft/server";
import { withArea } from "../boss/core/area.js";
import { pack } from "../items/stack.js";
import { stage } from "./lib/fight.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:", NAME = "Ventors Zorn";

probe("handwerk_wuerfe", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), { bag } = s, field = { x: at.x + 700, y: at.y, z: at.z };
  const all = type => dimension.getEntities({ type: MOD + type }), items = id => Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(stack => stack?.typeId === MOD + id);
  const back = async (id, ticks = 200) => {
    for (let i = 0; i < ticks && !items(id).length; i += 5) await wait(5);
    return items(id).map(stack => stack.nameTag ?? "");
  };
  const trident = () => {
    const stack = new ItemStack(`${MOD}storm_trident`);
    stack.nameTag = NAME;
    bag.setItem(0, stack);
  };
  const plate = what => dimension.runCommand(`fill ${field.x - 10} ${field.y - 1} ${field.z - 10} ${field.x + 10} ${field.y - 1} ${field.z + 10} ${what}`);
  /** Wirft, was er hält, weit draußen senkrecht in den Himmel, ist gleich darauf wieder daheim und wartet, bis dort nichts mehr geladen ist. */
  const leave = async (type, draw) => {
    let shot;
    await withArea(dimension, field, 32, async () => {
      plate("stone");
      me.teleport({ x: field.x + 0.5, y: field.y, z: field.z + 0.5 }, { dimension });
      await wait(5);
      await act("lookAt", { x: field.x + 0.6, y: field.y + 60, z: field.z + 0.5 });
      await wait(4);
      await act("use", 0);
      await wait(draw);
      await act("stopUse");
      [shot] = all(type);
      me.teleport(s.home, { dimension });
    });
    if (!ok(shot, `${type}: nicht geworfen`)) return;
    let ticks = 0;
    for (; ticks < 300 && shot.isValid; ticks++) await wait(1);
    ok(!shot.isValid && ticks < 90, `${type}: flog nicht mehr, als das Land ging (nach ${ticks} Ticks)`);
  };

  // Der Dreizack
  trident();
  await wait(3);
  await leave("storm_trident", 16);
  equal(await back("storm_trident"), [NAME], "Dreizack geworfen und fortgereist: wieder da");
  await withArea(dimension, field, 32, async () => {
    await wait(60);
    equal(all("storm_trident").length, 0, "Dreizacke ohne Herrn");
    for (const e of all("storm_trident")) e.remove();
  });

  // Der Wurfspeer
  bag.setItem(0, new ItemStack(`${MOD}javelin`));
  await wait(3);
  await leave("thrown_javelin", 24);
  await withArea(dimension, field, 32, async () => {
    let lies;
    for (let i = 0; i < 40 && !lies; i++) {
      await wait(5);
      lies = all("thrown_javelin").find(e => e.getProperty(`${MOD}stuck`));
    }
    const found = all("thrown_javelin"), [spot] = found.map(e => e.location);
    ok(lies, `der Wurfspeer steckt nirgends: ${JSON.stringify(found.map(e => [e.location, e.getVelocity()]))}`);
    if (spot) {
      me.teleport({ x: spot.x, y: field.y, z: spot.z }, { dimension });
      equal((await back("javelin", 60)).length, 1, "Wurfspeer aufgehoben, sobald jemand hinkommt");
      me.teleport(s.home, { dimension });
    }
    for (const e of all("thrown_javelin")) e.remove();
    plate("air");
  });

  // Sein Werfer stirbt, während er fliegt, und lebt erst wieder, wenn er längst heimkehren wollte
  for (let i = 0; i < bag.size; i++) bag.setItem(i);
  trident();
  await wait(3);
  await act("lookAt", { x: at.x + 0.5, y: at.y, z: at.z + 12.5 });
  await act("use", 0);
  await wait(16);
  await act("stopUse");
  equal(items("storm_trident").length, 0, "geworfen");
  dimension.runCommand("gamerule doimmediaterespawn false");            // (er liegt eine Weile da, wie jemand, der erst noch auf den Knopf drücken muss)
  me.kill();
  await wait(40);
  ok(!(me.getComponent("minecraft:health").currentValue > 0) && !all("storm_trident").length, "der Dreizack wollte nicht heim, solange der Werfer tot war");
  await act("respawn");
  dimension.runCommand("gamerule doimmediaterespawn true");
  await wait(10);
  me.teleport(s.home, { dimension });
  equal(await back("storm_trident", 300), [NAME], "gestorben, während er flog: wieder da");
}, { seconds: 120 });

probe("handwerk_spiegel", async ({ ok, equal, player, dimension, at, wait }) => {
  // Ein Spiegelschild wirft den Speer eines anderen zurück: Es bleibt dessen Speer – nicht der, den der Träger selbst zuletzt warf (der wäre dann zweimal da)
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), { bag } = s, SPEAR = `${MOD}thrown_javelin`;
  const named = name => {
    const stack = new ItemStack(`${MOD}javelin`);
    stack.nameTag = name;
    return stack;
  };
  const flying = () => dimension.getEntities({ type: SPEAR });
  bag.setItem(0, named("Seiner"));
  await wait(3);
  await s.face(s.spot(8, 0, 6));
  await act("use", 0);
  await wait(24);
  await act("stopUse");
  await wait(2);
  if (!ok(flying().length === 1, "nicht geworfen")) return;
  for (const e of flying()) e.remove();
  bag.setItem(0);
  s.put("Offhand", "mirror_shield");
  await s.face(s.spot(5));                                              // vor ihm auf den Boden: Dort steckt er gleich
  await act("sneak", true);
  await wait(14);
  const spear = dimension.spawnEntity(SPEAR, s.spot(2.5, 0, 1.4));
  spear.setDynamicProperty("kaw:stack", JSON.stringify(pack(named("Fremder"))));
  me.applyDamage(5, { damagingProjectile: spear });
  await wait(3);
  const [thrown] = flying();
  ok(thrown && thrown.id !== spear.id, `nicht zurückgeworfen: ${flying().length}`);
  await act("sneak", false);
  await wait(20);
  if (thrown?.isValid) me.teleport({ x: thrown.location.x, y: at.y, z: thrown.location.z });
  await wait(20);
  equal(Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(stack => stack?.typeId === `${MOD}javelin`).map(stack => stack.nameTag ?? ""), ["Fremder"], "aufgehoben");
  for (const e of flying()) e.remove();
});
