// Prüfstand für gerufene Bosse, so wie jemand sie ausprobiert: im Kreativmodus mit dem Ei gesetzt (oder, wer keins hat, wie das Spielleiter-Menü es tut), eine Weile
// angesehen, dann ins Überleben gewechselt. Mehrere zugleich, jeder auf seinem eigenen Platz weit weg von den anderen.
//
//   await callThem(t, ["kingdomsatwar:fire_dragon_boss", …], { watch: 600 });      prüft: erwacht sofort, bleibt, zeigt seine Leiste, greift im Überleben an
import { ItemStack, ItemTypes, system } from "@minecraft/server";
import { bossOf } from "../../boss/core/index.js";
import { stage, steel } from "./boss.js";

/** Mehr als neun Gebiete hält das Spiel mit Befehlen nicht zugleich geladen (eins gehört der Steinplatte der Proben). */
const SPOTS = [[600, 0], [900, 0], [1200, 0], [1500, 0], [600, 300], [900, 300], [1200, 300], [1500, 300]];
const short = id => id.replace("kingdomsatwar:", "");

export async function callThem({ ok, player, dimension, wait }, ids, { watch = 600, fight = 240 } = {}) {
  const spots = SPOTS.slice(0, Math.min(SPOTS.length, ids.length)), places = [], people = [];
  for (const [x, z] of spots) places.push(await stage(dimension, { x, z, size: 24 }));
  for (const { at } of places) people.push(await player({ at: { x: at.x - 12, y: at.y, z: at.z }, mode: "Creative" }));
  for (let i = 0; i < ids.length; i += places.length) {
    const rows = ids.slice(i, i + places.length).map((id, k) => ({ id, at: places[k].at, ...people[k], notes: [], last: "" }));
    const find = ({ id, at }) => dimension.getEntities({ type: id, location: at, maxDistance: 130 }).find(e => e.isValid);
    const start = system.currentTick, look = () => {
      for (const own of rows) {
        const e = find(own), boss = e && bossOf(e), now = !e ? "fort" : boss ? boss.state + (boss.barOn ? "" : " OHNE LEISTE") : "da";
        if (now !== own.last) own.notes.push(`${now}@${((system.currentTick - start) / 20).toFixed(0)}`), own.last = now;
        own.boss = boss;
        own.fought ||= boss?.fighting && boss.target?.id === own.me.id;
      }
    };
    for (const own of rows) {
      const { id, at, me, act } = own, egg = `${id}_spawn_egg`;
      me.setGameMode("Creative");
      me.teleport({ x: at.x - 3, y: at.y, z: at.z }, { dimension });
      if (ItemTypes.get(egg)) {
        me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack(egg));
        await act("useOnBlock", 0, { x: Math.floor(at.x), y: at.y - 1, z: Math.floor(at.z) }, "Up");
        await wait(2);
      }
      if (!find(own)) dimension.spawnEntity(id, { x: at.x, y: at.y, z: at.z });
      me.teleport({ x: at.x - 12, y: at.y, z: at.z }, { dimension });
    }
    await wait(10);
    look();
    for (const { id, boss } of rows) ok(boss?.called && boss.barOn && ["awakening", "fight"].includes(boss.state), `${short(id)}: erwacht nicht sofort (${boss ? `gerufen ${boss.called}, ${boss.state}, Leiste ${!!boss.barOn}` : "nicht da"})`);
    for (let n = 0; n < watch; n += 10) await wait(10), look();
    // immer noch nur Zuschauer im Kreativmodus: Er ist da, wach und unverletzt, seine Leiste steht
    for (const { id, boss, notes } of rows) ok(boss?.valid && boss.barOn && ["fight", "returning"].includes(boss.state) && boss.share > 0.99, `${short(id)}: blieb nicht (${notes.join(" ")})`);
    for (const own of rows) {
      own.me.setGameMode("Survival");
      own.body = steel(own.me);
      own.body.heal();
      own.fought = false;
      const p = own.boss?.valid ? own.boss.pos : own.at, near = Math.hypot(p.x - own.at.x, p.z - own.at.z) < 14 ? p : own.at;
      own.me.teleport({ x: near.x - 8, y: own.at.y, z: near.z }, { dimension });
    }
    for (let n = 0; n < fight; n += 5) await wait(5), look();
    for (const own of rows) {
      const hits = own.body.take().length;
      ok(own.fought, `${short(own.id)}: kämpft nicht, sobald jemand im Überleben dasteht (${own.notes.join(" ")})`);
      console.warn(`[KAW] GERUFEN ${short(own.id)}: ${own.notes.join(" ")}, ${hits} Treffer`);
      own.body.heal();
      for (const e of dimension.getEntities({ location: own.at, maxDistance: 140 })) {
        if (!e.isValid || e.typeId === "minecraft:player") continue;
        bossOf(e)?.leave();
        if (e.isValid) e.remove();
      }
    }
    await wait(10);
  }
  for (const place of places) place.clean();
}
