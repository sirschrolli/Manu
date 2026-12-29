// Der Gesandte am Hof: Bei ihm schließt man Frieden, Verträge und Bündnis, holt Tribut ab, tauscht Gefangene und ruft Waffenhilfe. Die Regeln stehen in
// diplomacy.js, hier sind das Fenster, das Bezahlen und die Leute, die dabei kommen und gehen.
import { pictured } from "../../core/board.js";
import { emit } from "../../core/bus.js";
import { alive } from "../../core/combat.js";
import { gameTime } from "../../core/clock.js";
import { give, pay, price as money, total as purseOf } from "../../core/coins.js";
import { afterDamage } from "../../core/damage.js";
import { particle, sound } from "../../core/fx.js";
import { all, kind } from "../../core/kinds.js";
import { list } from "../../core/menu.js";
import { read, write } from "../../core/store.js";
import { join, lines, t, tell } from "../../core/text.js";
import { dist } from "../../core/vec.js";
import { standNear, stopWalk, walkTo } from "../../core/walk.js";
import { yawOf } from "../march.js";
import { chat, gesture, glance, idle, robe, startle } from "../reich/court.js";
import { touch } from "../touch.js";
import { embody } from "../army/men.js";
import { enlist, today } from "../army/roster.js";
import { FOLLOW } from "../army/types.js";
import { AID_TIME, DAY, agree, aidSize, envoyAttacked, losses, options, ransom, standing } from "./diplomacy.js";
import { showEnvoy } from "./envoyview.js";
import { favourites } from "./muster.js";
import { parolesOf, takeParoles } from "./parole.js";
import { colored, fullName, has, realmOf, ruler, shortName } from "./realms.js";
import { entry, isConquered, isLordless, pactIf, peek, prisoners, prisonersIf, save } from "./state.js";
import { muster } from "./warriors.js";

const ENVOY = "kingdomsatwar:realm_envoy", KEY = "kaw:envoy", TALK = 8;
export const envoysOf = realmId => all(ENVOY).filter(e => read(e, KEY, {}).r === realmId);
const realmBy = entity => realmOf(read(entity, KEY, undefined)?.r ?? "");

/** Stellt den Gesandten an seinen Platz im Thronsaal. */
export function sendEnvoy(place, realm) {
  const spot = place.anchor("envoy"), yaw = place.spec.people?.find(([id]) => id.endsWith("realm_envoy"))?.[5]?.yaw ?? 0, at = standNear(place.dimension, spot, { to: 1 }) ?? { x: spot.x + 0.5, y: spot.y, z: spot.z + 0.5 };
  const entity = place.dimension.spawnEntity(ENVOY, at, { initialRotation: yaw, initialPersistence: true });
  write(entity, KEY, { r: realm.id, c: place.id, p: [Math.floor(at.x), Math.floor(at.y), Math.floor(at.z)], y: yaw });
  dress(entity, realm);
  return entity;
}
/** Burg -> seit wann ihr Hof leer ist; so lange (Ticks) muss er es mindestens sein, und so alt darf der Blick davor höchstens sein (castle.js sieht alle hundert Ticks nach) */
const vacant = new Map(), SURE = 60, STALE = 150;
/** Fehlt er am Hof, kommt nach einem Tag ein neuer – wenn niemand im Saal zusieht. */
export function ensureEnvoy(place, realm, now = gameTime()) {
  if (isConquered(realm.id) || isLordless(realm.id) || now - (peek(realm.id)?.envoy ?? -DAY) < DAY || place.entry.s < 3) return;
  const spot = place.anchor("envoy"), [here, ...more] = envoysOf(realm.id);
  more.forEach(one => one.remove());                                       // (bis 1.0.10 kam manchmal noch einer dazu, siehe unten)
  if (!place.dimension.isChunkLoaded(spot) || here || place.dimension.getPlayers({ location: spot, maxDistance: 16, closest: 1 }).length) return void vacant.delete(place.id);
  // Wesen kommen ein paar Ticks nach ihrem Land: Erst wer auch beim nächsten Blick noch fehlt, ist wirklich fort
  const since = vacant.get(place.id);
  if (since === undefined || now - since > STALE) return void vacant.set(place.id, now);
  if (now - since < SURE) return;
  vacant.delete(place.id);
  sendEnvoy(place, realm);
}
/** Namensschilder kann das Spiel nicht übersetzen. */
const PLACES = { eisenmark: "Eisenmark", rabenstein: "Rabenstein", dornfels: "Dornfels", silberau: "Silberau" };
function dress(entity, realm, own = read(entity, KEY, {})) {
  // (seit 2.0 hat jeder sein eigenes Gesicht; wer von früher ist, bekommt jetzt eines)
  if (own.v === undefined) write(entity, KEY, { ...own, v: (own.v = Math.floor(Math.random() * 96)) });
  robe(entity, realm, own.v);
  entity.nameTag = `Gesandter von ${realm.names?.place ?? PLACES[realm.id]}`;
}
const robed = new Set();
// Er steht an seinem Platz, sieht den an, der kommt, und geht zurück, wenn man ihn fortgeschoben hat
let turn = 0;
kind(ENVOY, {
  every: 5,
  tick(entity) {
    const own = read(entity, KEY, undefined), realm = own && realmOf(own.r);
    if (!realm) return;
    if (!robed.has(entity.id)) {                                           // (einmal, seit er geladen ist)
      if (robed.size > 200) robed.clear();
      robed.add(entity.id);
      dress(entity, realm, own);
    }
    if (!own.p) return;
    const home = { x: own.p[0] + 0.5, y: own.p[1], z: own.p[2] + 0.5 };
    if (dist(entity.location, home) > 1.6) return void (turn++ % 8 || walkTo(entity, home, { reach: 0.6 }));
    stopWalk(entity);
    const guest = entity.dimension.getPlayers({ location: entity.location, maxDistance: 6, closest: 1 })[0], want = guest ? yawOf(entity.location, guest.location) : own.y ?? 0;
    if (Math.abs(((want - entity.getRotation().y) % 360 + 540) % 360 - 180) > 30) entity.setRotation({ x: 0, y: want });
    glance(entity, guest);
    idle(entity, guest);
  },
  die(entity) {
    const realm = realmBy(entity);
    if (!realm) return;
    entry(realm.id).envoy = gameTime();
    save();
  },
});
afterDamage("Gesandter", ({ target, attacker }) => {
  if (target.typeId === ENVOY && alive(target)) startle(target);
  if (target.typeId !== ENVOY || attacker?.typeId !== "minecraft:player" || attacker.getGameMode() === "Creative") return;
  const realm = realmBy(target);
  if (realm && envoyAttacked(realm, attacker.id)) tell(attacker, "§c", t("diplomacy.kingdomsatwar.envoy_attacked", fullName(realm)));
});

