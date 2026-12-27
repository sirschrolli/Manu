// Schießen und werfen, wie es eine Hand tut: ein Ziel dicht vor der Nase, vom Pferd und vom Drachen herab. Dort schaut man auf seine Gegner hinunter, und das eigene Reittier ist im Weg:
// In Java fliegt alles, was der Reiter schießt, durch es hindurch.
import { ItemStack, system, world } from "@minecraft/server";
import { giveDragon } from "../companions/admin.js";
import { addMana } from "../core/mana.js";
import { mountBelow } from "../core/riding.js";
import { known, choose, withSpells } from "../magic/staff.js";
import { life, round, stage } from "./lib/fight.js";
import { bag, fill } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
const now = (me, action, ...args) => system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: me.name, action, args }));
const say = (...x) => console.warn("[KAW] MESSUNG", ...x);
/** Waffe -> so lange (Ticks) hält man die Taste */
const HANDS = { "minecraft:bow": 24, star_bow: 24, throwing_knife: 1, javelin: 22, frost_spear: 22, storm_trident: 14, splash_potion_ember_skin: 1 };
const idOf = name => (name.includes(":") ? name : OWN + name);

/** Drückt, hält und lässt los; gibt zurück, was das Geschoss (und keins von vorhin) als Erstes traf: [Art, Entfernung]. `aim()` richtet vorher den Blick. */
async function fire(me, wait, name, ticks, aim = () => undefined) {
  bag(me).setItem(0, new ItemStack(idOf(name)));
  await wait(4);
  await aim();
  const hits = [], shots = new Set(), far = at => {
    const from = me.getHeadLocation();
    return round(Math.hypot(at.x - from.x, at.y - from.y, at.z - from.z));
  };
  const note = what => e => shots.has(e.projectile?.id) && hits.push([String(what(e)).replace(/^.*:/, ""), far(e.location)]);
  const listeners = [
    ["entitySpawn", ({ entity }) => entity.isValid && entity.getComponent("minecraft:projectile")?.owner?.id === me.id && shots.add(entity.id)],
    ["projectileHitEntity", note(e => e.getEntityHit()?.entity?.typeId)], ["projectileHitBlock", note(() => "Boden")],
  ].map(([event, fn]) => [event, world.afterEvents[event].subscribe(fn)]);
  now(me, "use", 0);
  await wait(ticks);
  now(me, "stopUse");
  for (let i = 0; i < 24 && !hits.length; i++) await wait(1);
  for (const [event, fn] of listeners) world.afterEvents[event].unsubscribe(fn);
  return hits[0] ?? [shots.size ? "fliegt noch" : "nichts geflogen", 0];
}

probe("Hand: vom Sattel herab", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  me.selectedSlotIndex = 0;
  bag(me).setItem(20, new ItemStack("minecraft:arrow", 64));
  const steeds = {
    Schlachtross() {
      const steed = dimension.spawnEntity(`${OWN}warhorse`, s.home, { initialRotation: 0 });
      steed.triggerEvent("kaw:saddle");
      steed.triggerEvent("kaw:free");
      return steed;
    },
    "Drache 4": () => giveDragon(me, "fire", 4), "Drache 5": () => giveDragon(me, "fire", 5),
  };
  for (const [name, make] of Object.entries(steeds)) {
    const steed = make(), own = [];
    await wait(8);
    steed.getComponent("minecraft:rideable").addRider(me);
    await wait(6);
    if (!ok(mountBelow(me)?.id === steed.id, `${name}: er sitzt`)) continue;
    const type = steed.typeId.slice(OWN.length);
    for (const pitch of [15, 40]) {
      /** Nach vorn über den Kopf des Reittiers hinab (ein Probenspieler neigt den Kopf nur mit `lookAt`) */
      const down = async () => {
        const head = me.getHeadLocation(), a = steed.getRotation().y * Math.PI / 180, b = pitch * Math.PI / 180;
        await act("lookAt", { x: head.x - Math.sin(a) * Math.cos(b) * 8, y: head.y - Math.sin(b) * 8, z: head.z + Math.cos(a) * Math.cos(b) * 8 });
      };
      for (const [weapon, ticks] of Object.entries(HANDS)) {
        const [hit, far] = await fire(me, wait, weapon, ticks, down);
        if (hit === type || hit === "nichts geflogen") own.push(`${weapon} ${pitch}° ${hit}`);
        say(name, `${pitch}°`, `(Blick ${round(me.getViewDirection().y)})`, weapon, "->", hit, far);
        for (const e of dimension.getEntities({ location: me.location, maxDistance: 60, families: ["projectile"] })) if (e.isValid) e.remove();
        await wait(8);
      }
    }
    ok(!own.length, `${name}: nichts trifft das eigene Reittier: ${own.join(", ") || "–"}`);
    steed.getComponent("minecraft:rideable").ejectRider(me);
    await wait(2);
    steed.remove();
    await s.reset();
    bag(me).setItem(20, new ItemStack("minecraft:arrow", 64));
  }
}, { seconds: 200 });

