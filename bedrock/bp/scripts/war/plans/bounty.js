// Kopfgeld (Java: war/BountyHunters, seit 2.0): Wird ein Spieler den Reichen, mit denen er im Krieg liegt, zu mächtig, setzen sie einen Preis auf ihn aus. Nachts, draußen in der Wildnis,
// lauern ihm dann Meuchler und ein Schütze auf. Friede mit diesen Reichen macht dem ein Ende.
import { gameTime } from "../../core/clock.js";
import { everyone } from "../../core/everyone.js";
import { tell } from "../../core/text.js";
import { ground } from "../../story/ambush.js";
import { townHere } from "../links.js";
import { lessonOf } from "../realm/lessons.js";
import { engage, muster } from "../realm/warriors.js";
import { OVER, W, block, book$, clock, hostileTo, names, overworld, save } from "./common.js";

/** So lange (Ticks) gilt ein Kopfgeld. / So viel Zeit lassen sie ihm zwischen zwei Überfällen. */
const STANDS = 24000 * 10, PAUSE = 24000 * 2, HUNT = 3600;

/** Setzt ein Kopfgeld aus. */
export function wanted(player, realms, threat) {
  const { bounty, hunted } = book$(), now = gameTime();
  if (bounty[player.id] === undefined) hunted[player.id] = now - PAUSE / 2;
  bounty[player.id] = now + STANDS;
  save();
  tell(player, "§c", W("bounty", names(realms.map(realm => realm.id)), 10 + Math.floor(threat / 2)));
  tell(player, "§e", W("bounty.hint"));
}
export function hunt() {
  const { bounty, hunted } = book$(), now = gameTime(), hour = clock();
  for (const [id, until] of Object.entries(bounty)) {
    const player = everyone().find(p => p.id === id);
    if (!player) continue;
    const hostile = hostileTo(id);
    if (until < now || !hostile.length) {
      delete bounty[id];
      save();
      tell(player, "§a", W("bounty.over"));
      continue;
    }
    if (hour < 13500 || hour > 22000 || player.dimension.id !== OVER || ["Creative", "Spectator"].includes(player.getGameMode()) || player.isSleeping || now - (hunted[id] ?? 0) < PAUSE || Math.random() >= 1 / 12
      || !underSky(player) || townHere(player.dimension, player.location)) continue;
    if (!ambush(player, hostile[Math.floor(Math.random() * hostile.length)])) continue;
    hunted[id] = now;
    save();
  }
}
const underSky = ({ dimension, location: { x, y, z } }) => (dimension.getTopmostBlock({ x, z })?.y ?? 999) <= y + 1;
/** Sie kommen aus dem Dunkel hinter ihm. Gibt zurück, wie viele es sind. */
export function ambush(player, realm) {
  const roles = ["assassin", "assassin", lessonOf(player.id).dragons > 0.2 ? "dragonhunter" : "crossbowman"], p = player.location, behind = player.getRotation().y + 180;
  let n = 0;
  for (const role of roles) {
    let at;
    for (let tries = 0; tries < 8 && !at; tries++) {
      const a = (behind + (Math.random() - 0.5) * 90) * Math.PI / 180, r = 20 + Math.random() * 8, spot = ground(overworld(), p.x - Math.sin(a) * r, p.z + Math.cos(a) * r);
      if (spot && Math.abs(spot.y - p.y) <= 10) at = spot;
    }
    if (!at) continue;
    const f = muster(overworld(), role, realm, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { raid: "patrol", goal: block(p), hunt: { home: block(at), until: gameTime() + HUNT, prey: player.id } }, player.getRotation().y);
    if (!f) continue;
    engage(f, player, true);
    n++;
  }
  return n;
}