// ------------------------------------------------------------------------------------------------ Das Fenster
const ICON = { peace: "textures/items/banner_pattern", submit: "textures/kaw/item/gemstone_crown", tribute: "textures/kaw/item/silver_coin", trade: "textures/kaw/item/charter", alliance: "textures/kaw/item/command_baton",
  aid: "textures/items/iron_sword", exchange: "textures/kaw/item/parole", ransom: "textures/kaw/item/gold_coin", buyback: "textures/kaw/item/shackles" };
const situation = (player, realm) => ({ now: gameTime(), purse: player.getGameMode() === "Creative" ? Infinity : purseOf(player), paroles: parolesOf(player, realm) });
/** Wie es zwischen beiden steht, in Zeilen. */
export function summary(player, realm) {
  const state = standing(realm, player.id), p = pactIf(realm.id, player.id), jailed = prisonersIf(realm.id, player.id).length, words = parolesOf(player, realm).length;
  const say = state === "war" ? t("gui.kingdomsatwar.envoy.situation.war", Math.round(losses(realm) * 100)) : t(`gui.kingdomsatwar.envoy.situation.${state}`);
  return [join({ war: "§c", alliance: "§a", trade: "§e", conquered: "§6" }[state] ?? "§f", say, p?.tributary ? join(", ", t("gui.kingdomsatwar.envoy.situation.tributary")) : "", "§r"),
    jailed || words ? join("§7", t("gui.kingdomsatwar.envoy.prisoners", jailed, words), "§r") : undefined].filter(Boolean);
}
export function openEnvoy(player, envoy, note) {
  const realm = realmBy(envoy);
  if (!realm) return undefined;
  if (dist(player.location, envoy.location) > TALK || !alive(envoy)) return undefined;
  const offers = options(realm, player.id, situation(player, realm)), again = said => openEnvoy(player, envoy, said);
  if (pictured(player)) return showEnvoy(player, realm, { offers, icons: ICON, accept: offer => accept(player, envoy, realm, offer), again, note });
  return list(player, {
    title: t("gui.kingdomsatwar.envoy.title.realm", shortName(realm)),
    body: lines(join(realm.sign, " ", colored(realm)), join("§7", t("gui.kingdomsatwar.envoy.ruler", ruler(realm)), "§r"), "", ...summary(player, realm), offers.length ? undefined : join("\n§7", t("gui.kingdomsatwar.envoy.nothing"), "§r")),
    entries: [
      ...offers.map(o => ({
        text: join(o.ok ? "" : "§8", t(`gui.kingdomsatwar.envoy.offer.${o.offer}`)), icon: ICON[o.offer],
        info: o.note && !o.ok ? join("§4", o.note) : o.price > 0 ? money(o.price) : o.price < 0 ? join("§2", t("gui.kingdomsatwar.envoy.receive", money(-o.price))) : o.note ?? "",
        run: () => propose(player, envoy, realm, o, () => again()),
      })),
      { text: t("kaw.war.back"), run: () => undefined },
    ].filter(Boolean),
  });
}
function propose(player, envoy, realm, o, again) {
  const act = o.ok && [{ text: join("§2", t(`gui.kingdomsatwar.envoy.do.${o.offer}`)), icon: ICON[o.offer], info: o.price > 0 ? money(o.price) : undefined, run: () => {
    const answer = accept(player, envoy, realm, o.offer);
    tell(player, answer.ok ? "§a" : "§c", answer.text);
    return again();
  } }];
  return list(player, {
    title: t(`gui.kingdomsatwar.envoy.offer.${o.offer}`), body: lines(t(`gui.kingdomsatwar.envoy.offer.${o.offer}.desc`), "", ...(o.note ? [join(o.ok ? "§7" : "§c", o.note, "§r")] : [])),
    entries: [...(act || []), { text: t("kaw.war.back"), run: again }],
  });
}
const fail = (id, ...args) => ({ ok: false, text: t(`diplomacy.kingdomsatwar.note.${id}`, ...args) });

