// Jede Spielart jedes Bauwerks einmal auf dem Server, Block für Block mit ihren Kacheln verglichen (siehe pflege.js; dauert eine halbe Stunde). Die Burgen prüft
// pflege.js; Spiegelhalle und Hort des Weltenfressers sind breiter als das geladene Feld, beide baut die Probe ihres Bosses.
import { probe } from "../lib/probe.js";
import { everything, verify } from "../lib/verify.js";

const PART = 60, all = everything().filter(([kind]) => !/^(realm_castle|mirror_hall|world_eater_hoard)$/.test(kind));
for (let i = 0; i < all.length; i += PART) {
  probe(`pflege alle ab ${all[i][0]}`, async scene => void await verify(all.slice(i, i + PART), scene), { seconds: 400 });
}
