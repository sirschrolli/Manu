// Die sechs Erzmagier auf dem Prüfstand: jeder Zauber, alle Phasen, ihre Eigenheiten, Tod und Beute.
import { system } from "@minecraft/server";
import { imagesOf } from "../boss/mages/images.js";
import { trial } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const QUIET = ["blink", "images", "shield", "renew"];
const mage = (t, element, x, z, more) => trial(t, `kingdomsatwar:${element}_mage`, { x, z, size: 26, maybe: QUIET, linger: 45, ...more, after: ({ loot }) => t.ok(loot.length >= 3, `${element}: Beute ${loot.join(", ")}`) });
/** Der Spieler tritt dicht vor ihn (er weicht sonst aus). */
const close = ({ boss, me }) => {
  if (boss.attack) boss.endAttack();                       // (er steht still: Mitten in einem Zauber blinzelte er fort)
  boss.idle = 1e6;
  me.teleport({ x: boss.pos.x + 1.9, y: 120, z: boss.pos.z }, { facingLocation: boss.center });
};

probe("magier_1", async t => {
  const { ok, wait } = t;
  await Promise.all([
    mage(t, "fire", 300, 0, {
      spots: { missiles: 9, spell: 9, phoenix_flight: 9, flame_pillars: 8, ultimate: 8 },
      // der erste Tod ist nicht der letzte
      async before({ boss, me }) {
        boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
        await wait(4);
        ok(boss.scene && boss.fighting, `Ignatius verbrennt nicht (${boss.state})`);
        boss.entity.applyDamage(50, { cause: "entityAttack", damagingEntity: me });
        await wait(52);
        ok(!boss.scene && Math.abs(boss.share - 0.3) < 0.03, `Ignatius steht nicht aus der Asche auf (${boss.share})`);
      },
    }),
    mage(t, "ice", 460, 0, {
      spots: { missiles: 9, spell: 5, frost_lances: 9, crystal_prison: 8, ultimate: 8 }, bare: boss => Object.assign(boss.data, { ward: 0, regrow: 1e6 }),
      // Panzer und Kokon
      async before({ boss, me }) {
        boss.data.regrow = 1;
        await wait(3);
        const life = boss.health.currentValue;
        ok(boss.data.ward > 20, `Isoldes Frostpanzer wächst nicht nach (${boss.data.ward})`);
        boss.entity.applyDamage(12, { cause: "entityAttack", damagingEntity: me });
        await wait(3);
        ok(boss.health.currentValue >= life && boss.data.ward < 40, `der Frostpanzer fängt nichts ab (${life} -> ${boss.health.currentValue}, ${boss.data.ward})`);
        Object.assign(boss.data, { ward: 0, regrow: 1e6 });
        boss.health.setCurrentValue(boss.health.effectiveMax * 0.2);
        await wait(4);
        ok(boss.scene, "Isolde hüllt sich nicht ein");
        for (let i = 0; i < 6 && boss.scene; i++) {
          boss.entity.applyDamage(20, { cause: "entityAttack", damagingEntity: me });
          await wait(12);
        }
        ok(!boss.scene && boss.dazed > 0, `der Kokon zerbricht nicht (${boss.scene?.left}, ${boss.dazed})`);
      },
    }),
    mage(t, "lightning", 620, 0, {
      spots: { missiles: 9, spell: 9, ball_lightning: 9, arc_beam: 9, ultimate: 8, surge: 4 },
      async before({ boss, me, act, body }) {
        await wait(20);
        close({ boss, me });
        await wait(3);
        body.take();
        boss.data.shocked = undefined;
        body.heal();                                         // (geschwächt richtet eine bloße Faust wie in Java nichts aus)
        await act("attack", boss.entity.id);
        await wait(6);
        ok(body.take().length, "Fulgor schlägt nicht zurück");
      },
    }),
  ]);
}, { seconds: 170 });

probe("magier_2", async t => {
  const { ok, wait } = t;
  await Promise.all([
    mage(t, "nature", 300, 100, {
      maybe: [...QUIET, "spell"], bare: boss => (boss.dismiss(), (boss.jobs = [])), spots: { missiles: 9, spell: 6, thorn_vines: 9, poison_bloom: 6, ultimate: 8 },
      async before({ boss, me, act, body }) {
        // (die Dornen sind klein: Traf ihn eben noch etwas Stärkeres, etwa ihr Gift, gehen sie in seinem Trefferfenster unter – dann sticht der nächste Hieb)
        let stung = 0;
        for (let i = 0; i < 3 && !stung; i++) {
          await wait(20);
          close({ boss, me });
          await wait(3);
          body.take();
          body.heal();                                       // (geschwächt richtet eine bloße Faust wie in Java nichts aus)
          await act("attack", boss.entity.id);
          await wait(6);
          stung = body.take().length;
        }
        ok(stung, "Sylvanas Haut sticht nicht");
      },
    }),
    mage(t, "earth", 460, 100, {
      spots: { missiles: 9, spell: 4, stone_spikes: 9, stone_fist: 8, ultimate: 7 },
      // wer aus der Ferne schießt, den packt die Erde
      async before({ boss, me, body }) {
        boss.idle = 1e6;
        const l = boss.pos;
        me.teleport({ x: l.x + 12, y: 120, z: l.z });
        await wait(10);
        body.take();
        const arrow = me.dimension.spawnEntity("minecraft:arrow", { x: l.x + 3, y: l.y + 1.5, z: l.z + 3 });
        boss.entity.applyDamage(6, { damagingProjectile: arrow, damagingEntity: me });
        if (arrow.isValid) arrow.remove();
        await wait(30);
        ok(body.take().length, "Gorvans Erdwacht greift nicht zu");
      },
    }),
    mage(t, "water", 620, 100, {
      spots: { missiles: 9, spell: 4.5, tidal_wave: 8, bubble_prison: 8, ultimate: 8 },
      async before({ boss, me, act, body }) {
        boss.idle = 1e6;
        await wait(20);
        close({ boss, me });
        await wait(3);
        Object.assign(boss.data, { waved: -999, pushes: 2, pushedAt: boss.age });
        body.take();
        body.heal();                                         // (geschwächt richtet eine bloße Faust wie in Java nichts aus)
        await act("attack", boss.entity.id);
        await wait(6);
        ok(body.take().length, "Marenas Gegenwelle bleibt aus");
      },
    }),
  ]);
}, { seconds: 170 });