/** Der Spieler nimmt ein Angebot an: { ok, text } */
export function accept(player, envoy, realm, offer) {
  const o = options(realm, player.id, situation(player, realm)).find(x => x.offer === offer);
  if (!o?.ok) return { ok: false, text: o?.note ?? t("diplomacy.kingdomsatwar.note.unavailable") };
  const at = envoy.location, done = (id, ...args) => ({ ok: true, text: t(`diplomacy.kingdomsatwar.done.${id}`, ...args) });
  if (o.price > 0 && !pay(player, o.price, "diplomacy")) return fail("poor", money(o.price));
  if (offer === "exchange") {
    const captives = prisoners(realm.id, player.id), n = takeParoles(player, realm, captives.length).length;
    for (let i = 0; i < n; i++) release(player, captives.shift(), envoy.dimension, at);
    save();
    return done("exchange", n);
  }
  if (offer === "ransom") {
    const roles = takeParoles(player, realm), sum = roles.reduce((s, role) => s + ransom(realm, role), 0);
    give(player, sum, "ransom");
    return done("ransom", roles.length, money(sum));
  }
  if (offer === "buyback") {
    const me = prisoners(realm.id, player.id).shift();
    save();
    release(player, me, envoy.dimension, at);
    return done("buyback", me.name);
  }
  if (offer === "aid") {
    sendAid(player, realm, envoy.dimension, at, envoy.getRotation().y);
    return { ok: true, text: agree(realm, player.id, "aid") };
  }
  const text = agree(realm, player.id, offer);
  if (offer === "tribute") give(player, -o.price, "tribute");
  else {
    sound(envoy.dimension, "entity.villager.work_cartographer", at, { volume: 1, pitch: 0.9 });
    sound(envoy.dimension, "random.levelup", at, { volume: 0.6, pitch: 1.3 });
    gesture(envoy, "verneigt");
    emit("feat", { player, id: "kingdoms/envoy" });
    if (offer === "alliance") emit("feat", { player, id: "kingdoms/alliance" });
    emit("realm_treaty", { player, realm: realm.id, treaty: offer });
  }
  return { ok: true, text };
}

/** Einer kommt frei: Er steht beim Gesandten und folgt seinem Herrn. */
export function release(player, me, dimension, at) {
  const { n, e, p, ...man } = me, free = enlist({ ...man, o: player.id, m: FOLLOW, ca: true, fed: today() });
  const spot = standNear(dimension, { x: at.x + Math.random() * 2 - 1, y: at.y, z: at.z + Math.random() * 2 - 1 }, { to: 3 }) ?? at;
  const f = embody(free, dimension, spot, Math.random() * 360);
  sound(dimension, "block.chain.break", spot, { volume: 1 });
  return f;
}
/** Die Waffenhilfe: ein paar Krieger, die einen Tag lang folgen. */
export function sendAid(player, realm, dimension, at, yaw = 0) {
  const roles = ["footman", has(realm, "cavalry") ? "lancer" : favourites(realm)[0], has(realm, "marksmen") ? "longbowman" : "crossbowman", "healer"], n = aidSize(realm), out = [];
  for (let i = 0; i < n; i++) {
    const a = i / n * Math.PI * 2, spot = standNear(dimension, { x: at.x + Math.cos(a) * 1.8, y: at.y, z: at.z + Math.sin(a) * 1.8 }, { to: 3 }) ?? at;
    out.push(muster(dimension, roles[i % 4], realm, spot, { lord: player.id, until: gameTime() + AID_TIME }, yaw));
    particle(dimension, "poof", { ...spot, y: spot.y + 1 }, { count: 6, spread: 0.3, speed: 0.02 });
  }
  return out;
}

touch([ENVOY], ({ entity, player }) => {
  sound(entity.dimension, "kingdomsatwar:entity.human_male.ambient", entity.location, { volume: 0.7, pitch: 0.92 });
  chat(entity, player);
  return openEnvoy(player, entity);
});
