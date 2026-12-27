// Wer reitet, wenn ihn ein Hort in seine Kampfwelt zieht (Nachprüfung vom 27.12.2026): Er muss dort auch ankommen – vom Pferd wie vom fliegenden Drachen –, und danach daheim nicht vom Himmel
// stürzen: Er kommt dort wieder an, wo er vorher flog, und sein Drache ist längst gelandet.
import { world } from "@minecraft/server";
import { endArena, fightOf, inArena, startArena, summonBoss } from "../boss/core/index.js";
import { giveDragon } from "../companions/admin.js";
import { bond } from "../companions/bond.js";
import { stateOf } from "../companions/dragon/data.js";
import { mountUp, passengers, ridingOn } from "../companions/ride.js";
import { alive, health } from "../core/combat.js";
import { probe } from "./lib/probe.js";

const say = (...x) => console.warn("[KAW] Reiter:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v))));
const n = v => Math.round(v * 10) / 10;
const where = entity => `${entity.dimension.id.split(":")[1]} ${Object.values(entity.location).map(n)}`;

for (const [name, high] of [["zu Fuß", 0], ["zu Pferd", 0], ["auf dem fliegenden Drachen", 14]]) {
  probe(`Gefährten: ${name} in die Kampfwelt gezogen`, async ({ ok, equal, player, dimension, at, wait }) => {
    if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return console.warn("[KAW] PROBE Reiter übersprungen: Die Bühnen fehlen im Paket");
    const { me } = await player(), hurts = [], way = [], rides = name !== "zu Fuß";
    const heed = world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage, damageSource }) => void (hurtEntity.id === me.id && hurts.push([damageSource.cause, n(damage)])));
    const mount = high ? giveDragon(me, "fire", 5) : dimension.spawnEntity("minecraft:horse", { x: 0.5, y: at.y, z: 0.5 }, { initialPersistence: true });
    try {
      await wait(6);
      if (!high) {
        mount.triggerEvent("minecraft:ageable_grow_up");
        mount.getComponent("minecraft:tamemount")?.tameToPlayer(false, me);
        bond(mount, me);
      }
      mount.teleport({ x: 0.5, y: at.y + high, z: 0.5 });
      await wait(2);
      if (rides) mountUp(mount, me);
      await wait(10);
      const above = me.location.y - at.y;
      if (!ok(!rides || ridingOn(me)?.id === mount.id && (!high || above > 8), `er sitzt nicht oben (${ridingOn(me)?.typeId}, ${n(above)} hoch, ${high ? stateOf(mount).lage : ""})`)) return;
      const fight = await startArena({ world: "arcane_sphere", stage: "fire", dimension, focus: at, lair: { probe: name }, players: [me], boss: (d, c) => summonBoss("kingdomsatwar:fire_dragon_boss", d, c, { home: c, awaken: true }) });
      for (let i = 0; i < 30; i++) {
        const now = `${where(me)}${ridingOn(me) ? ` auf ${ridingOn(me).typeId.split(":")[1]}` : ""}${fightOf(me) ? "" : " kein Kampf"}${fight && inArena(me, fight) ? "" : " nicht auf der Bühne"}`;
        if (way.at(-1)?.slice(1).join() !== now) way.push([i, now]);
        await wait(1);
      }
      say(name, "Mitte der Bühne", fight?.center, "Weg", way.slice(0, 12), "das Tier", mount.isValid ? [where(mount), passengers(mount).length] : "fort");
      if (!ok(fight && inArena(me, fight) && fightOf(me), `der Kampf ist gleich wieder vorbei, er steht hier: ${where(me)}`)) return void (fight && await endArena(fight, false));
      health(me).resetToMaxValue();
      hurts.length = 0;
      await endArena(fight, false);
      for (let i = 0; i < 200 && me.dimension.id !== dimension.id; i++) await wait(1);
      const from = me.location.y - at.y;
      for (let i = 0; i < 500 && alive(me) && !(me.isOnGround && me.location.y < at.y + 3); i++) await wait(1);
      await wait(15);
      say(name, "war", n(above), "hoch, daheim angekommen in", n(from), "Schaden", hurts, "Leben", n(health(me).currentValue), "das Tier", mount.isValid && [mount.isOnGround, n(mount.location.y - at.y)]);
      equal([alive(me), hurts.filter(([cause]) => cause === "fall")], [true, []], "nach dem Kampf stürzt er dort ab, wo er vorher flog (lebt, Stürze)");
      ok(mount.isValid && mount.dimension.id === dimension.id, "sein Tier ist nicht am Hort geblieben");
    } finally {
      world.afterEvents.entityHurt.unsubscribe(heed);
      if (mount.isValid) mount.remove();
    }
  }, { seconds: 60 });
}
