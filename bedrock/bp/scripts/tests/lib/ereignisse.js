// Helfer für die Proben der Ereignisse: Uhr stellen, mithören, Wesen antippen.
import { BlockVolume, world } from "@minecraft/server";
import { on } from "../../core/bus.js";
import { DAY, day } from "../../events/clock.js";
import { festivalOf, isFeastDay } from "../../events/festival.js";
import { checkNow } from "../../events/frame.js";
import { spoken } from "../../events/words.js";

export const life = entity => entity.getComponent("minecraft:health");
/** Stellt die Uhr auf diese Stunde des heutigen Tages. */
export const clock = async (t, wait) => {
  world.setAbsoluteTime(Math.floor(world.getAbsoluteTime() / DAY) * DAY + t);
  await wait(3);
};
/** Stellt die Uhr und lässt die Ereignisse gleich nachsehen; `ticks`: so lange geht es danach weiter (22: jeder Zeitgeber war einmal dran). */
export const jump = async (d, t, wait, ticks = 3) => {
  world.setAbsoluteTime(d * DAY + t);
  await wait(1);
  checkNow();
  await wait(ticks);
};
/** Stellt die Uhr zurück, wie sie war. */
export const rewind = async (before, wait) => {
  world.setAbsoluteTime(before);
  await wait(1);
  checkNow();
  await wait(2);
};
/** Der nächste Tag nach heute, an dem die Dörfer dieses Fest feiern. */
export const feast = id => {
  let d = day() + 1;
  while (!isFeastDay(d) || festivalOf(d).id !== id) d++;
  return d;
};
export const listen = (...names) => {
  const heard = [];
  for (const name of names) on(name, data => heard.push(name === "feat" ? `${data.id}${data.step ? `/${data.step}` : ""}` : `${name}:${data.phase}${data.resumed ? ":resumed" : ""}`));
  return heard;
};
/** Ein Wesen, das auch bleibt (selten verschwindet ein eben erschienenes Monster im nächsten Tick wieder). */
export const fresh = async (dimension, id, at, wait) => {
  for (let i = 0; i < 4; i++) {
    const entity = dimension.spawnEntity(id, at);
    entity.addEffect("slowness", 600, { amplifier: 10, showParticles: false });
    await wait(7);
    if (entity.isValid) return entity;
    console.warn(`[KAW] ${id} ist gleich wieder fort`);
  }
  throw new Error(`${id} bleibt nicht`);
};
/** Er schaut das Wesen an und tippt es an (ohne hinzusehen, trifft ein simulierter Spieler es nicht). */
export const tap = async (act, entity) => {
  await act("lookAtEntity", entity.id);
  await act("interactEntity", entity.id);
};
/** Was in der Truhe eines Lagers liegt: [Blatt führt von Lager, Seiten, unterschrieben, Titel, dazu noch Beute] */
export function chestOf(dimension, camp) {
  const box = new BlockVolume({ x: camp.x - 10, y: camp.y, z: camp.z - 10 }, { x: camp.x + 10, y: camp.y + 1, z: camp.z + 10 });
  const [chest] = [...dimension.getBlocks(box, { includeTypes: ["minecraft:chest"] }, true).getBlockLocationIterator()], inside = dimension.getBlock(chest)?.getComponent("minecraft:inventory")?.container;
  const paper = inside?.getItem(13), pages = inside?.getItem(11), text = pages?.getComponent("minecraft:book");
  return [paper?.getDynamicProperty("kaw:leg"), text?.pageCount, text?.isSigned, pages?.nameTag, 27 - (inside?.emptySlotsCount ?? 27) > (paper ? 2 : 1)];
}
export const chestWanted = (n, me) => [n < 4 ? n : undefined, n < 4 ? 2 : 3, true, `§r§f${spoken(`book.kingdomsatwar.expedition.${n}.title`, me)}`, true];
