// Die Gruppe (wie `Groups`, `GroupEvents` und `SharedQuests` in Java): Bis zu acht Freunde ziehen gemeinsam los. Sie sehen einander am linken
// Bildrand, verletzen einander nicht – auch ihre Tiere, Drachen und Soldaten nicht –, teilen Heldenerfahrung und Jagden und machen bei den
// Aufträgen der anderen mit. Im Chat lässt sich auf Bedrock nichts anklicken: Einladungen und Aufträge kommen darum als Fenster und stehen im
// Hauptmenü unter „Gruppe“, bis sie verfallen.
//
//   ask("friends", { player, other })            gehören die beiden zusammen?
//   on("group_changed", ({ players }) => …)       jemand kam dazu oder ging
//   memberEntry((player, mate) => ({ text, run }))   ein Knopf auf der Seite eines Mitglieds (Truppen verleihen …)
import { CommandPermissionLevel, CustomCommandParamType, CustomCommandStatus, GameMode, system, world } from "@minecraft/server";
import { pictured } from "../core/board.js";
import { answer, ask, emit, on } from "../core/bus.js";
import { alive, culprit } from "../core/combat.js";
import { command } from "../core/components.js";
import { earned, fightersOf } from "../core/credit.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { everyone } from "../core/everyone.js";
import { menuEntry } from "../core/hub.js";
import { confirm, form, list, windowOpen } from "../core/menu.js";
import { owner, ownerId } from "../core/owner.js";
import { gone, large, mark, unmark } from "../core/screen.js";
import { book } from "../core/store.js";
import { join, lines, t, tell } from "../core/text.js";
import { every, guard, later, soon } from "../core/time.js";
import { dist } from "../core/vec.js";
import { STORY } from "../data/story.js";
import { showGroup } from "./groupview.js";
import * as icons from "./icons.js";
import { worldName } from "./names.js";
import { canTake, MAX_ACTIVE, questName, take } from "./quests.js";

export const MAX = 8;
/** So lange (Ticks) gelten eine Einladung und das Angebot, bei einem Auftrag mitzumachen. */
export const INVITE_TICKS = 1200;
const OFFER_TICKS = 6000;
/** So nah muss man sein, um etwas von einem Sieg abzubekommen; dieser Teil der Heldenerfahrung geht dann zusätzlich an jeden Freund. */
export const SHARE_RANGE = 64;
const SHARE = 0.5;

const isPlayer = entity => entity?.typeId === "minecraft:player";
const ICON = name => `textures/kaw/gui/story_${name}`;
const said = (key, ...args) => t(`group.kingdomsatwar.${key}`, ...args);
/** Bilder vor den Namen: der Anführer, ein Mitglied – und wer geht. */
const CROWN = "textures/kaw/gui/hero/crown", HEAD = "textures/ui/icon_steve", AWAY = "textures/kaw/gui/fenster/schluss";
const window = (key, ...args) => t(`gui.kingdomsatwar.group.${key}`, ...args);
const yes = (key, ...args) => ({ ok: true, text: said(key, ...args) });
const no = (key, ...args) => ({ ok: false, text: said(`refused.${key}`, ...args) });
const report = (player, result) => {
  if (result?.text) tell(player, result.ok ? "§a" : "§c", result.text);
  return result;
};

// ------------------------------------------------------------------------------------------------------------------ Wer gehört zu wem
/** { id, leader: Kennung, members: [{ id, name }] } – wer sich abmeldet, bleibt Mitglied. */
const groups = book("kaw:groups", () => ({ v: 1, list: [] }));
let side;
const sides = () => (side ??= new Map(groups.data.list.flatMap(party => party.members.map(member => [member.id, party]))));
function save() {
  side = undefined;
  groups.touch();
}
/** Wer zu wem gehört, wird neu nachgesehen (für Proben: tests/lib/wieder.js ändert Kennungen im Buch). */
export const reindex = () => void (side = undefined);