// Ein Trank fliegt langsam, ein Schlachtross nicht: In Java bekommt er den Schwung des Reiters mit. Ohne ihn (so war es) reitet man an seinem eigenen Trank vorbei
probe("Hand: Wurftrank im Galopp", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), found = {};
  me.selectedSlotIndex = 0;
  const plain = () => {
    const look = me.getViewDirection(), head = me.getHeadLocation(), tilt = Math.PI / 9 + Math.atan2(look.y, Math.hypot(look.x, look.z));
    const shot = dimension.spawnEntity(`${OWN}thrown_potion`, { x: head.x + look.x * 0.3, y: head.y + look.y * 0.3, z: head.z + look.z * 0.3 }), flight = shot.getComponent("minecraft:projectile");
    flight.owner = me;
    flight.shoot({ x: 0, y: Math.sin(tilt) * 0.5, z: Math.cos(tilt) * 0.5 });
  };
  for (const [name, cast] of Object.entries({ "mit Schwung": () => (now(me, "use", 0), now(me, "stopUse")), "ohne Schwung": plain })) {
    await s.reset();
    const steed = dimension.spawnEntity(`${OWN}warhorse`, { x: 0.5, y: at.y, z: -14 }, { initialRotation: 0 });
    steed.triggerEvent("kaw:saddle");
    steed.triggerEvent("kaw:free");
    await wait(4);
    steed.getComponent("minecraft:rideable").addRider(me);
    await wait(4);
    bag(me).setItem(0, new ItemStack(`${OWN}splash_potion_ember_skin`));
    me.setRotation({ x: 0, y: 0 });
    await act("walk", 0, 1, 1);
    await wait(12);
    let down;
    const speed = round(steed.getVelocity().z), subs = [["projectileHitBlock", () => "Boden"], ["projectileHitEntity", e => e.getEntityHit()?.entity?.typeId]].map(([event, what]) => [event, world.afterEvents[event].subscribe(e => {
      if (e.source?.id === me.id) down ??= [what(e), round(e.location.z - me.location.z)];
    })]);
    cast();
    for (let i = 0; i < 40 && !down; i++) await wait(1);
    for (const [event, fn] of subs) world.afterEvents[event].unsubscribe(fn);
    found[name] = down;
    say("im Galopp", name, "Tempo", speed, "traf", JSON.stringify(down));
    await act("stop");
    steed.getComponent("minecraft:rideable").ejectRiders();
    steed.remove();
  }
  ok(found["mit Schwung"]?.[0] === "Boden" && found["mit Schwung"][1] > 3, `der Trank landet vor dem Pferd: ${JSON.stringify(found)}`);
  await s.reset();
}, { seconds: 40 });

