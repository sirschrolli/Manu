// Der Kerker (Java: bounty/Jail): Am Pult des Kerkermeisters liefert man ab, wen man an der Kette führt – er kommt auf die nächste freie Pritsche – und
// schlägt das Kerkerbuch auf: Den Räuber dem Richter übergeben (das Kopfgeld sofort, und Ansehen), oder warten, bis seine Bande nach einem Tag ein Lösegeld
// bietet (mehr Geld, kein Ansehen; für einen gesuchten Hauptmann anderthalbmal so viel – dann verfällt das Kopfgeld samt Steckbrief).
import { BlockVolume } from "@minecraft/server";
import { pictured } from "../../core/board.js";
import { emit } from "../../core/bus.js";
import { alive } from "../../core/combat.js";
import { block } from "../../core/components.js";
import { gameTime } from "../../core/clock.js";
import { give, price as money } from "../../core/coins.js";
import { sound } from "../../core/fx.js";
import { all } from "../../core/kinds.js";
import { confirm, list } from "../../core/menu.js";
import { join, lines, t, tell } from "../../core/text.js";
import { giveReputation } from "../links.js";
import { BANDITS, CAPTAIN, JAILED, captiveOf, leave, ledBy, lockUp, nameOf } from "./captive.js";
import { CLOSED, gangOf, pay, setState } from "./gangs.js";
import { gangIdOf } from "./hideout.js";
import { everyFighter } from "../fighter.js";
import { wrap } from "../reich/beings.js";
import { LORD, bountyFor, handedOver, nameOf as lordName, ransomFor, ransomed } from "../reich/dynasty.js";
import { showLedger } from "./view.js";

const RANGE = 12, HEIGHT = 4, REACH = 16, OFFER = 24000, RANSOM = 7, BOUNTY = 4, CHIEF_RANSOM = 24, CHIEF_BOUNTY = 15;
const BUNK = "kingdomsatwar:prison_bunk", YAW = { south: 0, west: 90, north: 180, east: -90 };
const G = (key, ...args) => t(`gui.kingdomsatwar.jail.${key}`, ...args), J = (key, ...args) => t(`jail.kingdomsatwar.${key}`, ...args);
const same = (a, b) => a && b && a.x === b.x && a.y === b.y && a.z === b.z;

/** Auch ein besiegter Herrscher sitzt hier ein (reich/dynasty.js): Was ihn angeht, weiß er selbst. */
const royal = entity => (entity.typeId === LORD ? wrap(entity) : undefined), CHAINED = 4, BEHIND_BARS = 5;
const royals = (dimension, fate) => [...everyFighter()].filter(f => f.brain?.fate() === fate && f.entity.isValid && f.entity.dimension.id === dimension.id).map(f => f.entity);
const locked = entity => (royal(entity) ? royal(entity).fate() === BEHIND_BARS : captiveOf(entity)?.s === JAILED);
const heldSince = entity => royal(entity)?.jailedAt() ?? captiveOf(entity).at;
const calledOf = entity => (royal(entity) ? lordName(royal(entity)) : nameOf(entity));
/** Wer in diesem Kerker einsitzt, der Älteste zuerst. */
export const prisoners = (dimension, ledger) => [...BANDITS.flatMap(id => all(id)), ...royals(dimension, BEHIND_BARS)].filter(e => e.dimension.id === dimension.id && alive(e) && locked(e) && Math.abs(e.location.x - ledger.x) <= RANGE + 1 && Math.abs(e.location.z - ledger.z) <= RANGE + 1 && Math.abs(e.location.y - ledger.y) <= HEIGHT + 1)
  .sort((a, b) => heldSince(a) - heldSince(b));