/** Die Gruppe eines Spielers oder nichts. */
export const partyOf = player => sides().get(player.id);
export const together = (a, b) => {
  if (!sides().size || !a || !b || a === b) return false;
  const party = sides().get(a);
  return !!party && party === sides().get(b);
};
/** Die anderen Mitglieder, die gerade da sind. */
export const mates = player => (partyOf(player) ? everyone().filter(other => other.isValid && together(player.id, other.id)) : []);
/** … und in der Nähe: dieselbe Welt, am Leben, höchstens `range` Blöcke entfernt. */
export const matesNear = (player, range = SHARE_RANGE) => mates(player).filter(mate => mate.dimension.id === player.dimension.id && alive(mate)
  && mate.getGameMode() !== GameMode.Spectator && dist(mate.location, player.location) <= range);
const online = id => everyone().find(player => player.isValid && player.id === id);

answer("friends", ({ player, other }) => together(player?.id, other?.id) || undefined);
answer("meter", ({ player, id }) => (id === "group" ? partyOf(player)?.members.length ?? 0 : undefined));

const everyMember = party => party.members.map(member => online(member.id)).filter(Boolean);
function announce(party, message, color, except) {
  for (const player of everyMember(party)) if (player.id !== except) tell(player, color, message);
}
function changed(players) {
  for (const player of players) draw(player);
  emit("group_changed", { players });
}

// ------------------------------------------------------------------------------------------------------------------ Einladen, beitreten, gehen
/** Offene Einladungen { from, to, until } – nicht gespeichert, sie gelten nur eine Minute. */
let invites = [];
const open = invite => invite.until > system.currentTick;
export const invitesFor = player => invites.filter(invite => invite.to === player.id && open(invite) && online(invite.from));

export function invite(from, to) {
  if (from.id === to.id) return no("self");
  const mine = partyOf(from);
  if (mine && partyOf(to) === mine) return no("already", to.name);
  if (mine && mine.members.length >= MAX) return no("full", MAX);
  if (partyOf(to)) return no("taken", to.name);
  // haben beide einander eingeladen, ist alles gesagt
  if (invites.some(other => other.from === to.id && other.to === from.id && open(other))) return accept(from, to.id);
  invites = invites.filter(other => open(other) && !(other.from === from.id && other.to === to.id));
  const fresh = { from: from.id, to: to.id, until: system.currentTick + INVITE_TICKS };
  invites.push(fresh);
  tell(to, "§e", said("invitation", from.name), " §7", t("kaw.group.where"));
  to.playSound("note.chime", { volume: 0.8, pitch: 1.2 });
  offer(to, player => open(fresh) && invites.includes(fresh) && askInvite(player, fresh));
  return yes("invited", to.name);
}

export function accept(player, from) {
  const found = invites.find(other => other.from === from && other.to === player.id && open(other)), host = online(from);
  invites = invites.filter(other => other !== found);
  if (!found || !host) return no("expired");
  if (partyOf(player)) return no("in_group");
  let party = partyOf(host);
  if (party && party.members.length >= MAX) return no("full", MAX);
  if (!party) groups.data.list.push((party = { id: `${Date.now().toString(36)}${Math.floor(Math.random() * 1e6).toString(36)}`, leader: host.id, members: [{ id: host.id, name: host.name }] }));
  party.members.push({ id: player.id, name: player.name });
  invites = invites.filter(other => other.to !== player.id);
  save();
  announce(party, said("joined", player.name), "§a", player.id);
  changed(everyMember(party));
  return yes("welcome", host.name);
}

export function decline(player, from) {
  const found = invites.find(other => other.from === from && other.to === player.id && open(other));
  invites = invites.filter(other => other !== found);
  const host = found && online(from);
  if (host) tell(host, "§7", said("declined_by", player.name));
  return found ? yes("declined") : no("expired");
}

/** Beim gemeinsamen Start: Alle ohne Gruppe kommen in die des Gastgebers. Gibt zurück, wie viele dazugekommen sind. */
export function gather(host, players) {
  let party = partyOf(host);
  const joining = players.filter(player => player.id !== host.id && !partyOf(player)).slice(0, MAX - (party?.members.length ?? 1));
  if (!joining.length) return 0;
  if (!party) groups.data.list.push((party = { id: `${Date.now().toString(36)}${Math.floor(Math.random() * 1e6).toString(36)}`, leader: host.id, members: [{ id: host.id, name: host.name }] }));
  for (const player of joining) party.members.push({ id: player.id, name: player.name });
  invites = invites.filter(other => !joining.some(player => player.id === other.to));
  save();
  announce(party, said("gathered", party.members.find(member => member.id === party.leader)?.name ?? host.name), "§a");
  changed(everyMember(party));
  return joining.length;
}

