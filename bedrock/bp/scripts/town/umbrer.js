// Die Umbrer, das Volk der Schattenwelt: groß, still, silberne Augen. Jeder hat einen Beruf und tauscht – nicht gegen Münzen, sondern gegen
// Mondsilber; jede Ware reicht für ein paar Tausche, dann muss er sie auffüllen. Vor den Schattenwesen weicht er zurück, und wer einen von ihnen
// angreift, bekommt es mit den Wächtern zu tun. Die Wächter tauschen nicht, sie grüßen nur.
import { system } from "@minecraft/server";
import { ART, board, pictured } from "../core/board.js";
import { look, lookKeys } from "../core/body.js";
import { on } from "../core/bus.js";
import { COINS, count, hand, take } from "../core/coins.js";
import { culprit } from "../core/combat.js";
import { particle, sound } from "../core/fx.js";
import { iconOf, nameOf } from "../core/icons.js";
import { kind } from "../core/kinds.js";
import { list } from "../core/menu.js";
import { bodyOf, everyBody, face, go, mind, nudge, rethink, stroll } from "../core/mind.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { goods, label, offersOf, picture, present, refuse } from "../core/trade.js";
import { pick } from "../core/vec.js";
import { WALK, standNear } from "../core/walk.js";
import { talk } from "../craft/talk.js";
import { OFFERS } from "../data/boards.js";
import { nudge as provoke } from "../core/nudge.js";
import { chat, freeFromWall, hold, serve, serving, welcome } from "./people.js";
import { A, P, now } from "./state.js";
import { busy } from "./traders.js";

const UMBRER = "kingdomsatwar:umbrer", GUARD = "kingdomsatwar:umbrer_guard", KIN = [UMBRER, GUARD];
const JOBS = ["moonsmith", "herbalist", "crystal_cutter", "seer", "farmer"], SHADES = ["shade_stalker", "night_wing", "crystal_crawler", "shadow_archivist"];
const RESTOCK = 7200, RANGE = 8, GREETINGS = 5, HELP = 24;
const creative = player => player.getGameMode() === "Creative";
const voice = (entity, word) => sound(entity.dimension, `entity.umbrer.${word}`, entity.location, { volume: 0.7, pitch: 0.94 + Math.random() * 0.1 });

// ------------------------------------------------------------------------------------------------ Wer er ist
const read = entity => JSON.parse(entity.getDynamicProperty("kaw:folk") ?? "null");
function setup(entity, { job = pick(JOBS), home, radius = 12 } = {}) {
  const own = { v: 1, job, center: A(home ?? entity.location), radius: Math.min(24, radius), seed: Math.floor(Math.random() * 1000) };
  entity.setDynamicProperty("kaw:folk", JSON.stringify(own));
  look(entity, job);
  return own;
}
on("person_placed", ({ entity, details = {} }) => {
  if (entity.typeId !== UMBRER) return;
  setup(entity, { job: JOBS.includes(details.job) ? details.job : undefined, home: details.home && { ...details.home, y: details.home.y + 1 }, radius: details.radius });
  rethink(entity);
});
const jobOf = body => body.folk.job;

mind(UMBRER, {
  adopt: entity => ({ folk: read(entity) ?? setup(entity, { job: lookKeys(entity)[0] === "moonsmith" ? undefined : lookKeys(entity)[0] }), held: null, resting: 0, peer: 0 }),
  decide(body) {
    freeFromWall(body);
    watch(body);
    if (body.fear > system.currentTick) return ["fliehen", flee];
    if (serving(body)) return ["bedienen", serve];
    return ["umhergehen", live];
  },
});
/** Schattenwesen in der Nähe? Dann weg. */
function watch(body) {
  if (system.currentTick < body.peer) return;
  body.peer = system.currentTick + 40;
  const { entity } = body, near = entity.dimension.getEntities({ location: entity.location, maxDistance: 10 }).find(e => SHADES.some(name => e.typeId.endsWith(name)));
  if (near) body.foe = near, body.fear = system.currentTick + 60;
}
function* flee(body) {
  const { entity, foe } = body, p = entity.location, q = foe?.isValid ? foe.location : p, a = Math.atan2(p.z - q.z, p.x - q.x);
  const goal = standNear(entity.dimension, { x: p.x + Math.cos(a) * 9, y: p.y, z: p.z + Math.sin(a) * 9 }, { to: 3, up: 3, down: 4 });
  if (goal) yield* go(body, goal, { speed: WALK * 1.4, reach: 1.2, jump: false, patience: 120 });
  yield 20;
}
/** Er geht seiner Wege: ein paar Schritte, ein Blick auf seine Ware, ein stilles Gespräch mit dem Nachbarn. */
function* live(body) {
  const { entity, folk } = body, center = P(folk.center);
  hold(body, undefined);
  if (Math.random() < 0.3) yield* chat(body, () => everyBody(UMBRER), 200);
  else yield* stroll(body, center, folk.radius, { pauses: [120, 320], ok: at => Math.hypot(at.x - entity.location.x, at.z - entity.location.z) < 16 });
}

