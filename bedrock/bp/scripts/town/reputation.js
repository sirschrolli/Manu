// Ansehen: Wer Bürger anheuert, baut, handelt und seine Siedlung verteidigt, wird bekannt – und bezahlt dann weniger.
import { on } from "../core/bus.js";
import { sound } from "../core/fx.js";
import { playerBook } from "../core/store.js";
import { t, tell } from "../core/text.js";
import { dist } from "../core/vec.js";
import { contains, ruled } from "./state.js";
import { GAIN, RANKS } from "./types.js";

const store = playerBook("kaw:standing", () => ({ v: 1, points: 0 }));

export const standingOf = player => store.of(player);
export const touchStanding = player => store.touch(player);
export const points = player => store.of(player).points;
export const rankOf = n => RANKS.findLastIndex(([, from]) => n >= from);
export const rank = player => rankOf(points(player));
export const rankName = i => t(`reputation.kingdomsatwar.${RANKS[i][0]}`);
export const discount = player => RANKS[rank(player)][2];
/** Ein Preis mit Nachlass: nie umsonst. */
export const discounted = (price, percent) => (price <= 0 ? price : Math.max(1, Math.round(price * (100 - percent) / 100)));

export function addReputation(player, amount) {
  const book = store.of(player), before = rankOf(book.points);
  book.points = Math.max(0, book.points + amount);
  store.touch(player);
  const after = rankOf(book.points);
  if (after > before) {
    tell(player, "§e", t("message.kingdomsatwar.reputation.rank_up", rankName(after), RANKS[after][2]));
    sound(player.dimension, "random.levelup", player.location, { volume: 0.8, pitch: 1.2 });
  }
}

// Verteidigen: Jedes Ungeheuer, das in der eigenen Siedlung fällt; und Drachen, bei deren Sieg man dabei war
on("enemy_killed", ({ player, entity }) => {
  if (!entity.isValid || !entity.matches({ families: ["monster"] })) return;
  if (ruled(player.id).some(town => contains(town, player.dimension.id, entity.location))) addReputation(player, GAIN.defend);
});
on("reputation", ({ player, amount }) => player?.isValid && addReputation(player, amount));
on("boss_defeated", ({ boss, id, players = [] }) => {
  const name = String(id ?? boss?.typeId ?? "");
  if (!/dragon|nyxar/.test(name)) return;
  for (const player of players) {
    if (player.isValid && (!boss?.isValid || dist(player.location, boss.location) < 128)) addReputation(player, /shadow_dragon|nyxar/.test(name) ? GAIN.crown : GAIN.dragon);
  }
});