/** `except`: wer die Nachricht nicht braucht, weil er selbst schon Antwort bekommt. */
function remove(party, id, message, except) {
  const before = everyMember(party);
  party.members = party.members.filter(member => member.id !== id);
  if (party.members.length < 2) {                 // allein ist man keine Gruppe
    groups.data.list = groups.data.list.filter(other => other !== party);
    save();
    announce(party, message, "§7", except);
    announce(party, said("dissolved"), "§7");
  } else {
    if (party.leader === id) party.leader = party.members[0].id;
    save();
    announce(party, message, "§7", except);
  }
  changed(before);
}

export function leave(player) {
  const party = partyOf(player);
  if (!party) return no("alone");
  remove(party, player.id, said("left", player.name));
  return yes("you_left");
}

export function kick(player, id) {
  const party = partyOf(player), member = party?.members.find(other => other.id === id);
  if (!member || id === player.id) return no("alone");
  if (party.leader !== player.id) return no("not_leader");
  remove(party, id, said("kicked", member.name), player.id);
  const gone = online(id);
  if (gone) tell(gone, "§c", said("you_were_kicked"));
  return yes("kicked", member.name);
}

export function lead(player, id) {
  const party = partyOf(player), member = party?.members.find(other => other.id === id);
  if (!member) return no("alone");
  if (party.leader !== player.id) return no("not_leader");
  party.leader = id;
  save();
  announce(party, said("new_leader", member.name), "§6", player.id);
  changed(everyMember(party));
  return yes("new_leader", member.name);
}

/** Eine Nachricht nur an die eigene Gruppe. */
export function chat(player, text) {
  const party = partyOf(player), clean = String(text ?? "").trim().slice(0, 256);
  if (!party) return no("alone");
  if (!clean) return no("empty");
  announce(party, said("chat", player.name, clean), "§b");
  return { ok: true };
}

// ------------------------------------------------------------------------------------------------------------------ Miteinander
// Freunde und ihr Gefolge verletzen einander nicht – auch nicht mit Pfeilen, Zaubern und Belagerungswaffen
const lord = entity => (isPlayer(entity) ? entity.id : ownerId(entity));
onDamage("Gruppe", 3, hit => {
  if (!sides().size || !hit.attacker?.isValid || hit.attacker.id === hit.target.id) return;
  const mine = lord(hit.attacker);
  if (mine && sides().has(mine) && together(mine, lord(hit.target))) hit.cancel = true;
});

let bosses;
const isBoss = entity => (bosses ??= new Set(Object.values(STORY.bosses ?? {}).flat())).has(entity.typeId) || !!entity.getComponent("minecraft:type_family")?.hasTypeFamily("kaw_boss");
// Ein gemeinsamer Sieg: Wer in der Nähe steht, bekommt die Hälfte der Heldenerfahrung (Jagden zählt quests.js mit). Wer den Gegner selbst getroffen hat, hat schon die
// ganze (core/credit.js). Bei Bossen bekommt ohnehin jeder Mitstreiter alles.
world.afterEvents.entityDie.subscribe(guard("Gruppe: Sieg", ({ deadEntity: victim, damageSource }) => {
  if (!sides().size || !victim.isValid || isPlayer(victim) || isBoss(victim)) return;
  const killer = culprit(damageSource), victors = earned(damageSource.cause) ? fightersOf(victim) : [];
  if (isPlayer(killer) && !victors.some(player => player.id === killer.id)) victors.push(killer);
  treat(victors, victim, { lord: killer && !isPlayer(killer) ? owner(killer) : undefined });
}));
// (Mini-Bosse sind auch hier nur Monster; sie gehen von selbst, darum sagt es ihr Lohn an)
on("enemy_killed", ({ player, entity, solo, life, others = [] }) => solo && treat([player, ...others], entity, { life }));
/** `victors`: wer ihn selbst besiegt hat; `lord`: wessen Soldat den letzten Schlag setzte. Jeder ihrer Gefährten bekommt seinen Teil einmal. */
function treat(victors, victim, { life, lord } = {}) {
  const heads = [...victors, lord].filter(player => player?.isValid && partyOf(player));
  const xp = heads.length ? ask("kill_xp", { entity: victim, life }, 0) : 0;
  if (!(xp > 0)) return;
  const done = new Set(victors.map(player => player.id));
  for (const mate of heads.flatMap(head => matesNear(head))) {
    if (done.has(mate.id)) continue;
    done.add(mate.id);
    emit("hero_xp", { player: mate, amount: Math.max(1, Math.round(xp * SHARE)), reason: "friend" });
  }
}

