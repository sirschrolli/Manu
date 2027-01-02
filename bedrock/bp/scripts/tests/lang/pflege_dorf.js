// Jedes Dorf einmal auf dem Server: Stehen alle Häuser Block für Block da, und fällt nichts ab? (siehe pflege.js; dauert gut zehn Minuten)
import { probe } from "../lib/probe.js";
import { verify, villages } from "../lib/verify.js";

const PART = 12, all = villages();
for (let i = 0; i < all.length; i += PART) {
  probe(`pflege Dörfer ab ${all[i].join("/")}`, async scene => void await verify(all.slice(i, i + PART), scene, 116), { seconds: 400 });
}
