// Die Steckbrieftafel und der Steckbrief in der Hand (Java: client/bounty/WantedBoardScreen, WantedPosterScreen): drei Gesuchte mit Bild, Kopfgeld und dem Weg
// zu ihrem Lager. Mit dem Siegelring eines Hauptmanns in der Hand angetippt, zahlt die Tafel das Kopfgeld aus.
import { pictured } from "../../core/board.js";
import { block } from "../../core/components.js";
import { price as money } from "../../core/coins.js";
import { sound } from "../../core/fx.js";
import { drawn, list } from "../../core/menu.js";
import { onUse } from "../../core/press.js";
import { join, lines, t } from "../../core/text.js";
import { guard, soon } from "../../core/time.js";
import { consume, handOf } from "../touch.js";
import { BROKEN, CAMPED, CAPTURED, CLOSED, OVER, POSTER, RING, WAITING, gangName, offers, take, turnIn, wantedOn, wayTo } from "./gangs.js";
import { showPoster, showWanted } from "./view.js";

const W = (key, ...args) => t(`gui.kingdomsatwar.wanted.${key}`, ...args), B = (key, ...args) => t(`gui.kingdomsatwar.wanted_board.${key}`, ...args);
const portrait = face => `textures/kaw/gui/wanted/bandit_captain_${face % 3}`;
const STATE = { [WAITING]: "waiting", [CAMPED]: "camped", [BROKEN]: "broken", [CLOSED]: "closed", [CAPTURED]: "captured" };
const STAMP = { [WAITING]: ["taken", "§6"], [CAMPED]: ["taken", "§6"], [BROKEN]: ["broken", "§c"], [CLOSED]: ["closed", "§a"], [CAPTURED]: ["captured", "§c"] };

export function openBoard(player, dimension, at) {
  const again = () => openBoard(player, dimension, at);
  // (genommen hat er ihn erst einmal in der Hand; das Fenster zeigt danach den Stempel „Vergeben“)
  if (pictured(player)) return showWanted(player, at, dimension.id === OVER ? offers(dimension, at) : [], offer => (take(player, at, offer), again()), again);
  if (dimension.id !== OVER) return list(player, { title: B("title"), body: B("none"), entries: [] });
  const found = offers(dimension, at);
  return list(player, {
    title: B("title"), body: found.length ? t("kaw.bounty.board") : B("none"), cards: true,
    entries: found.map(offer => {
      const [stamp, color] = STAMP[offer.state] ?? [], worth = stamp ? join(color, W(`stamp.${stamp}`)) : money(offer.reward);
      return { text: gangName(offer), info: drawn(player) ? lines(worth, join("§8", W("camp", wayTo(at, offer)))) : worth, icon: portrait(offer.face), run: () => openOffer(player, dimension, at, offer) };
    }),
  });
}
function openOffer(player, dimension, at, offer) {
  const [stamp, color] = STAMP[offer.state] ?? [], back = () => openBoard(player, dimension, at);
  return list(player, {
    title: join("§c§l", W("title")), picture: portrait(offer.face),
    body: lines(join("§l", gangName(offer), "§r"), join("§7", W("alive"), "§r"), "", join("§6", W("reward"), "§r: ", money(offer.reward)), W("camp", wayTo(at, offer)), stamp && "", stamp && join(color, W(`stamp.${stamp}`), " §7– ", W(`stamp.${stamp}.hint`))),
    entries: [!stamp && { text: B("take"), icon: "textures/kaw/item/wanted_poster", run: () => void take(player, at, offer) }, { text: t("kaw.war.back"), run: back }],
  });
}
/** Den Steckbrief in der Hand genau ansehen. */
export function openPoster(player, stack) {
  const wanted = wantedOn(stack);
  if (pictured(player)) return showPoster(player, wanted, player.dimension.id === OVER, () => openPoster(player, stack));
  if (!wanted) return list(player, { title: W("title"), body: t("item.kingdomsatwar.wanted_poster.blank"), entries: [] });
  const over = player.dimension.id === OVER, [stamp, color] = wanted.state >= BROKEN ? STAMP[wanted.state] : [];
  const state = join(wanted.state === CLOSED ? "§a" : "§c", W(`state.${STATE[wanted.state] ?? "unknown"}`));
  // wo das Lager liegt: Richtung und Entfernung von hier, darunter die Stelle selbst
  const camp = lines(over && W("camp", wayTo(player.location, wanted)), join("§8", W("coords", Math.floor(wanted.x), Math.floor(wanted.z)), "§r"));
  if (drawn(player)) {
    // gezeichnet hängt er da wie in Java: sein Bild, der Name, das Kopfgeld – und quer darüber der Stempel
    return list(player, {
      title: join("§c§l", W("title")), body: lines(join("§7", W("alive"), "§r"), camp, state), cards: true,
      entries: [{ text: join("§l", gangName(wanted), "§r"), info: lines(join("§6", W("reward"), "§r:"), money(wanted.reward), wanted.loot > 0 && join("§6", W("loot"), "§r: ", money(wanted.loot)), stamp && lines("", join(color, "§l", W(`stamp.${stamp}`), "§r"))), icon: portrait(wanted.face), run: () => undefined }],
    });
  }
  return list(player, {
    title: join("§c§l", W("title")), body: lines(join("§l", gangName(wanted), "§r"), join("§7", W("alive"), "§r"), "", join("§6", W("reward"), "§r: ", money(wanted.reward)), wanted.loot > 0 && join("§6", W("loot"), "§r: ", money(wanted.loot)),
      camp, "", stamp && join(color, "§l", W(`stamp.${stamp}`), "§r"), state),
    entries: [{ text: t("kaw.war.close"), icon: portrait(wanted.face), run: () => undefined }],
  });
}
block("kingdomsatwar:wanted_board", {
  onPlayerInteract({ player, block: b, dimension }) {
    if (!player) return;
    const item = handOf(player);
    if (item?.typeId === RING) {
      if (turnIn(player, item)) consume(player);
      return;
    }
    sound(dimension, "item.book.page_turn", b.location, { volume: 0.8 });
    openBoard(player, dimension, b.location);
  },
});
onUse(guard("Steckbrief", ({ source, itemStack }) => {
  if (itemStack.typeId === POSTER && source.typeId === "minecraft:player") soon(() => openPoster(source, itemStack), "Steckbrief");
}));
