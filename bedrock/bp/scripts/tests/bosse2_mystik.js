// MissMystik auf dem Prüfstand; danach ein freier Kampf, die vier Farben ihrer Karte, das Spiegelkabinett und das Finale hinter einer Mauer.
import { probe } from "./lib/probe.js";
import { trial } from "./lib/boss.js";
import { brawl, field } from "./lib/welten.js";
import { propsOf } from "../boss/welten/props.js";

probe("mystik", async t => {
  await trial(t, "kingdomsatwar:miss_mystik", { x: 400, spots: { cards: 8, doves: 8, vanish: 6, mirrors: 8, hat: 5, swords: 6, spotlight: 7, card_trick: 6, finale: 8 }, maybe: ["mirrors"],
    prepare: (boss, me, name) => name === "card_trick" && (boss.data.suit = 1), after: () => t.wait(5) });
}, { seconds: 150 });

probe("mystik_frei", async t => {
  const { ok, wait } = t;
  const { boss, me, act, body, place, at } = await field(t, "kingdomsatwar:miss_mystik", { x: 700 });
  await brawl(t, boss, me, act, body, { seconds: 25 });
  const calm = () => {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury.hold(1e6);
    boss.jobs = [];
    propsOf(boss).forEach(p => p.remove());
    me.teleport({ x: at.x + 6, y: at.y, z: at.z });
    body.heal();
    body.take();
  };
  const run = async (name, ticks) => {
    calm();
    await wait(3);
    boss.force(name, me);
    await wait(ticks);
  };
  // vier Farben
  boss.phase = 1;
  for (const [suit, name] of ["Herz", "Pik", "Karo", "Kreuz"].entries()) {
    boss.data.suit = suit;
    boss.health.setCurrentValue(boss.health.effectiveMax * 0.8);
    const before = boss.health.currentValue;
    calm();
    await wait(3);
    boss.force("card_trick", me);
    await wait(20);
    ok(propsOf(boss, "karte").length === 1, `${name}: keine Riesenkarte`);
    await wait(18);
    const cursed = me.getEffect("slowness") !== undefined;
    await wait(34);
    const wounds = body.take();
    ok(suit === 0 ? boss.health.currentValue > before + 10 : suit === 3 ? cursed : wounds.length > 0, `Karte ${name} wirkt nicht (${wounds}, ${before} -> ${boss.health.currentValue}, ${cursed})`);
    ok(!propsOf(boss, "karte").length, `${name}: die Riesenkarte bleibt`);
  }
  boss.data.suit = undefined;
  // Spiegelkabinett: Bilder kreisen und werfen Karten; ein Schlag zerbricht eines, ein Treffer an ihr alle
  await run("mirrors", 45);
  boss.setMode("air");
  const images = propsOf(boss, "bild");
  ok(images.length === 3, `Spiegelbilder: ${images.length}`);
  boss.data.hits = 0;
  for (let i = 0; i < 90 && !boss.data.hits; i++) await wait(2);
  ok(boss.data.hits > 0, "die Spiegelbilder treffen nicht mit ihren Karten");
  if (images[0]?.valid) {
    // (die Bilder kreisen: Ein Hieb kann vorbeigehen)
    for (let i = 0; i < 4 && images[0].valid; i++) {
      me.teleport({ x: images[0].at.x + 1.6, y: images[0].at.y - 0.4, z: images[0].at.z }, { facingLocation: { ...images[0].at, y: images[0].at.y + 1.4 } });
      await act("attack", images[0].entity.id);
      await wait(3 + i * 4);
    }
    ok(!images[0].valid && images[1].valid, `ein geschlagenes Spiegelbild zerspringt nicht (${images.map(p => p.valid)})`);
  }
  boss.entity.applyDamage(5, { cause: "entityAttack", damagingEntity: me });
  await wait(4);
  ok(!propsOf(boss, "bild").length, "entlarvt zerspringen nicht alle Bilder");
  // verschwunden trifft sie nichts
  await run("vanish", 15);
  const life = boss.health.currentValue;
  boss.entity.applyDamage(20, { cause: "entityAttack", damagingEntity: me });
  await wait(2);
  ok(boss.data.hidden && boss.health.currentValue === life, "verschwunden ist sie zu treffen");
  await wait(40);
  ok(!boss.data.hidden && boss.entity.getProperty("kingdomsatwar:off") === 0, "sie bleibt verschwunden");
  // Hut-Trick: Er kommt zurück auf ihren Kopf
  await run("hat", 20);
  ok(boss.entity.getProperty("kingdomsatwar:off") === 2 && propsOf(boss, "hut").length === 1, "der Hut fliegt nicht");
  await wait(95);
  ok(boss.entity.getProperty("kingdomsatwar:off") === 0 && !propsOf(boss, "hut").length, "der Hut kommt nicht zurück");
  // Finale hinter einer Mauer
  for (let y = 0; y < 5; y++) t.dimension.runCommand(`fill ${Math.floor(at.x) + 8} ${at.y + y} ${Math.floor(at.z) - 5} ${Math.floor(at.x) + 8} ${at.y + y} ${Math.floor(at.z) + 5} stone`);
  calm();
  boss.place({ x: at.x, y: at.y + 4, z: at.z });
  me.teleport({ x: at.x + 9.6, y: at.y, z: at.z });
  boss.force("finale", me);
  await wait(108);
  me.teleport({ x: at.x + 9.6, y: at.y, z: at.z });
  await wait(1);
  body.take();
  await wait(12);
  const wounds = body.take();
  ok(boss.data.blasted && !wounds.some(v => v > 7), `die Mauer schützt nicht vor dem Finale (${boss.data.blasted}, ${wounds})`);
  for (let y = 0; y < 5; y++) t.dimension.runCommand(`fill ${Math.floor(at.x) + 8} ${at.y + y} ${Math.floor(at.z) - 5} ${Math.floor(at.x) + 8} ${at.y + y} ${Math.floor(at.z) + 5} air`);
  boss.leave();
  await wait(3);
  place.clean();
}, { seconds: 150 });