// ------------------------------------------------------------------------------------------------ Tauschen
/** Wie oft jedes Angebot noch zu haben ist; nach einer Weile füllt er seine Waren auf. */
function stockOf(entity, offers) {
  let own = JSON.parse(entity.getDynamicProperty("kaw:barter") ?? "null");
  if (!own || now() >= own.until || now() < own.until - 2 * RESTOCK) {
    if (own?.used.some(Boolean)) particle(entity.dimension, "end_rod", { ...entity.location, y: entity.location.y + 1.8 }, { count: 6, spread: 0.3, speed: 0.01 });
    own = { used: offers.map(() => 0), until: now() + RESTOCK };
    entity.setDynamicProperty("kaw:barter", JSON.stringify(own));
  }
  return own;
}
/** Seine Angebote: { cost: [[Kennung, Anzahl], …], get, uses } */
export const offersFor = body => offersOf(`umbrer/${jobOf(body)}`, body.folk.seed).map(({ give, pay, get, earn }) => ({ cost: [give, pay].filter(Boolean), get, uses: earn }));

/** Tauscht das i-te Angebot: „done“ oder warum nicht (Schlüssel). */
export function barter(player, body, i) {
  const { entity } = body, offers = offersFor(body), found = offers[i], own = stockOf(entity, offers);
  if (!found || Math.hypot(player.location.x - entity.location.x, player.location.z - entity.location.z) > RANGE) return "message.kingdomsatwar.trade.too_far";
  if ((own.used[i] ?? 0) >= found.uses) return "kaw.town.trade.sold_out";
  if (!creative(player) && found.cost.some(([id, n]) => count(player, id) < n)) return "message.kingdomsatwar.trade.missing_items";
  const ware = goods(found.get);
  if (!ware) return "message.kingdomsatwar.trade.nothing";
  if (!creative(player)) for (const [id, n] of found.cost) take(player, id, n);
  for (let left = found.get[1]; left > 0; left -= ware.maxAmount) {
    const stack = ware.clone();
    stack.amount = Math.min(left, ware.maxAmount);
    hand(player, stack);
  }
  own.used[i] = (own.used[i] ?? 0) + 1;
  entity.setDynamicProperty("kaw:barter", JSON.stringify(own));
  player.addExperience(3 + Math.floor(Math.random() * 4));
  voice(entity, "yes");
  sound(player.dimension, "minecraft:block.chain.hit", player.location, { volume: 0.5, pitch: 1.7 });
  return "done";
}

