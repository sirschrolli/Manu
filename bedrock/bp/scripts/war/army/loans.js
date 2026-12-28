// Truppen verleihen: Wer einen Freund in der Nähe hat, kann ihm Soldaten unterstellen, die ihm gerade folgen. Sie hören dann auf dessen Befehle, bleiben
// aber Männer ihres Herrn: Sie zählen für dessen Heer, geben ihr Rüstzeug keinem anderen, und kehren heim, wenn er sie zurückruft oder die beiden keine
// Freunde (keine Gruppe) mehr sind. In der Stammrolle steht dann `lent: { o: der eigentliche Herr }`.
import { ask, emit, on } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { form, list } from "../../core/menu.js";
import { actionbar, t, tell } from "../../core/text.js";
import { every } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { reside } from "../scene.js";
import { bodyOfMan, order, salute, troops } from "./men.js";
import { extras } from "./orders.js";
import { roster, save } from "./roster.js";
import { FOLLOW, HOLD, TYPE_IDS, typeName } from "./types.js";
import { memberEntry } from "../../story/group.js";
import { partings, soldierExtras } from "./windows.js";

const RANGE = 48, HOME = 96;
const friends = (player, other) => !!ask("friends", { player, other }, false);
/** Freunde, die nah genug stehen. */
export const near = player => everyone().filter(p => p.id !== player.id && p.dimension.id === player.dimension.id && dist(p.location, player.location) <= RANGE && friends(player, p));
export const lendable = player => troops(player.id, player.dimension, player.location, RANGE).filter(f => f.me.m === FOLLOW && !f.me.lent && !f.me.lv);

function serve(f, me, lord) {
  me.o = lord;
  if (!f) return;
  f.side = { lord };
  f.target = undefined;
  reside(f.id);
}
export function lend(lender, borrower, men) {
  if (!men.length) return void actionbar(lender, "§c", t("group.kingdomsatwar.refused.no_troops"));
  for (const f of men) {
    f.me.lent = { o: lender.id };
    serve(f, f.me, borrower.id);
    order(f, FOLLOW);
    salute(f);
  }
  save();
  emit("feat", { player: lender, id: "settlement/lent_troops" });
  tell(borrower, "§6", t("group.kingdomsatwar.troops.received", lender.name, men.length));
  tell(lender, "§6", t("group.kingdomsatwar.troops.lent", men.length, borrower.name));
  return men.length;
}
/** Einer kehrt zu seinem Herrn zurück: Ist der in der Nähe, folgt er ihm, sonst wartet er, wo er steht. */
function release(me) {
  const { o: owner } = me.lent, f = bodyOfMan(me), lord = everyone().find(p => p.id === owner);
  delete me.lent;
  serve(f, me, owner);
  if (f) order(f, lord && lord.dimension.id === f.entity.dimension.id && dist(lord.location, f.entity.location) < HOME ? FOLLOW : HOLD);
  else if (!lord) me.m = HOLD;
  save();
}
const loans = () => Object.values(roster()).filter(me => me.lent);
export function recall(lender, borrower) {
  const men = loans().filter(me => me.lent.o === lender.id && (!borrower || me.o === borrower));
  if (!men.length) return void actionbar(lender, "§c", t(`group.kingdomsatwar.refused.${borrower ? "none_lent" : "no_troops"}`));
  const by = new Set(men.map(me => me.o));
  men.forEach(release);
  for (const p of everyone()) if (by.has(p.id)) tell(p, "§7", t("group.kingdomsatwar.troops.gone", lender.name, men.length));
  tell(lender, "§6", t("group.kingdomsatwar.troops.recalled", men.length));
  return men.length;
}
/** Sind beide da und keine Freunde mehr, ist die Leihe vorbei. */
function settle() {
  const here = new Map(everyone().map(p => [p.id, p]));
  for (const me of loans()) {
    const lender = here.get(me.lent.o), borrower = here.get(me.o);
    if (lender && borrower && !friends(lender, borrower)) release(me);
  }
}
on("group_changed", settle);
every(600, settle, "Leihtruppen");

/** Wie viele von welcher Art? Ein Formular mit Reglern. */
async function openLend(player, friend) {
  const men = lendable(player), kinds = TYPE_IDS.filter(type => men.some(f => f.me.t === type)), count = type => men.filter(f => f.me.t === type).length;
  if (!men.length) return void actionbar(player, "§c", t("group.kingdomsatwar.refused.no_troops"));
  const values = await form(player, { title: t("kaw.war.lend.to", friend.name), fields: kinds.map(type => ({ type: "slider", label: typeName(type), min: 0, max: count(type), step: 1, value: count(type) })) });
  if (!values || !friend.isValid) return undefined;
  const picked = kinds.flatMap((type, i) => lendable(player).filter(f => f.me.t === type).sort((a, b) => dist(a.entity.location, player.location) - dist(b.entity.location, player.location)).slice(0, values[i]));
  return lend(player, friend, picked);
}
const mine = player => loans().filter(me => me.lent.o === player.id);
extras.push({
  text: t("kaw.war.lend"), icon: "textures/items/lead", show: player => near(player).length > 0 || mine(player).length > 0,
  run: player => list(player, {
    title: t("kaw.war.lend"), body: t("kaw.war.lend.body"),
    entries: [
      ...near(player).map(friend => ({ text: t("kaw.war.lend.to", friend.name), icon: "textures/items/lead", run: () => openLend(player, friend) })),
      mine(player).length && { text: t("kaw.war.lend.back", mine(player).length), icon: "textures/items/goat_horn", run: () => recall(player) },
    ],
  }),
});
soldierExtras.push((player, f) => f.me.lent && { text: t("kaw.war.lend.return"), icon: "textures/items/leather_boots", run: () => release(f.me) });
// Wer einen Geliehenen entlässt, schickt ihn zu seinem Herrn zurück
partings.push((player, f) => !!f.me.lent && (release(f.me), true));
// Im Gruppenfenster, auf der Seite des Freundes, wie in Java: verleihen, was mir folgt – und zurückrufen, was er von mir hat
memberEntry((player, friend) => ({
  text: t("gui.kingdomsatwar.group.lend"), info: t(`gui.kingdomsatwar.group.${lendable(player).length ? "troops" : "no_troops"}`), icon: "textures/items/lead",
  run: () => (!lendable(player).length || near(player).some(other => other.id === friend.id) ? openLend(player, friend) : void actionbar(player, "§c", t("group.kingdomsatwar.refused.too_far", friend.name))),
}));
memberEntry((player, friend) => {
  const men = mine(player).filter(me => me.o === friend.id).length;
  return men ? { text: t("gui.kingdomsatwar.group.recall", men), info: t("kaw.war.lend.back", men), icon: "textures/items/goat_horn", run: () => recall(player, friend.id) } : undefined;
});
