// Verkleidung: Wer Waffenrock oder Umhang nach dem Banner eines Reichs trägt, den halten seine Wachen für einen der Ihren – bis sie misstrauisch werden: Je näher
// und je höher ihr Rang, desto genauer sehen sie hin; wer rennt, fällt auf. Wer zuschlägt, ist sofort enttarnt, und einen Tag lang kennt man ihn auch in
// diesen Farben. (In Java muss es das genaue Wappen sein. Einem Banner von Minecraft sieht Bedrock nicht an, was darauf ist: Hier zählt dessen Grundfarbe, und wer sich
// ein Wappen dazu ausgesucht hat, trägt besser das des Reichs. Was nur ein Farbstoff gefärbt hat, täuscht niemanden.)
import { emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { sound } from "../../core/fx.js";
import { playerBook } from "../../core/store.js";
import { actionbar, join, t } from "../../core/text.js";
import { DYES } from "../../craft/dyes.js";
import { crestNumber } from "../../craft/tailor.js";
import { placesOf, worn } from "../../hero/worn.js";
import { CREST, wearing } from "../../items/outfit.js";
import { shortName } from "./realms.js";

const SHADE = Object.fromEntries(Object.keys(DYES).map((name, i) => [name, i + 2]));
export const LIMIT = 12, NEAR = 6, THRONE = 5, BURNT = 24000;
const burns = playerBook("kaw:unmasked", () => ({}));
const suspicion = new Map(), told = new Map();

/** Trägt er die Farben dieses Reichs: ein Stück, das am Schneidertisch nach dessen Banner gefärbt ist (craft/tailor.js) – und noch so aussieht (im Kessel geht das Wappen
 *  verloren)? Steht ein Zeichen darauf, muss es das Wappen dieses Reichs sein. */
export function wears(player, realm) {
  const now = wearing(player), shade = SHADE[realm.dye];
  return ["tabard", "cloak"].some(kind => now[kind] === shade && placesOf(kind).some(place => {
    const own = worn(player)[place]?.own, crest = own?.[CREST];
    return !!own?.["kaw:arms"] && own["kaw:color"] === realm.dye && (!crest || crest === crestNumber(realm.design));
  }));
}
export const burnt = (player, realm, now = gameTime()) => (burns.of(player)[realm.id] ?? 0) > now;
export const fools = (player, realm) => wears(player, realm) && !burnt(player, realm);

/** Eine Wache hat ihn gerade für einen der Ihren gehalten. */
export function fooled(player, realm, now = gameTime()) {
  if (now - (told.get(player.id) ?? -6001) <= 6000) return;
  told.set(player.id, now);
  emit("feat", { player, id: "kingdoms/false_colors" });
  actionbar(player, "§6", t("message.kingdomsatwar.disguise.fooled", shortName(realm)));
}
const meter = n => join(n >= LIMIT * 0.75 ? "§c" : n >= LIMIT / 2 ? "§6" : "§e", "■".repeat(n), "§8", "□".repeat(Math.max(0, LIMIT - n)), "§r");
/** Schöpft gerade noch jemand Verdacht? */
export const suspected = player => suspicion.has(player.id);
/** Einmal je Sekunde: `eye` – wie genau die nächste Wache hinsieht (0: niemand in der Nähe). Wahr, wenn er jetzt enttarnt ist. */
export function watched(player, realm, eye) {
  const before = suspicion.get(player.id) ?? 0;
  if (!eye && !before) return false;
  const now = eye ? before + eye + (player.isSprinting ? 1 : 0) : before - 1;
  if (eye && now >= LIMIT) return true;
  if (now > 0) suspicion.set(player.id, now);
  else suspicion.delete(player.id);
  if (now > 0) actionbar(player, t("message.kingdomsatwar.disguise.suspicion", meter(now)));
  return false;
}
/** Enttarnt: einen Tag lang erkennt ihn das Reich auch in seinen Farben. */
export function unmask(player, realm, now = gameTime()) {
  const own = burns.of(player);
  for (const id of Object.keys(own)) if (own[id] <= now) delete own[id];
  own[realm.id] = now + BURNT;
  burns.touch(player);
  suspicion.delete(player.id);
  actionbar(player, "§c", t("message.kingdomsatwar.disguise.unmasked", shortName(realm)));
  sound(player.dimension, "event.raid.horn", player.location, { volume: 1.2, pitch: 1.1 });
}