/** Mit Maus oder Controller dasselbe Handelsfenster wie bei allen Händlern (core/trade.js, tools/kaw/boards.py `trade`), nur dass hier Ware gegen Ware geht. Gibt zurück, ob es weitergeht. */
function counter(player, body, offers, own, state) {
  const { entity } = body, pages = Math.max(1, Math.ceil(offers.length / OFFERS)), at = Math.min(state.at, pages - 1), slots = {};
  const go = more => () => Object.assign(state, { at, note: undefined, ...more }), named = ([id, n]) => join(`${n}× `, nameOf(id));
  offers.slice(at * OFFERS, (at + 1) * OFFERS).forEach(({ cost, get, uses }, i) => {
    const gone = (own.used[at * OFFERS + i] ?? 0) >= uses, poor = !creative(player) && cost.some(([id, n]) => count(player, id) < n), red = gone ? "§8" : poor ? "§4" : "";
    Object.assign(slots, {
      [`gibt${i}`]: { text: join(red, ...cost.flatMap((one, j) => (j ? [" + ", named(one)] : [named(one)]))), icon: iconOf(cost[0][0]) }, [`nimmt${i}`]: { text: join(gone ? "§8" : "", get[1] > 1 ? `${get[1]}× ` : "", label(get)), icon: picture(get) },
      [`tausch${i}`]: {
        text: lines(join("§6", label(get)), ...cost.map(one => join("§7", named(one), !creative(player) && count(player, one[0]) < one[1] ? "§c" : "", " – ", t("kaw.trade.have", count(player, one[0])))), gone && join("§c", t("kaw.town.trade.sold_out"))),
        run: gone ? undefined : () => {
          const result = barter(player, body, at * OFFERS + i);
          if (result !== "done") voice(entity, "no"), refuse(entity);
          return go({ note: result === "done" ? undefined : { good: false, text: t(result) } })();
        },
      },
    });
  });
  return board(player, "handel", {
    title: t(`entity.kingdomsatwar.umbrer.${jobOf(body)}`), quick: ["davor", "danach", ...offers.map((_, i) => `tausch${i}`).slice(0, OFFERS)], slots: {
      kopfbild: { icon: `${ART}gesicht/umbrer_${jobOf(body)}` }, meldung: state.note && { text: state.note.text, look: 4 }, ...slots, rest: t("kaw.town.trade.barter"), ansehen: "–",
      boerse: join("§l", t("gui.kingdomsatwar.town.purse")), ...Object.fromEntries(COINS.map(({ item }, i) => [`geld${2 - i}`, `§r${count(player, item)}`])),
      ...(pages > 1 ? { davor: at > 0 && { run: go({ at: at - 1 }) }, blatt: `${at + 1} / ${pages}`, danach: at < pages - 1 && { run: go({ at: at + 1 }) } } : {}),
    },
  });
}
async function open(player, body) {
  const { entity } = body, state = { at: 0 };
  for (;;) {
    if (!player.isValid || !entity.isValid) return undefined;
    welcome(body, player);
    const offers = offersFor(body), own = stockOf(entity, offers);
    if (pictured(player)) {
      if (!await counter(player, body, offers, own, state)) return undefined;
      continue;
    }
    const again = await list(player, {
      title: t(`entity.kingdomsatwar.umbrer.${jobOf(body)}`), body: join("§7", t("kaw.town.trade.barter")),
      entries: [...offers.map(({ cost, get, uses }, i) => {
        const gone = (own.used[i] ?? 0) >= uses, poor = !creative(player) && cost.some(([id, n]) => count(player, id) < n);
        return {
          text: get[1] > 1 ? join(`${get[1]} × `, label(get)) : label(get), icon: picture(get),
          info: gone ? join("§8", t("kaw.town.trade.sold_out")) : join(poor ? "§4" : "§2", ...cost.flatMap(([id, n], j) => [j ? " + " : "", `${n} × `, nameOf(id)])),
          run() {
            const result = barter(player, body, i);
            if (result !== "done") voice(entity, "no"), refuse(entity), actionbar(player, "§c", t(result));
            return true;
          },
        };
      }), { text: t("kaw.trade.bye"), run: () => false }],
    });
    if (!again) return undefined;
  }
}
talk(UMBRER, (entity, player) => {
  const body = bodyOf(entity);
  if (!body || busy(player)) return;
  voice(entity, "ambient");
  present(entity, true);
  open(player, body).finally(() => present(entity, false));
});

// ------------------------------------------------------------------------------------------------ Wächter
talk(GUARD, (entity, player) => {
  face(entity, player.location);
  actionbar(player, "§7", t(`entity.kingdomsatwar.umbrer_guard.greeting${1 + Math.floor(Math.random() * GREETINGS)}`));
});
kind(KIN, {
  hurt(entity, event) {
    const foe = culprit(event.damageSource), body = bodyOf(entity);
    if (!foe?.isValid || KIN.includes(foe.typeId)) return;
    if (body) body.foe = foe, body.fear = system.currentTick + 100, nudge(body);
    if (foe.typeId === "minecraft:player" && ["Creative", "Spectator"].includes(foe.getGameMode())) return;
    for (const guard of entity.dimension.getEntities({ type: GUARD, location: entity.location, maxDistance: HELP })) if (guard.id !== entity.id) provoke(guard, foe);
  },
});
