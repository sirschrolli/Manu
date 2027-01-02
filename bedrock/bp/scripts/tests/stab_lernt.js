// Der Zauberstab lernt nur noch im Kampf und beim Heilen (Java: Fix11GameTests.staffLearns): fünf je Treffer auf einen Mob, zwanzig für seinen Tod, auch in den Flammen danach, fünf je
// Geheiltem; nichts fürs Zaubern ins Leere, für eigene Tiere, andere Spieler und Heilen ohne Wunde. Ein Stab von früher fängt von vorn an und behält seine Zauber. Dazu der Blutmondsplitter.
import { ItemStack } from "@minecraft/server";
import { hurt } from "../core/combat.js";
import { setMana } from "../core/mana.js";
import { watchTexts } from "../core/text.js";
import { odds } from "../events/bloodmoon.js";
import { holdingSince } from "../gear/use.js";
import { choose, known, LEARNS, restOf, staffXp, withSpells } from "../magic/staff.js";
import { stage } from "./lib/fight.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
/** Ein Stab, wie ihn eine Welt vor 1.0.13 kennt. */
function former(id, xp, spells, spell) {
  const stack = new ItemStack(OWN + id);
  if (xp) stack.setDynamicProperty("kaw:xp", xp);
  stack.setDynamicProperty("kaw:spells", spells);
  stack.setDynamicProperty("kaw:spell", spell);
  return stack;
}

