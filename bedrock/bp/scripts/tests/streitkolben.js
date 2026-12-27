// Der Sprung mit dem Streitkolben: Stärke und Schwäche zählen darin wie in Java (drei Punkte je Stufe mehr, vier weniger), nicht mal 1,3 auf den ganzen Schmetterschlag.
import { ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";

let target, log = [];
world.beforeEvents.entityHurt.subscribe(event => {
  if (event.hurtEntity.id === target) log.push([event.damage, event.damageSource.cause]);
});
const late = [];
world.afterEvents.entityHurt.subscribe(event => {
  if (event.hurtEntity.id === target) late.push(event.damage);
});

probe("Streitkolben", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 1.6, y: at.y, z: at.z + 0.5 } }), hand = me.getComponent("minecraft:equippable");
  me.addEffect("resistance", 20000, { amplifier: 4, showParticles: false });
  /** Fällt aus dieser Höhe und schlägt unten zu: { roh, bleibt (nach unseren Regeln), Ursache, Höhe } */
  const smash = async (height, level) => {
    for (const id of ["strength", "weakness"]) me.removeEffect(id);
    hand.setEquipment("Mainhand", new ItemStack("minecraft:mace"));
    if (level > 0) me.addEffect("strength", 2000, { amplifier: level - 1, showParticles: false });
    if (level < 0) me.addEffect("weakness", 2000, { amplifier: -level - 1, showParticles: false });
    const foe = dimension.spawnEntity("minecraft:ravager", { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    foe.addEffect("slowness", 2000, { amplifier: 200, showParticles: false });
    foe.addEffect("health_boost", 2000, { amplifier: 200, showParticles: false });
    await wait(4);
    foe.getComponent("minecraft:health").resetToMaxValue();
    target = foe.id;
    log = [];
    late.length = 0;
    const life = foe.getComponent("minecraft:health"), before = life.currentValue, top = at.y + height + 2;
    me.teleport({ x: at.x + 1.7, y: top, z: at.z + 0.5 }, { facingLocation: foe.location });
    for (let i = 0; i < 80 && me.location.y > at.y + 3.6; i++) await wait(1);
    const from = top - me.location.y;
    await act("attack", foe.id);
    await wait(3);
    const lost = before - (foe.isValid ? life.currentValue : 0);
    target = undefined;
    if (foe.isValid) foe.remove();
    await wait(12);
    return { roh: log[0]?.[0], weg: lost, wie: log[0]?.[1], tief: Math.round(from * 10) / 10 };
  };
  const rows = [];
  for (const height of [6, 14]) for (const level of [0, 1, 2, 5, 10, -1, -2]) rows.push({ height, level, ...(await smash(height, level)) });
  for (const row of rows) console.warn(`[KAW] KOLBEN Höhe ${row.height}, Stärke ${row.level}: ${JSON.stringify(row)}`);
  for (const height of [6, 14]) {
    const plain = rows.find(r => r.height === height && !r.level);
    ok(plain.weg > 10, `aus ${height} Blöcken nur ${plain.weg} Schaden (${plain.wie})`);
    for (const row of rows.filter(r => r.height === height && r.level)) {
      const java = plain.weg + 1.5 * (row.level > 0 ? 3 : 4) * row.level;      // (der Sprung trifft anderthalbfach, auch in Java; einen Tick früher oder später gefallen: bis zu drei Punkte)
      ok(Math.abs(row.weg - java) <= 3.5, `Höhe ${height}, Stärke ${row.level}: ${row.weg.toFixed(1)} statt etwa ${java.toFixed(1)}`);
    }
  }
}, { seconds: 120 });
