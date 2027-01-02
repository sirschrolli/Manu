// Wem ein Sieg zählt: Was kurz nach dem Hieb eines Spielers verbrennt oder stürzt, gilt als von ihm erlegt (in Java `getKillCredit`) – ein Ungeheuer auch für seine Art. Und wer Monster
// jagen soll, dem zählen auch Hoglin und Enderdrache: In Java sind sie Feinde wie alle anderen, das Merkmal „monster“ tragen sie in Bedrock nicht.
import { find } from "../progress/catalogue.js";
import { count, has } from "../progress/store.js";
import { matches } from "../story/quests.js";
import { world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { isDown } from "../story/downed.js";
import { probe } from "./lib/probe.js";

probe("erlegt", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  /** Wie viel dieses Ende eines Wesens dem Spieler einbringt: [für seine Art, Siege zusammen]. */
  const gains = async (id, { struck = true, later = 12, end = { cause: "fire" } } = {}) => {
    const tally = () => [count(me, `k ${id}`), count(me, "mob_kills")], before = tally(), beast = dimension.spawnEntity(id, { x: at.x + 2.5, y: at.y, z: at.z + 2.5 });
    beast.addEffect("slowness", 400, { amplifier: 250, showParticles: false });
    await wait(2);
    if (struck) beast.applyDamage(1, { cause: "entityAttack", damagingEntity: me });
    await wait(later);
    beast.applyDamage(1000, end);
    // (ein Zombie fällt erst und stirbt dann: seit 2.0, mobs/untote/body.js)
    for (let i = 0; i < 80 && beast.isValid && beast.getComponent("minecraft:health").currentValue > 0; i++) await wait(1);
    await wait(4);
    return tally().map((n, i) => n - before[i]);
  };
  equal(await gains("minecraft:husk"), [1, 1], "angeschlagen, dann verbrannt");
  equal(await gains("minecraft:husk", { end: { cause: "fall" } }), [1, 1], "angeschlagen, dann gestürzt");
  equal(await gains("minecraft:husk", { end: { cause: "entityAttack", damagingEntity: me } }), [1, 1], "selbst erschlagen: nur einmal gezählt");
  equal(await gains("minecraft:husk", { struck: false }), [0, 0], "nie berührt");
  equal(await gains("minecraft:husk", { later: 110 }), [0, 0], "vor mehr als fünf Sekunden angeschlagen");
  // Bis er liegt und vergeht, dauert es über zwei Sekunden: Es zählt, wann ihn der letzte Treffer traf
  equal(await gains("minecraft:husk", { later: 80 }), [1, 1], "vor vier Sekunden angeschlagen, dann verbrannt");
  equal(await gains("minecraft:cow"), [0, 1], "ein Tier: nur unter allen Siegen");
  const dummy = (typeId, world) => ({ typeId, dimension: { id: `minecraft:${world}` }, getComponent: () => undefined });
  equal([matches("nether", dummy("minecraft:hoglin", "nether")), matches("end", dummy("minecraft:ender_dragon", "the_end")), matches("nether", dummy("minecraft:strider", "nether")), matches("end", dummy("minecraft:hoglin", "nether"))],
    [true, true, false, false], "Jagd: Hoglin, Enderdrache, Schreiter, falsche Welt");

  // --- eine Mimik, die als Truhe dasteht, verrät sich nicht; wach kennt man sie
  const here = me.location, seen = id => has(me, find(`bestiary/seen_${id}`)), mimic = dimension.spawnEntity("kingdomsatwar:mimic", { x: here.x, y: here.y, z: here.z + 7 });
  mimic.addEffect("slowness", 600, { amplifier: 250, showParticles: false });
  me.teleport(here, { facingLocation: mimic.location });
  await wait(60);
  const chest = seen("mimic");
  mimic.triggerEvent("kaw:be_awake");
  await wait(60);
  equal([chest, seen("mimic")], [false, true], "Mimik als Truhe, dann wach: gesehen?");
  mimic.remove();
  // --- wer einen umbringt, den kennt man, auch ungesehen
  me.teleport(here, { rotation: { x: 0, y: 0 } });
  const lurker = dimension.spawnEntity("minecraft:vindicator", { x: here.x, y: here.y, z: here.z - 5 });
  lurker.addEffect("slowness", 600, { amplifier: 250, showParticles: false });
  await wait(40);
  const before = seen("vindicator");
  const hit = me.applyDamage(1000, { cause: "entityAttack", damagingEntity: lurker });
  await wait(10);
  if (!seen("vindicator")) console.warn(`[KAW] MESS erlegt: getroffen ${hit}, lebt ${alive(me)}, Leben ${me.getComponent("minecraft:health")?.currentValue}, am Boden ${isDown(me)}, ${me.getGameMode()}, Schläger da ${lurker.isValid}, Leute ${world.getAllPlayers().map(p => p.name)}`);
  equal([before, seen("vindicator")], [false, true], "hinter dem Rücken, dann von ihm umgebracht: gesehen?");
  lurker.remove();
  await act("respawn");
}, { seconds: 60 });