/** Angebote, bei einem Auftrag mitzumachen: { from, quest, until }. */
let offers = [];
export const offersFor = player => offers.filter(entry => entry.until > system.currentTick && together(player.id, entry.from) && canTake(player, entry.quest));
on("quest_accepted", ({ player, quest }) => {
  const others = mates(player).filter(mate => canTake(mate, quest));
  if (!others.length) return;
  const entry = { from: player.id, quest: { ...quest, progress: 0 }, until: system.currentTick + OFFER_TICKS };
  offers = [...offers.filter(old => old.until > system.currentTick), entry];
  for (const mate of others) {
    tell(mate, "§e", said("quest.accepted", player.name, questName(quest)), " §7", t("kaw.group.where"));
    // wer mit am Herold steht, wird gleich gefragt; alle anderen finden es im Hauptmenü
    if (mate.dimension.id === player.dimension.id && dist(mate.location, player.location) < 24) offer(mate, p => offersFor(p).includes(entry) && askQuest(p, entry));
  }
});
export function joinQuest(player, entry) {
  if (!offers.includes(entry) || entry.until <= system.currentTick || !together(player.id, entry.from)) return no("quest_gone");
  if (!take(player, entry.quest)) return no("quest_full", MAX_ACTIVE);
  emit("feat", { player, id: "settlement/group_quest", amount: 0 });
  const host = online(entry.from);
  if (host) emit("feat", { player: host, id: "settlement/group_quest", amount: 0 });
  return yes("quest.joined", questName(entry.quest));
}

// ------------------------------------------------------------------------------------------------------------------ Fenster zur rechten Zeit
/** Spieler -> Tick, in dem er zuletzt kämpfte. Mitten im Kampf springt niemandem ein Fenster ins Gesicht. */
const fights = new Map();
afterDamage("Gruppe: Kampf", hit => {
  if (isPlayer(hit.target)) fights.set(hit.target.id, hit.now);
  if (isPlayer(hit.attacker)) fights.set(hit.attacker.id, hit.now);
});
const calm = player => system.currentTick - (fights.get(player.id) ?? -Infinity) > 160 && !windowOpen(player) && !ask("downed", { player }) && !ask("waiting", { player });

/** Zeigt ein Fenster, sobald der Spieler Zeit dafür hat (höchstens eine halbe Minute lang; danach steht es nur noch im Hauptmenü). */
function offer(player, show, tries = 15) {
  if (!player.isValid || tries <= 0) return;
  if (calm(player)) return void soon(() => show(player), "Gruppe");
  later(40, () => offer(player, show, tries - 1), "Gruppe");
}

const askInvite = (player, found) => list(player, {
  title: window("title"),
  body: join(window("invites_you", online(found.from)?.name ?? "?"), "\n\n§7", t("kaw.group.explain", MAX), "§r"),
  entries: [
    { text: join("§2", window("accept")), run: p => report(p, accept(p, found.from)) },
    { text: join("§4", window("decline")), run: p => report(p, decline(p, found.from)) },
  ],
});
const askQuest = (player, entry) => list(player, {
  title: window("title"),
  body: join(said("quest.accepted", online(entry.from)?.name ?? "?", questName(entry.quest)), "\n\n§7", said("quest.join.hint"), "§r"),
  entries: [{ text: join("§2", t("kaw.group.join")), run: p => report(p, joinQuest(p, entry)) }, { text: t("kaw.group.not_now"), run: () => undefined }],
});

