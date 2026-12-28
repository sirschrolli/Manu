// Minecrafts Bogen und Armbrust verschießen die Pfeile der Mod auch dann, wenn kein gewöhnlicher dabei ist (Java: jeder Pfeil spannt den Bogen). Dafür liegt einer geborgt im Gepäck
// (gear/lent.js) – und aus dem Borgen wird nie ein Pfeil mehr oder weniger. Dazu: Der Brandpfeil brennt schon im Flug.
import { ItemStack } from "@minecraft/server";
import { isLent } from "../gear/lent.js";
import { stage } from "./lib/fight.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:", PLAIN = "minecraft:arrow", STEEL = `${MOD}steel_arrow`, FIRE = `${MOD}fire_arrow`;

probe("pfeil_geborgt", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), { bag } = s, wall = `${at.x - 9} ${at.y} ${at.z + 11} ${at.x + 9} ${at.y + 7} ${at.z + 11}`;
  // (auf dem letzten Platz liegt manchmal schon seine Chronik)
  const all = () => Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(stack => stack && stack.typeId !== `${MOD}chronicle`);
  const count = id => all().reduce((n, stack) => n + (stack.typeId === id && !isLent(stack) ? stack.amount : 0), 0), lent = () => all().filter(isLent).length;
  const flying = () => dimension.getEntities({ location: at, maxDistance: 40 }).filter(e => /arrow/.test(e.typeId) && e.typeId !== "minecraft:item");
  dimension.runCommand(`fill ${wall} stone`);
  const ready = async (weapon, ammo) => {
    bag.clearAll();
    flying().forEach(e => e.remove());
    me.teleport(s.home, { rotation: { x: 0, y: 0 } });
    me.selectedSlotIndex = 0;
    bag.setItem(0, new ItemStack(weapon));
    ammo.forEach(([id, n], i) => bag.setItem(1 + i, new ItemStack(id, n)));
    await act("lookAt", { x: at.x + 0.5, y: at.y + 2.2, z: at.z + 11 });
    await wait(12);
  };
  /** Spannt und schießt; gibt die Kennungen dessen, was danach steckt oder fliegt. */
  const shoot = async cross => {
    await act("use", 0);
    await wait(30);
    await act("stopUse");
    if (cross) {
      await wait(20);
      await act("use", 0);
      await wait(2);
      await act("stopUse");
    }
    await wait(6);
    const seen = flying().map(e => e.typeId);
    flying().forEach(e => e.remove());
    await wait(10);
    return seen;
  };

  await ready("minecraft:bow", [[STEEL, 5]]);
  equal([lent(), count(PLAIN)], [1, 0], "mit dem Bogen in der Hand liegt einer bereit");
  equal(await shoot(), [`${MOD}steel_arrow_shot`], "es fliegt der Stahlpfeil");
  equal([count(STEEL), count(PLAIN), lent()], [4, 0, 1], "vier Stahlpfeile, kein gewöhnlicher dazu, einer liegt wieder bereit");
  equal(await shoot(), [`${MOD}steel_arrow_shot`], "und noch einmal");
  equal([count(STEEL), count(PLAIN), lent()], [3, 0, 1], "drei");
  me.selectedSlotIndex = 4;
  await wait(8);
  equal([lent(), count(STEEL)], [0, 3], "weggesteckt: der geborgte ist fort");

  // Wer einen eigenen dabeihat, dem borgt niemand etwas, und seiner kommt zurück
  await ready("minecraft:bow", [[STEEL, 5], [PLAIN, 1]]);
  equal([lent(), count(PLAIN)], [0, 1], "mit einem eigenen wird keiner geborgt");
  equal(await shoot(), [`${MOD}steel_arrow_shot`], "auch dann fliegt der, der vorn liegt");
  equal([count(STEEL), count(PLAIN), lent()], [4, 1, 0], "der gewöhnliche kommt zurück");
  bag.setItem(2);
  await wait(8);
  equal(lent(), 1, "gibt er ihn weg, liegt wieder ein geborgter da");
  bag.setItem(1);
  await wait(8);
  equal([lent(), all().length], [0, 1], "ohne Pfeile der Mod braucht er keinen");

  // Die Armbrust trägt ihn in sich, bis sie schießt
  await ready("minecraft:crossbow", [[STEEL, 5]]);
  equal(lent(), 1, "auch für die Armbrust");
  equal(await shoot(true), [`${MOD}steel_arrow_shot`], "sie schießt den Stahlpfeil");
  await wait(6);
  equal([count(STEEL), count(PLAIN), lent()], [4, 0, 1], "vier, keiner zu viel");
  await ready("minecraft:crossbow", [[STEEL, 5], [PLAIN, 1]]);
  equal(await shoot(true), [`${MOD}steel_arrow_shot`], "mit einem eigenen ebenso");
  await wait(6);
  equal([count(STEEL), count(PLAIN), lent()], [4, 1, 0], "und der eigene kommt zurück");

  // Ein volles Gepäck: kein Platz, nichts verschwindet
  await ready("minecraft:bow", [[STEEL, 5]]);
  me.selectedSlotIndex = 5;
  await wait(8);
  const free = Array.from({ length: bag.size }, (_, i) => i).filter(i => !bag.getItem(i));
  for (const i of free) bag.setItem(i, new ItemStack("minecraft:dirt"));
  me.selectedSlotIndex = 0;
  await wait(8);
  equal([lent(), count("minecraft:dirt")], [0, free.length], "alles voll: keiner geborgt, nichts verdrängt");

  // Der Brandsatz brennt schon im Flug
  await ready("minecraft:bow", [[FIRE, 2]]);
  await act("use", 0);
  await wait(30);
  await act("stopUse");
  await wait(2);
  const [shot] = flying();
  ok(shot?.typeId === `${MOD}fire_arrow_shot` && shot.getComponent("minecraft:onfire"), `er brennt (${shot?.typeId} ${!!shot?.isValid && !!shot.getComponent("minecraft:onfire")})`);
  await wait(100);
  ok(!shot?.isValid || !shot.getComponent("minecraft:onfire"), "im Boden erlischt er");
  flying().forEach(e => e.remove());
  bag.clearAll();
  dimension.runCommand(`fill ${wall} air`);
}, { seconds: 90 });