/** Auf welcher Pritsche einer sitzt (ein Herrscher merkt es sich selbst: reich/lord.js). */
const bunkOf = entity => {
  const [x, y, z] = royal(entity)?._bunk ?? [];
  return x === undefined ? captiveOf(entity)?.bunk ?? {} : { x, y, z };
};
/** Die freien Pritschen, die nächste zuerst. */
export function freeBunks(dimension, ledger) {
  const from = { x: ledger.x - RANGE, y: ledger.y - HEIGHT, z: ledger.z - RANGE }, to = { x: ledger.x + RANGE, y: ledger.y + HEIGHT, z: ledger.z + RANGE }, held = prisoners(dimension, ledger).map(bunkOf);
  const found = [...dimension.getBlocks(new BlockVolume(from, to), { includeTypes: [BUNK] }, true).getBlockLocationIterator()].map(({ x, y, z }) => ({ x, y, z }));
  return found.filter(at => !held.some(bunk => same(bunk, at)) && !dimension.getEntities({ type: "kingdomsatwar:seat", location: { x: at.x + 0.5, y: at.y + 0.3, z: at.z + 0.5 }, maxDistance: 0.9 }).length)
    .sort((a, b) => Math.hypot(a.x - ledger.x, a.y - ledger.y, a.z - ledger.z) - Math.hypot(b.x - ledger.x, b.y - ledger.y, b.z - ledger.z));
}
/** Liefert alle ab, die der Spieler an der Kette führt. Gibt zurück, wie viele es waren. */
export function deliver(player, ledger) {
  const { dimension } = player, led = [...royals(dimension, CHAINED).filter(e => royal(e)._lead === player.id), ...ledBy(player)].filter(e => Math.hypot(e.location.x - player.location.x, e.location.z - player.location.z) < REACH);
  if (!led.length) return 0;
  const bunks = freeBunks(dimension, ledger);
  let n = 0;
  for (const entity of led) {
    const bunk = bunks[n];
    if (!bunk) {
      tell(player, "§c", J("full"));
      break;
    }
    const yaw = YAW[dimension.getBlock(bunk)?.permutation.getState("minecraft:cardinal_direction")] ?? 0;
    if (royal(entity)) {
      royal(entity).lockUp(ledger, bunk, yaw);
      emit("feat", { player, id: "kingdoms/royal_jail" });
    } else lockUp(entity, ledger, bunk, yaw);
    n++;
    tell(player, "§6", J("jailed", calledOf(entity)));
  }
  if (!n) return 0;
  sound(dimension, "close.iron_door", ledger, { volume: 1, pitch: 0.8 });
  sound(dimension, "block.chain.place", ledger, { volume: 1, pitch: 0.9 });
  emit("feat", { player, id: "kingdoms/jailer", amount: n });
  return n;
}

// ------------------------------------------------------------------------------------------------ Lösegeld und Kopfgeld
/** Die Bande, solange auf ihren Hauptmann noch ein Kopfgeld steht. */
const wanted = entity => {
  const gang = entity.typeId === CAPTAIN ? gangOf(gangIdOf(entity)) : undefined;
  return gang && gang.s !== CLOSED ? gang : undefined;
};
export const ransom = entity => (royal(entity) ? ransomFor(royal(entity).f.realm) : wanted(entity) ? Math.round(wanted(entity).reward * 1.5) : entity.typeId === CAPTAIN ? CHIEF_RANSOM : RANSOM);
export const bounty = entity => (royal(entity) ? bountyFor(royal(entity).f.realm) : wanted(entity) ? wanted(entity).reward + wanted(entity).loot : entity.typeId === CAPTAIN ? CHIEF_BOUNTY : BOUNTY);
export const offered = entity => gameTime() - heldSince(entity) >= OFFER;
/** Das Geld der Bande nehmen und ihn laufen lassen. */
export function acceptRansom(player, entity) {
  if (!entity.isValid || !locked(entity) || !offered(entity)) return false;
  if (royal(entity)) {
    sound(player.dimension, "open.iron_door", player.location, { volume: 1, pitch: 0.9 });
    return ransomed(player, royal(entity)), true;
  }
  const amount = ransom(entity), gang = wanted(entity);
  if (gang) setState(gang, CLOSED);
  give(player, amount, "ransom");
  tell(player, "§6", J("ransomed", nameOf(entity), money(amount)));
  sound(player.dimension, "open.iron_door", player.location, { volume: 1, pitch: 0.9 });
  leave(entity);
  return true;
}
/** Dem Richter übergeben. */
export function handOver(player, entity) {
  if (!entity.isValid || !locked(entity)) return false;
  if (royal(entity)) {
    sound(player.dimension, "block.chain.hit", player.location, { volume: 0.7, pitch: 1.5 });
    return handedOver(player, royal(entity)), true;
  }
  const gang = wanted(entity);
  if (gang) pay(player, gang);
  else {
    const amount = bounty(entity);
    give(player, amount, "bounty");
    giveReputation(player, entity.typeId === CAPTAIN ? 2 : 1, "bounty");
    tell(player, "§a", J("handed_over", nameOf(entity), money(amount)));
    sound(player.dimension, "block.chain.hit", player.location, { volume: 0.7, pitch: 1.5 });
  }
  leave(entity);
  return true;
}