// ------------------------------------------------------------------------------------------------------------------ Das Gruppenfenster
const memberEntries = [], groupEntries = [];
export const memberEntry = fn => void memberEntries.push(fn);
/** Weitere Zeilen im Gruppenfenster: `groupEntry(player => ({ text, info, run }))` – oder nichts. */
export const groupEntry = fn => void groupEntries.push(fn);
const extras = (from, ...args) => from.map(fn => guard("Gruppenfenster", fn)(...args)).filter(Boolean);

const life = player => {
  const health = player.getComponent("minecraft:health");
  return { now: Math.max(0, health?.currentValue ?? 0), max: Math.max(1, health?.effectiveMax ?? 20) };
};
const level = player => ask("hero_level", { player }, 0);

/** „St. 12 – ❤ 17/20 – 34 Blöcke entfernt“ oder wo er sonst ist. */
function state(player, mate) {
  if (!mate) return t("hud.kingdomsatwar.group.offline");
  const { now, max } = life(mate);
  const where = mate.id === player.id ? [] : [" §8– ", mate.dimension.id === player.dimension.id ? window("away", Math.round(dist(mate.location, player.location))) : worldName(mate.dimension.id)];
  return join("§8", window("level", level(mate)), " – ", icons.HEART, `§8 ${Math.ceil(now)}/${Math.round(max)}`, ...where);
}

/** Was das gezeichnete Fenster von hier braucht (groupview.js). */
export const inner = { online, life, level, where: state, waits: (player, other) => invites.some(found => found.from === player.id && found.to === other.id && open(found)),
  extras: { member: (player, mate) => extras(memberEntries, player, mate), group: player => extras(groupEntries, player) }, talk: openChat, askQuest };

export function openGroup(player) {
  if (pictured(player)) return showGroup(player);
  const party = partyOf(player), leads = party?.leader === player.id;
  const others = everyone().filter(other => other.isValid && other.id !== player.id && !partyOf(other));
  const members = party ? [...party.members].sort((a, b) => (b.id === party.leader) - (a.id === party.leader)) : [];
  return list(player, {
    title: window("title"),
    body: party ? lines(window("members", members.length, MAX), join("§7", t("kaw.group.hint"), "§r")) : lines(window("alone"), "", join("§7", t("kaw.group.explain", MAX), "§r")),
    entries: [
      ...invitesFor(player).map(found => ({ text: join("§6", window("invites_you", online(found.from).name)), icon: ICON("letter"), run: p => askInvite(p, found) })),
      ...offersFor(player).map(entry => ({ text: join("§6", t("kaw.group.join")), info: questName(entry.quest), icon: "textures/kaw/item/wanted_poster", run: p => askQuest(p, entry) })),
      ...members.map(member => ({ text: member.name, info: state(player, online(member.id)), icon: member.id === party.leader ? CROWN : HEAD, run: p => openMember(p, member.id) })),
      ...(!party || members.length < MAX ? [{ text: window("invite"), info: others.length ? undefined : t("kaw.group.nobody"), icon: ICON("letter"), run: openInvite }] : []),
      ...(party ? [{ text: t("kaw.group.chat"), icon: ICON("speech"), run: openChat }] : []),
      ...extras(groupEntries, player),
      ...(party ? [{ text: join("§4", window("leave")), icon: AWAY, run: async p => {
        if (await confirm(p, { title: window("title"), body: t(leads ? "kaw.group.leave.leader" : "kaw.group.leave.sure"), yes: window("leave"), no: window("back") })) report(p, leave(p));
        else openGroup(p);
      } }] : []),
    ],
  });
}

function openInvite(player) {
  const others = everyone().filter(other => other.isValid && other.id !== player.id && !partyOf(other));
  const waits = other => invites.some(found => found.from === player.id && found.to === other.id && open(found));
  return list(player, {
    title: window("invite"),
    body: others.length ? undefined : window("nobody"),
    entries: [
      ...others.map(other => ({ text: other.name, icon: HEAD, info: waits(other) ? window("waiting") : join("§8", window("level", level(other))), run: p => report(p, other.isValid ? invite(p, other) : no("gone")) })),
      { text: window("back"), run: openGroup },
    ],
  });
}

