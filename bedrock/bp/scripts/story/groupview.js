// Das Gruppenfenster, wie es in Java aussieht (client/group/GroupScreen.java): links die Mitglieder mit Stufe und Leben (oder wer mich einlädt), rechts die Mitspieler zum Einladen; ein Klick auf ein
// Mitglied zeigt rechts, wo es ist und was man mit ihm tun kann. Gemalt in tools/kaw/boards_start.py; am Handy bleiben die Listen aus group.js.
import { board } from "../core/board.js";
import { everyone } from "../core/everyone.js";
import { confirm } from "../core/menu.js";
import { join, lines, t } from "../core/text.js";
import { accept, decline, inner, invite, invitesFor, kick, lead, leave, MAX, offersFor, partyOf } from "./group.js";
import * as icons from "./icons.js";
import { questName } from "./quests.js";

const G = (key, ...args) => t(`gui.kingdomsatwar.group.${key}`, ...args), HEAD = "textures/ui/icon_steve", ROWS = 8;

/** `state`: { member: Kennung des angeklickten Mitglieds, note: { good, text } } */
export function showGroup(player, state = {}) {
  const { online, life, level, where, waits, extras, talk, askQuest } = inner;
  const party = partyOf(player), leads = party?.leader === player.id, again = (more = {}) => showGroup(player, { ...state, note: undefined, ...more });
  const done = result => again({ note: result?.text && { good: result.ok, text: result.text } });
  const members = party ? [...party.members].sort((a, b) => (b.id === party.leader) - (a.id === party.leader)) : [], invites = party ? [] : invitesFor(player).slice(0, 4);
  const picked = members.find(member => member.id === state.member && member.id !== player.id), slots = { links: party ? G("members", members.length, MAX) : G(invites.length ? "invitations" : "alone") };
  if (!party && !invites.length) slots.allein = G("explain", MAX);
  members.slice(0, ROWS).forEach((member, i) => {
    const mate = online(member.id), { now, max } = mate ? life(mate) : {};
    Object.assign(slots, {
      [`wer${i}`]: { text: join(member.id === party.leader ? `§f${icons.CROWN}§r ` : "", mate ? "" : "§8", member.name), icon: HEAD, look: member === picked ? 3 : 0 }, [`stufe${i}`]: mate ? G("level", level(mate)) : "–", [`leben${i}`]: mate && { bar: ["rot", now / max] },
      [`wer${i}_tipp`]: { text: lines(join("§6", member.name), where(player, mate)), run: member.id === player.id || member === picked ? undefined : () => again({ member: member.id }) },
    });
  });
  invites.forEach((found, i) => Object.assign(slots, { [`einladung${i}`]: G("invites_you", online(found.from).name), [`ja${i}`]: { run: () => done(accept(player, found.from)) }, [`nein${i}`]: { run: () => done(decline(player, found.from)) } }));
  if (picked) {
    const mate = online(picked.id);
    Object.assign(slots, {
      rechts: join("§f", picked.name), zurueck_liste: { run: () => again({ member: undefined }) }, wo: where(player, mate),
      ...Object.fromEntries((mate ? extras.member(player, mate) : []).slice(0, 5).map(({ text, info, icon, run }, i) => [`tun${i}`, { text: info ? join(text, " §7", info) : text, icon, run: () => run(player) }])),
      anfuehrer: leads && { text: t("kaw.group.make_leader"), run: () => done(lead(player, picked.id)) },
      entfernen: leads && { text: G("kick"), run: async () => (await confirm(player, { title: picked.name, body: t("kaw.group.kick.sure", picked.name), yes: G("kick"), no: G("back") }) ? done(kick(player, picked.id)) : again()) },
    });
  } else {
    const others = everyone().filter(other => other.isValid && other.id !== player.id && !partyOf(other)), full = members.length >= MAX;
    Object.assign(slots, { rechts: G("invite"), niemand: !others.length && G("nobody") });
    others.slice(0, ROWS - 1).forEach((other, i) => {
      const asked = waits(player, other);
      Object.assign(slots, { [`anderer${i}`]: { text: other.name, icon: HEAD }, [`anderer${i}_stufe`]: G("level", level(other)), [`wartet${i}`]: asked && G("waiting"),
        [`holen${i}`]: !asked && { run: full ? undefined : () => done(other.isValid ? invite(player, other) : undefined) } });
    });
    const more = [...offersFor(player).map(entry => ({ text: join(t("kaw.group.join"), ": ", questName(entry.quest)), icon: "textures/kaw/item/wanted_poster", run: () => askQuest(player, entry) })), ...extras.group(player)];
    more.slice(0, 2).forEach(({ text, icon, run }, i) => (slots[`mehr${i}`] = { text, icon, run: () => run(player) }));
  }
  if (party) Object.assign(slots, {
    rede: { text: t("kaw.group.chat"), run: async () => (await talk(player), again()) },
    verlassen: { text: "", run: async () => (await confirm(player, { title: G("title"), body: t(leads ? "kaw.group.leave.leader" : "kaw.group.leave.sure"), yes: G("leave"), no: G("back") }) ? done(leave(player)) : again()) },
  });
  if (state.note) slots.meldung = { text: state.note.text, look: state.note.good ? 0 : 4 };
  return board(player, "gruppe", { title: G("title"), slots, again: () => showGroup(player), quick: Array.from({ length: ROWS }, (_, i) => `wer${i}_tipp`) });
}