probe("magier_kunst", async t => {
  const { ok, equal, wait } = t;
  // Spiegelbilder, Schild, Heilritual und zurückgeworfene Geschosse – so, wie ein Spieler ihnen begegnet
  const { boss, me, act, body, place, said } = await trial(t, "kingdomsatwar:ice_mage", { x: 300, z: 200, size: 26, only: [], phases: false });
  Object.assign(boss.data, { ward: 0, regrow: 1e6 });
  boss.phase = 2;
  boss.idle = 1e6;
  ok(boss.force("images", me), "Spiegelbilder lassen sich nicht rufen");
  await wait(20);
  equal(imagesOf(boss), 2, "zwei Spiegelbilder");
  const image = me.dimension.getEntities({ type: "kingdomsatwar:mage_image", location: boss.pos, maxDistance: 40 })[0];
  equal(image?.getProperty("kingdomsatwar:look"), 1, "es sieht aus wie Isolde");
  const l = image.location;
  me.teleport({ x: l.x + 1.6, y: 120, z: l.z }, { facingLocation: { ...l, y: l.y + 1.2 } });
  await wait(4);
  await act("attack", image.id);
  await wait(3);
  equal(imagesOf(boss), 1, "ein Schlag lässt eines zerplatzen");
  body.take();
  for (let i = 0; i < 30 && !body.take().length; i++) await wait(5);
  // Schild: vier Schläge
  boss.endAttack();
  boss.force("shield", me);
  await wait(12);
  ok(boss.shielded, "kein Schild");
  const life = boss.health.currentValue, seen = [];
  // (am 27.12. zählten hier einmal nur zwei von vier, in neunzig Wiederholungen nie: Beim nächsten Mal sagt die Zeile, was jeder Schlag bewirkte)
  for (let i = 0; i < 4; i++) {
    const told = boss.entity.applyDamage(5 + i, { cause: "entityAttack", damagingEntity: me });
    seen.push(`${told ? "" : "abgelehnt, "}${boss.attack?.name ?? "ruhig"}, noch ${boss.shieldLeft}`);
    await wait(11);
  }
  ok(!boss.shielded && boss.health.currentValue >= life, `der Schild zerbricht nicht nach vier Schlägen (${boss.shieldLeft}, ${boss.health.currentValue}; ${seen.join(" | ")})`);
  // Heilritual: heilt – und zerbricht, wenn man ihm genug schadet
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.5);
  boss.phase = 2;
  await wait(2);
  if (boss.attack) boss.endAttack();
  boss.force("renew", me);
  await wait(30);
  ok(boss.share > 0.53, `das Ritual heilt nicht (${boss.share})`);
  boss.entity.applyDamage(60, { cause: "entityAttack", damagingEntity: me });
  await wait(4);
  ok(boss.dazed > 0 && !boss.attack, `das Ritual zerbricht nicht (${boss.dazed}, ${boss.attack?.name}, ${boss.data.renewHurt})`);
  // ein Schlag im rechten Augenblick wirft das Geschoss zurück
  await wait(60);
  boss.idle = 1e6;
  boss.place({ x: 300.5, y: 120.55, z: 200.5 }, -90);
  me.teleport({ x: 310.5, y: 120, z: 200.5 }, { facingLocation: boss.center });
  await wait(5);
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.5);
  const before = boss.health.currentValue;
  boss.force("missiles", me);
  for (let i = 0; i < 70; i++) {
    const [missile] = me.dimension.getEntities({ type: "kingdomsatwar:magic_missile", location: me.getHeadLocation(), maxDistance: 3.4 });
    if (missile) {
      me.teleport(me.location, { facingLocation: missile.location });
      await act("attack");
    }
    await wait(1);
  }
  ok(boss.health.currentValue < before, `kein Geschoss kam zurück (${before} -> ${boss.health.currentValue})`);
  // er fällt, und der Sieger stirbt, ehe die Beute da ist: gewonnen ist gewonnen
  if (boss.attack) boss.endAttack();
  boss.idle = 1e6;
  body.heal();
  await wait(5);
  boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  await wait(20);
  equal(boss.state, "dying", "der letzte Treffer");
  const at = boss.pos;
  me.kill();
  for (let i = 0; i < 30 && boss.valid; i++) await wait(5);
  ok(said("boss_defeated")[0]?.players.some(p => p.id === me.id), "wer beim Sterben des Magiers fällt, zählt nicht als Sieger");
  equal(said("enemy_killed").length, 1, "sein Sieg zählt");
  ok(me.dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 12 }).length > 1, "seine Beute liegt nicht da");
  await act("respawn");
  await system.waitTicks(5);
  place.clean();
}, { seconds: 60 });