function openMember(player, id) {
  const party = partyOf(player), member = party?.members.find(other => other.id === id), mate = online(id);
  if (!member) return openGroup(player);
  const leads = party.leader === player.id && id !== player.id;
  return list(player, {
    title: member.name,
    body: lines(t(id === party.leader ? "kaw.group.leader" : "gui.kingdomsatwar.group.member"), state(player, mate)),
    entries: [
      ...(mate && id !== player.id ? extras(memberEntries, player, mate) : []),
      ...(leads ? [
        { text: t("kaw.group.make_leader"), icon: CROWN, run: p => report(p, lead(p, id)) },
        { text: join("§4", window("kick")), icon: AWAY, run: async p => {
          if (await confirm(p, { title: member.name, body: t("kaw.group.kick.sure", member.name), yes: window("kick"), no: window("back") })) report(p, kick(p, id));
          else openMember(p, id);
        } },
      ] : []),
      { text: window("back"), run: openGroup },
    ],
  });
}

async function openChat(player) {
  const values = await form(player, { title: t("kaw.group.chat"), fields: [{ type: "text", label: t("kaw.group.chat.label"), hint: t("gui.kingdomsatwar.lobby.write") }], submit: t("kaw.group.chat.send") });
  if (values) {
    const result = chat(player, values[0]);
    if (!result.ok) report(player, result);
  }
}

menuEntry({
  order: 70, icon: ICON("group"), run: openGroup,
  text: player => {
    const news = invitesFor(player).length + offersFor(player).length;
    return news ? join(window("title"), ` §6(${news})`) : window("title");
  },
});
const asks = (name, description, parameters, run) => command({ name: `kingdomsatwar:${name}`, description, permissionLevel: CommandPermissionLevel.Any, cheatsRequired: false, ...parameters }, (origin, ...args) => {
  const player = origin.sourceEntity;
  if (!isPlayer(player)) return undefined;
  soon(() => run(player, ...args), "Gruppe");
  return { status: CustomCommandStatus.Success };
});
asks("gruppe", "Deine Gruppe / Your group", {}, player => openGroup(player));
asks("g", "Nachricht an deine Gruppe (in Anführungszeichen) / Message to your group (in quotes)", { optionalParameters: [{ name: "text", type: CustomCommandParamType.String }] }, (player, text) => {
  if (text === undefined) return partyOf(player) ? openChat(player) : report(player, no("alone"));
  const result = chat(player, text);
  return result.ok ? undefined : report(player, result);
});

// ------------------------------------------------------------------------------------------------------------------ Am Bildrand
// Wie `GroupHud` in Java: je Freund ein Gesicht im goldenen Rahmen, Stufe und Name, seine Lebensleiste, daneben Richtung und Entfernung – oder wo er sonst ist; liegt er am
// Boden, zählen die Sekunden. Gezeichnet wird es von tools/kaw/mitte.py, hier steht nur, was darin steht: feste Stellen je Freund, dahinter die Zeilen.
const HUD = "kaw:gruppe";
/** Spieler -> { core: was zuletzt dort stand, ohne Wege, at: wann } */
const shown = new Map();
/** Pfeile und Entfernungen ändern sich mit jedem Schritt und jedem Blick: Nur ihretwegen kommt höchstens jede Sekunde eine Nachricht (Ticks). */
const WAYS = 20;
/** Entfernungen springen nicht bei jedem Schritt. */
const near = distance => (distance < 25 ? Math.round(distance) : distance < 100 ? Math.round(distance / 5) * 5 : Math.round(distance / 10) * 10);

/** In welche Richtung es zu einem anderen geht, vom Blick des Spielers aus (Grad im Uhrzeigersinn, 0: geradeaus). */
function turnTo(player, { location: to }) {
  const { location: from } = player;
  return Math.atan2(from.x - to.x, to.z - from.z) * 180 / Math.PI - player.getRotation().y;
}
/** Pfeil und Entfernung zu einem anderen, für eine Zeile Text. */
export const wayTo = (player, other) => `${icons.arrow(turnTo(player, other) / 45)}§7${near(dist(other.location, player.location))}`;