probe("stab_lernt", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), staff = () => s.bag.getItem(0), said = [];
  await s.reset();
  equal([LEARNS, odds.shard], [{ hit: 5, kill: 20, heal: 5 }, 0.015], "Zahlen wie in Java");

  // Alte Stäbe: Sie fangen von vorn an, wo immer sie im Gepäck liegen; die Zauber bleiben, und wer schon aufgestiegen war, erfährt es
  watchTexts((who, kind, text) => who.id === me.id && said.push(JSON.stringify(text)));
  const renewed = () => said.filter(text => text.includes("staff.kingdomsatwar.renewed")).length;
  s.bag.setItem(0, former("aetherit_staff_aetherlord_fire", 100000, "aether_bolt:1 fire:2 ice:3", "fire"));
  s.bag.setItem(12, former("aetherit_staff_ice", 999, "aether_bolt:1 ice:1", "ice"));
  await wait(12);
  const seen = slot => {
    const stack = s.bag.getItem(slot);
    return [stack.typeId.slice(OWN.length), staffXp(stack), known(stack), stack.getDynamicProperty("kaw:xp") ?? "fort"];
  };
  equal(seen(0), ["aetherit_staff_fire", 0, { aether_bolt: 1, fire: 2, ice: 3 }, "fort"], "ein Aetherfürst von früher");
  equal(seen(12), ["aetherit_staff_ice", 0, { aether_bolt: 1, ice: 1 }, "fort"], "ein Lehrling von früher");
  equal(renewed(), 1, "Meldungen zum Zurücksetzen");
  ok(JSON.stringify(staff().getRawLore()).includes("tooltip.kingdomsatwar.staff.learns"), "am Stab steht nicht, woran er lernt");
  await wait(30);
  equal([renewed(), staffXp(staff())], [1, 0], "danach bleibt es dabei");
  s.bag.clearAll();

  // Treffer und Tod
  s.bag.setItem(0, withSpells({ fire: 1, nature: 1, lightning: 1 }, 0));
  await wait(4);
  let xp = 0;
  const gains = async (more, text) => {
    await wait(4);
    xp += more;
    equal(staffXp(staff()), xp, text);
    xp = staffXp(staff());
  };
  const first = await s.dummy(5, 0, "minecraft:husk");
  hurt(first, 1, me, "magic");
  await gains(5, "ein Treffer");
  await wait(12);
  hurt(first, 100000, me, "magic");
  await gains(25, "ein Treffer, an dem er stirbt");
  for (const cause of ["fireTick", "fall", "freezing"]) {
    const second = await s.dummy(5, 1, "minecraft:cow");
    hurt(second, 1, me, "magic");
    await wait(12);
    second.applyDamage(100000, { cause });
    await gains(25, `getroffen, danach gestorben: ${cause}`);
  }
  const late = await s.dummy(5, 2, "minecraft:cow");
  hurt(late, 1, me, "magic");
  await wait(110);
  late.applyDamage(100000, { cause: "fireTick" });
  await gains(5, "erst nach mehr als fünf Sekunden gestorben");
  const alone = await s.dummy(5, 0, "minecraft:cow"), killer = await s.dummy(8, 3, "minecraft:cow");
  alone.applyDamage(100000, { cause: "fireTick" });
  await gains(0, "ohne den Stab gestorben");
  const stolen = await s.dummy(5, 0, "minecraft:cow");
  hurt(stolen, 1, me, "magic");
  await wait(12);
  stolen.applyDamage(100000, { cause: "entityAttack", damagingEntity: killer });
  await gains(25, "ein anderer hat ihn erschlagen: Seit 1.1.2 zählt es trotzdem");
  const swapped = await s.dummy(5, 0, "minecraft:cow");
  hurt(swapped, 1, me, "magic");
  await wait(12);
  hurt(swapped, 100000, me, "entityExplosion");
  await gains(5, "am Ende selbst mit etwas anderem erschlagen");

  // Der Schlag mit dem Stab zählt auch, eine andere Waffe nicht; mit dem Schwert in der Hand lernt kein Stab
  await s.face(killer);
  await act("attack", killer.id);
  await gains(5, "ein Schlag mit dem Stab");
  hurt(killer, 1, me, "entityExplosion");
  await wait(12);
  s.bag.setItem(1, new ItemStack("minecraft:iron_sword"));
  me.selectedSlotIndex = 1;
  await wait(4);
  hurt(killer, 1, me, "magic");
  await wait(4);
  me.selectedSlotIndex = 0;
  await gains(0, "Sprengstoff, und Magie mit dem Schwert in der Hand");

  // Eigene Tiere und andere Spieler: nichts
  const wolf = await s.dummy(4, -2, "minecraft:wolf");
  wolf.getComponent("minecraft:tameable").tame(me);
  await wait(4);
  hurt(wolf, 1, me, "magic");
  const { me: friend } = await player({ at: { x: at.x - 4.5, y: at.y, z: at.z + 4.5 } });
  hurt(friend, 1, me, "magic");
  await gains(0, "der eigene Wolf und ein Freund");

  // Zauber: ins Leere nichts, der Blitz für jeden, den er trifft
  await wait(12);
  const cast = async (name, target) => {
    choose(me, name);
    setMana(me, 100);
    for (let i = 0; i < 200 && restOf(me, name) > 0; i++) await wait(1);
    await s.face(target);
    await act("use", 0);
    await act("stopUse");
    await wait(4);
  };
  await cast("aether_bolt", { x: at.x + 0.5, y: at.y + 12, z: at.z + 6 });
  await gains(0, "ein Zauber ins Leere");
  killer.teleport(s.spot(9));
  const beside = await s.dummy(9, 1.5, "minecraft:cow");
  await cast("lightning", killer);
  await gains(10, "der Blitz trifft zwei");
  killer.remove();
  beside.remove();

  // Wer gerade ausholt, lernt trotzdem – und der Zauber bricht davon nicht ab
  choose(me, "aether_bolt");
  setMana(me, 100);
  for (let i = 0; i < 200 && restOf(me, "aether_bolt") > 0; i++) await wait(1);      // (der Bolzen von eben ruht noch: So lange lässt sich nicht ausholen)
  await wait(4);
  const other = await s.dummy(6, -3, "minecraft:cow");
  // (der Blitz von eben ruht noch lange, der Bolzen nicht: Dann muss auch das Spiel den Stab wieder freigeben)
  equal([restOf(me, "aether_bolt"), restOf(me, "lightning") > 0, me.getItemCooldown("kaw_aetherit_staff")], [0, true, 0], "Ruhezeiten nach dem Wechsel: Bolzen, Blitz, am Stab");
  await act("use", 0);
  await wait(6);
  ok(holdingSince(me) !== undefined, "er holt gar nicht aus");
  hurt(other, 1, me, "magic");
  await wait(8);
  ok(holdingSince(me) !== undefined, "die Erfahrung bricht das Aufladen ab");
  equal(staffXp(staff()), xp, "noch steht sie nicht am Stab");
  await act("stopUse");
  await wait(12);
  await gains(5, "danach schon");
  other.remove();

  // Heilen: nur, wenn es hilft
  const health = who => who.getComponent("minecraft:health");
  health(me).resetToMaxValue();
  health(wolf).resetToMaxValue();
  health(friend).resetToMaxValue();
  wolf.teleport(s.spot(2, 1));
  await cast("nature", s.spot(4));
  await gains(0, "Heilen ohne Wunde");
  health(me).setCurrentValue(8);
  health(wolf).setCurrentValue(4);
  me.removeEffect("regeneration");
  await cast("nature", s.spot(4));
  await gains(10, "zwei geheilt: er selbst und sein Wolf");
  watchTexts();
}, { seconds: 120 });