// Im Sattel kann niemand sich ducken (dann stiege er ab): Früher deckte dort keiner unserer Schilde. In Java hält man die rechte Maustaste, Minecrafts eigener geht in Bedrock beim Reiten von selbst hoch
probe("Hand: Schild im Sattel", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  me.removeEffect("resistance");
  const steed = dimension.spawnEntity(`${OWN}warhorse`, s.home, { initialRotation: 0 });
  steed.triggerEvent("kaw:saddle");
  steed.triggerEvent("kaw:free");
  await wait(4);
  steed.getComponent("minecraft:rideable").addRider(me);
  await wait(6);
  const ahead = await s.dummy(3.5, 0, "minecraft:husk"), behind = await s.dummy(-3.5, 0, "minecraft:husk");
  /** Ein Hieb von `from`, gemessen am Leben */
  const hurt = async from => {
    await wait(14);
    fill(me);
    const before = life(me);
    me.applyDamage(4, { cause: "entityAttack", damagingEntity: from });
    await wait(3);
    return round(before - life(me));
  };
  for (const name of ["steel_buckler", "dragon_shield", "tower_shield", "mirror_shield"]) {
    await s.hold(name);
    me.setRotation({ x: 0, y: 0 });
    const front = await hurt(ahead), back = await hurt(behind);
    ok(front === 0 && back > 0, `${name}: von vorn ${front}, von hinten ${back}`);
  }
  await s.hold("steel_sword");
  ok(await hurt(ahead) > 0, "ohne Schild trifft es ihn");
  steed.getComponent("minecraft:rideable").ejectRider(me);
  await s.reset();
}, { seconds: 60 });

probe("Hand: Ziel dicht vor der Nase", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  me.selectedSlotIndex = 0;
  bag(me).setItem(20, new ItemStack("minecraft:arrow", 64));
  const missed = [], tidy = () => {
    for (const e of dimension.getEntities({ location: me.location, maxDistance: 40, excludeTypes: ["minecraft:player"] })) if (e.isValid && e.hasComponent("minecraft:projectile")) e.remove();
  };
  // (Kühe, denn sie wehren sich nicht: Ein Husk stößt ihn zurück und tritt zur Seite, und ein Probenspieler zielt nicht nach wie ein Mensch)
  for (const near of [0.8, 1.6]) {
    for (const [weapon, ticks] of Object.entries(HANDS)) {
      if (weapon.startsWith("splash")) continue;
      tidy();
      const foe = await s.dummy(near), before = life(foe), [hit] = await fire(me, wait, weapon, ticks, () => s.face(foe));
      await wait(4);
      const lost = round(before - life(foe));
      say("dicht davor", near, weapon, "->", hit, "Schaden", lost);
      if (!(lost > 0)) missed.push(`${weapon} ${near}`);
      foe.remove();
      await wait(6);
    }
    // jeder Zauber einmal, kurz angetippt
    bag(me).setItem(0, withSpells({ aether_bolt: 1, fire: 1, ice: 1, lightning: 1, nature: 1, earth: 1, water: 1 }));
    for (const spell of Object.keys(known(bag(me).getItem(0)))) {
      tidy();
      const foe = await s.dummy(near);
      await s.face(foe);
      choose(me, spell);
      addMana(me, 1000);
      me.startItemCooldown("kaw_aetherit_staff", 0);
      await wait(2);
      const before = life(foe);
      now(me, "use", 0);
      await wait(3);
      now(me, "stopUse");
      await wait(24);
      const lost = round(before - life(foe));
      say("dicht davor", near, `Zauber ${spell}`, "Schaden", lost);
      if (!(lost > 0) && !["nature", "water"].includes(spell)) missed.push(`${spell} ${near}`);          // (Natur heilt, Wasser stößt fort)
      foe.remove();
      await wait(40);
    }
  }
  ok(!missed.length, `alles trifft auch aus nächster Nähe: ${missed.join(", ") || "–"}`);
  // Dem Gegner ins Gesicht geschaut: Seine Mitte liegt dann unter dem Kegel des Frosthauchs, und er traf ihn nicht
  const foe = await s.dummy(0.75, 0, "minecraft:husk");
  bag(me).setItem(0, withSpells({ ice: 1 }));
  choose(me, "ice");
  addMana(me, 1000);
  me.startItemCooldown("kaw_aetherit_staff", 0);
  await act("lookAt", { x: foe.location.x, y: foe.location.y + 1.75, z: foe.location.z });
  await wait(4);
  const before = life(foe);
  now(me, "use", 0);
  await wait(3);
  now(me, "stopUse");
  await wait(20);
  ok(before - life(foe) > 0, `Frosthauch ins Gesicht: ${round(before - life(foe))} Schaden, Blick ${round(me.getViewDirection().y)}`);
  await s.reset();
}, { seconds: 150 });
