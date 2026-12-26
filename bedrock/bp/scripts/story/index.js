// Die Geschichte „Das Siegel“ und alles, was dazugehört. Was andere Themen davon brauchen, geht über core/bus.js:
//   ask("may_fight", { player, id }, true)      darf er diesen Boss schon wecken? (sagt ihm sonst, was vorher zu tun ist; `quiet: true`: still)
//   ask("may_enter", { player, id }, true)      darf er den Weg in diese Welt öffnen? (`through: true`: durch ein offenes Tor darf jeder)
//   emit("moment", { player, id })              der Erzähler sagt einen Satz zu einem besonderen Augenblick (story/moments.js)
// und zuhören: on("story", ({ player, chapter }) => …), on("seal_broken", ({ center }) => …).
import { ask } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { every, report } from "../core/time.js";
import { welcome } from "./chronicle.js";
import "./admin.js";
import "./board.js";
import "./combos.js";
import "./downed.js";
import { firstSteps, scout } from "./first.js";
import "./gate.js";
import "./group.js";
import "./guide.js";
import "./locate.js";
import "./moments.js";
import "./narrator.js";
import "./primer.js";
import "./seal.js";
import "./riddle.js";
import { startSkipped } from "./start.js";
import "./waystones.js";
import "./track.js";
import { has } from "./state.js";

// Wer die Welt zum ersten Mal betritt, wird begrüßt, sobald er nicht mehr im Warteraum steht und das Intro vorbei ist
every(20, () => {
  for (const player of everyone()) {
    if (has(player, "chronicle_given")) continue;
    // (noch vor der Frage, wie er spielen will: Bis das Intro vorbei ist, steht sein erstes Dorf dann schon)
    if (!startSkipped()) scout(player).catch(error => report("Erstes Dorf", error));
    if (ask("waiting", { player })) continue;
    welcome(player);
    if (!startSkipped()) firstSteps(player);
  }
}, "Begrüßung");
