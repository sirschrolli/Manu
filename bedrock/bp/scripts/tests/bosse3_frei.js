// Freie Kämpfe: Jeder Boss wählt selbst, läuft, gerät in Zorn – ohne Prüfschalter. Er soll mehrere Künste zeigen, treffen und auf seinem Platz bleiben.
import { summonBoss } from "../boss/core/index.js";
import { probe } from "./lib/probe.js";
import { stage, steel } from "./lib/boss.js";

async function fight({ ok, player, dimension, wait }, name, x, seconds = 26) {
  const place = await stage(dimension, { x, y: 230, z: 1200, size: 32 }), { at } = place;
  const { me } = await player({ at: { x: at.x + 6, y: 230, z: at.z } }), body = steel(me);
  body.heal();
  const boss = summonBoss(`kingdomsatwar:${name}`, dimension, at, { home: at, awaken: true });
  for (let i = 0; i < 40 && !boss.fighting; i++) await wait(5);
  const used = new Map();
  let last, out = 0, idle = 0, wounds = 0;
  for (let i = 0; i < seconds * 10 && boss.valid; i++) {
    await wait(2);
    if (!boss.valid) break;
    if (boss.attack && boss.attack !== last) used.set(boss.attack.name, (used.get(boss.attack.name) ?? 0) + 1);
    last = boss.attack;
    idle = boss.attack || boss.transition > 0 ? 0 : idle + 1;
    out = Math.max(out, Math.hypot(boss.pos.x - at.x, boss.pos.z - at.z));
    if (i % 10 === 9) body.heal(), wounds += body.take().length;
    // der Spieler weicht aus, mal nah, mal fern
    if (i % 30 === 29 || me.location.y < 225) {
      const a = Math.random() * Math.PI * 2, r = [3, 6, 10, 14][Math.floor(Math.random() * 4)];
      me.teleport({ x: at.x + Math.cos(a) * r, y: 230, z: at.z + Math.sin(a) * r }, { facingLocation: boss.center });
    }
    // auf halbem Weg in den nächsten Akt
    if (i === seconds * 5) boss.health.setCurrentValue(boss.health.effectiveMax * ((boss.def.phases?.[0] ?? 0.5) - 0.03));
  }
  const hits = boss.data.hits ?? 0;
  console.warn(`[KAW] ${name}: ${[...used].map(([n, k]) => `${n}×${k}`).join(" ")} | ${hits} Treffer, ${wounds} Wunden, Akt ${boss.phase}, bis ${out.toFixed(0)} Blöcke vom Platz`);
  ok(boss.valid, `${name}: verschwunden`);
  ok(used.size >= 3 && hits + wounds > 0, `${name}: kämpft nicht (${used.size} Künste, ${hits} Treffer)`);
  ok(boss.phase === 2, `${name}: der zweite Akt beginnt nicht`);
  ok(idle < 80, `${name}: steht nur noch da`);
  // (der Sturmlauf des Minotauren trägt ihn einen Augenblick lang weiter hinaus; er kehrt danach um)
  const wide = used.has("charge") ? 36 : 31, home = boss.valid ? Math.hypot(boss.pos.x - at.x, boss.pos.z - at.z) : 0;
  ok(out < wide && home < 34 && Math.abs(boss.pos.y - at.y) < 12, `${name}: hat seinen Platz verlassen (${out.toFixed(1)}, Höhe ${(boss.pos.y - at.y).toFixed(1)})`);
  if (boss.valid) boss.leave();
  await wait(4);
  place.clean();
}
const NAMES = ["gorrak", "chain_lord", "ghost_captain", "thorn_queen", "chorus_warden", "void_keeper", "shadow_archivist", "brood_mother", "crypt_king", "rune_warden", "troll_father", "minotaur", "necromancer", "cyclops",
  "sand_pharaoh", "jackal_warden", "spider_queen", "spider_knight", "fungal_colossus", "mycelium_mother", "brass_sentinel", "clockmaker",
  "stone_keeper", "sea_witch", "soul_shepherd", "star_weaver", "hour_warden", "robber_knight", "dungeon_master"];
for (let i = 0; i < NAMES.length; i += 5) {
  probe(`bosse3_frei_${i / 5 + 1}`, t => Promise.all(NAMES.slice(i, i + 5).map(async (name, k) => {
    await t.wait(k * 12);
    return fight(t, name, 400 + k * 130);
  })), { seconds: 90 });
}
