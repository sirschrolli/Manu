// Gegenprobe zu magic/staff.js: „nur noch leveln, wenn man Mobs angreift“. Belagerungsgeräte haben in Bedrock Leben, in Java sind sie keine Mobs. Der Besitzer schlägt mit dem Stab auf sein
// eigenes Gerät (das darf er, um es abzubauen) – der Schlag trifft, der Stab lernt nichts. Eine Kuh daneben zeigt, dass derselbe Schlag sonst zählt.
import { ally, isPlayer } from "../gear/lib.js";
import { staffXp, withSpells } from "../magic/staff.js";
import { engineOf, setOwner } from "../war/siege/engine.js";
import { life, stage } from "./lib/fight.js";
import { probe } from "./lib/probe.js";

/** So fragte der Stab vorher. */
const former = (player, entity) => !isPlayer(entity) && entity.typeId !== "minecraft:armor_stand" && entity.hasComponent("minecraft:health") && !ally(player, entity);

probe("Prüfer: der Stab und das eigene Belagerungsgerät", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), staff = () => s.bag.getItem(0);
  await s.reset();
  s.bag.clearAll();
  s.bag.setItem(0, withSpells({}, 0));
  await wait(12);
  const strike = async target => {
    const before = [life(target), staffXp(staff())];
    await s.face(target);
    await act("attack", target.id);
    await wait(14);
    return [before[0] - life(target), staffXp(staff()) - before[1]];
  };
  for (const type of ["ballista", "catapult", "battering_ram"]) {
    const engine = dimension.spawnEntity(`kingdomsatwar:${type}`, s.spot(2.2));
    await wait(4);
    const own = engineOf(engine);
    if (!ok(own, `${type}: kein Gerät`)) continue;
    setOwner(own, me.id);
    const [hurt, gained] = await strike(engine);
    console.warn(`[KAW] MESSUNG Stab: ${type}: der Schlag kostet es ${hurt.toFixed(1)} Leben, dem Stab bringt er ${gained}; vorher galt es als Mob: ${former(me, engine)}`);
    ok(hurt > 0, `${type}: Der Schlag trifft nicht, die Probe sagt nichts`);
    equal([former(me, engine), gained], [true, 0], `${type}: früher ein Mob, jetzt nicht mehr`);
    engine.remove();
    await wait(4);
  }
  const cow = await s.dummy(2), [hurt, gained] = await strike(cow);
  equal([hurt > 0, gained], [true, 5], "derselbe Schlag auf eine Kuh");
  await s.reset();
}, { seconds: 60 });
