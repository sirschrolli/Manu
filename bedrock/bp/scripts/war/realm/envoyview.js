// Das Fenster des Gesandten, wie es in Java aussieht (client/army/EnvoyScreen): links er selbst im Bilderrahmen und das Wappen seines Reichs, rechts Reich, Herrscher, Stärke und Schwäche, wie man
// zueinander steht, und jedes Angebot mit seinem Knopf. Gemalt in tools/kaw/boards_court.py; die Liste für Finger und einfache Fenster und alles, was geschieht: envoy.js.
import { ART, board, coins } from "../../core/board.js";
import { total as purse } from "../../core/coins.js";
import { join, lines, t } from "../../core/text.js";
import { losses, standing } from "./diplomacy.js";
import { parolesOf } from "./parole.js";
import { colored, fullName, ruler, shortName, trait } from "./realms.js";
import { pactIf, prisonersIf } from "./state.js";
import { liveryOf } from "./warriors.js";

const E = (id, ...args) => t(`gui.kingdomsatwar.envoy.${id}`, ...args);
const TONE = { war: "§4", trade: "§2", alliance: "§2" };

/** `offers`: was er anbietet (diplomacy.js `options`), `icons`: Angebot -> Bild, `accept(offer)`: { ok, text }, `again(note)`: zeigt das Fenster neu. */
export function showEnvoy(player, realm, { offers, icons, accept, again, note }) {
  const state = standing(realm, player.id), pact = pactIf(realm.id, player.id), tribute = pact?.tributary ? join(" · ", E("situation.tributary")) : "";
  const slots = {
    kopfbild: { icon: realm.icon }, lage: E(`standing.${state}`), figur: { icon: `${ART}figur/gesandter_${liveryOf(realm)}` }, wappen: { icon: realm.icon },
    reich: join("§l", colored(realm, join("§l", fullName(realm)))), herr: E("ruler", ruler(realm)), art: join("§2", trait(realm.strength), "§8 · §4", trait(realm.weakness)),
    stand: join(TONE[state] ?? "", state === "war" ? E("situation.war", Math.round(losses(realm) * 100)) : join(E(`situation.${state}`), tribute)),
    boerse: coins(purse(player)), haft: E("prisoners", prisonersIf(realm.id, player.id).length, parolesOf(player, realm).length), meldung: note && { text: note.text, look: note.ok ? 0 : 4 }, nichts: !offers.length && E("nothing"),
  };
  offers.forEach(({ offer, price, ok, note: more }, i) => {
    const gain = price < 0 ? E("receive", coins(-price)) : undefined, hint = more && join(ok ? "§7" : "§c", more);
    Object.assign(slots, {
      [`angebot${i}`]: { text: join(ok ? "§l" : "§8§l", E(`offer.${offer}`)), icon: icons[offer] }, [`notiz${i}`]: join(ok ? "" : "§4", ...(gain && more ? [gain, " · ", more] : [gain ?? more ?? ""])),
      [`tun${i}`]: { text: join(E(`do.${offer}`), price > 0 ? join(" ", coins(price)) : ""), look: ok ? 0 : 4 }, [`tun${i}_tipp`]: { text: lines(E(`offer.${offer}.desc`), hint), run: ok ? () => again(accept(offer)) : undefined },
    });
  });
  return board(player, "gesandter", { title: E("title.realm", shortName(realm)), again: () => again(), slots });
}