const LETTERS = "abcdefghijklmnop", FACES = 8, NOWHERE = "x", NOBODY = "0010001000xa";
/** Jeder bekommt eines der acht gemalten Gesichter, immer dasselbe (sein eigenes verrät Bedrock keinem Script). */
const faceOf = id => LETTERS[[...String(id)].reduce((sum, c) => (sum * 31 + c.charCodeAt(0)) % 9973, 7) % FACES];

/**
 * Ein Gefährte: `code` auf festen Stellen (was ist mit ihm, Anführer, was seinem Leben fehlt, den goldenen Herzen, Pfeil, Gesicht), dazu zwei Zeilen – Stufe und Name, dann Entfernung
 * oder Ort. `core`: alles, was sofort hinausgeht (Wege warten, siehe `WAYS`).
 */
function row(player, member, leader) {
  const mate = online(member.id), lead = leader ? 1 : 0, face = faceOf(member.id);
  if (!mate) return { code: `3${lead}10001000${NOWHERE}${face}`, core: "fort", lines: [["§8", member.name], ["§8", t("hud.kingdomsatwar.group.offline")]] };
  const { now, max } = life(mate), left = ask("downed", { player: mate, seconds: true }), down = typeof left === "number", here = mate.dimension.id === player.dimension.id;
  const far = here ? dist(mate.location, player.location) : 0, arrow = far > 6 ? LETTERS[((Math.round(turnTo(player, mate) / 22.5) % 16) + 16) % 16] : NOWHERE;
  const health = gone(down ? ask("downed", { player: mate, share: true }, 0) : now / max), extra = down ? "1000" : gone(ask("golden", { player: mate }, 0) / max);
  const place = here ? (far > 6 ? ["§7", t("hud.kingdomsatwar.group.blocks", near(far))] : []) : ["§7", worldName(mate.dimension.id)];
  const name = [`§6${level(mate)} `, down ? "§c" : "§f", member.name], first = `${down ? 2 : here ? 1 : 4}${lead}${health}${extra}`;
  return { code: `${first}${arrow}${face}`, core: `${first}${name.join("")}${left}`, lines: [name, down ? [`§c${left} s  `, ...place] : place] };
}

function draw(player) {
  const party = player.isValid && partyOf(player);
  if (!party) {
    if (!shown.delete(player.id) || !player.isValid) return;
    return unmark(player, HUD);
  }
  const rows = party.members.filter(member => member.id !== player.id).slice(0, MAX - 1).map(member => row(player, member, member.id === party.leader));
  const core = JSON.stringify(rows.map(line => line.core)), last = shown.get(player.id), now = system.currentTick;
  if (last?.core === core && now - last.at < WAYS) return;
  shown.set(player.id, { core, at: now });
  const codes = [...rows.map(({ code }) => code), ...Array(MAX - 1 - rows.length).fill(NOBODY)].join("");
  mark(player, HUD, [`g${large(player) ? 1 : 0}${codes}`, ...rows.flatMap(({ lines: [name, place] }, i) => [i ? "\n§r" : "§r", ...name, "\n§r", ...place])]);
}
every(10, () => {
  if (sides().size) for (const player of everyone()) if (player.isValid && sides().has(player.id) && !ask("waiting", { player })) draw(player);
}, "Gruppe am Bildrand");

// ------------------------------------------------------------------------------------------------------------------ Kommen und gehen
world.afterEvents.playerSpawn.subscribe(guard("Gruppe", ({ player, initialSpawn }) => {
  const member = initialSpawn && partyOf(player)?.members.find(other => other.id === player.id);
  if (!member || member.name === player.name) return;
  member.name = player.name;
  save();
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  shown.delete(playerId);
  fights.delete(playerId);
});

/** Nur für Proben. */
export function resetGroups() {
  groups.data.list = [];
  invites = [];
  offers = [];
  save();
  for (const id of [...shown.keys()]) {
    const player = online(id);
    if (player) draw(player);
  }
}