// ------------------------------------------------------------------------------------------------ Das Kerkerbuch
const since = entity => {
  const days = Math.floor((gameTime() - heldSince(entity)) / 24000);
  return days < 1 ? G("today") : days === 1 ? G("day") : G("days", days);
};
const face = entity => (royal(entity) ? `textures/kaw/gui/wanted/herrscher_${royal(entity).look().id()}` : `textures/kaw/gui/wanted/${entity.typeId.slice(14)}_${entity.getProperty("kingdomsatwar:look") ?? 0}`);
export function openLedger(player, dimension, ledger) {
  if (pictured(player)) {
    const again = () => openLedger(player, dimension, ledger), held = prisoners(dimension, ledger);
    return showLedger(player, held.map(entity => ({ name: calledOf(entity), face: face(entity).split("/").at(-1), since: since(entity), chief: !!wanted(entity), ransom: offered(entity) ? ransom(entity) : undefined, bounty: bounty(entity),
      free: () => (acceptRansom(player, entity), again()), judge: () => (handOver(player, entity), again()) })), again);
  }
  const held = prisoners(dimension, ledger), rules = ["ransom", "hand_over", "captain"].flatMap(key => [join("§c", G(`rules.${key}.title`)), join("§7", G(`rules.${key}`), "§r")]);
  return list(player, {
    title: G("title"), body: lines(...(held.length ? [G("subtitle"), ""] : [join("§6", G("empty")), join("§7", G("empty.hint")), ""]), join("§6§l", G("rules")), ...rules),
    entries: held.map(entity => ({ text: calledOf(entity), info: join(entity.typeId === CAPTAIN && wanted(entity) ? join("§4", G("captain"), " §8· ") : "§8", since(entity)), icon: face(entity), run: () => openPrisoner(player, dimension, ledger, entity) })),
  });
}
function openPrisoner(player, dimension, ledger, entity) {
  if (!entity.isValid) return openLedger(player, dimension, ledger);
  const back = () => openLedger(player, dimension, ledger), chief = wanted(entity);
  return list(player, {
    title: calledOf(entity), body: lines(since(entity), "", join("§6", G("hand_over"), "§r: ", money(bounty(entity))), join("§7", G("hand_over.hint")), "", join("§6", G("ransom"), "§r: ", offered(entity) ? money(ransom(entity)) : join("§7", G("no_offer"))), join("§7", offered(entity) ? G("ransom.hint") : G("ransom.wait")), chief && join("§c", G("rules.captain"))),
    entries: [
      { text: G("hand_over"), info: money(bounty(entity)), icon: "textures/kaw/item/shackles", run: () => handOver(player, entity) },
      offered(entity) && { text: G("ransom"), info: money(ransom(entity)), icon: "textures/kaw/item/gold_coin", run: async () => {
        if (chief && !await confirm(player, { title: G("ransom"), body: G("rules.captain"), yes: G("ransom"), no: t("kaw.war.back") })) return openPrisoner(player, dimension, ledger, entity);
        return acceptRansom(player, entity);
      } },
      { text: t("kaw.war.back"), run: back },
    ],
  });
}
block("kingdomsatwar:jail_ledger", {
  onPlayerInteract({ player, block: b, dimension }) {
    if (!player) return;
    deliver(player, b.location);
    sound(dimension, "item.book.page_turn", b.location, { volume: 0.8 });
    openLedger(player, dimension, b.location);
  },
});
