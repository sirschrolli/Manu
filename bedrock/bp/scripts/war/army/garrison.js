// Garnison und Schlachtzug: Angeworbene ziehen in die Siedlung ihres Herrn und gehen vor der Kaserne (oder am Stadtbanner) Streife, bis er sie am
// Feldherrentisch auf einen Schlachtzug mitnimmt. Danach schickt er sie am Tisch oder mit dem Kommandostab heim.
import { actionbar, t } from "../../core/text.js";
import { every } from "../../core/time.js";
import { standNear } from "../../core/walk.js";
import { allTowns, offerGarrison, townAwake, townBuildings, townContains, townDimension, townOf, townSpot } from "../links.js";
import { everyFighter } from "../fighter.js";
import { bodyOfMan, embody, fetch, order, salute, troops } from "./men.js";
import { setTarget } from "./brain.js";
import { menOf, save } from "./roster.js";
import { COMMAND, FOLLOW, PATROL } from "./types.js";

/** Weiter weg als so viele Blöcke: Er reist sofort hin. */
const TRAVEL = 64;

/** Sein Posten in der Garnison: vor dem Tor einer Kaserne – oder am Stadtbanner; jeder ein wenig anders. */
export function postIn(town, me) {
  const dimension = townDimension(town), houses = townBuildings(town, "barracks"), n = me.n ?? 0;
  let at;
  if (houses.length) {
    const house = houses[n % houses.length], door = townSpot(house, "door") ?? townSpot(house, "work"), side = n % 5 - 2;
    if (door) at = { x: door.x + side, y: door.y, z: door.z + (n % 3 - 1) };
  }
  if (!at) {
    let dx = n * 5 % 7 - 3, dz = n * 3 % 7 - 3;
    if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) dx = dx < 0 ? -2 : 2;     // nicht aufs Banner
    at = { x: town.banner[0] + dx, y: town.banner[1], z: town.banner[2] + dz };
  }
  let spot;
  try {
    spot = standNear(dimension, at, { to: 4, up: 3, down: 3 });
  } catch {
    // nicht geladen
  }
  return spot ?? at;
}

/** Schickt ihn heim in die Garnison; gibt die Siedlung zurück oder nichts, wenn es keine gibt. */
export function station(f) {
  const { me } = f, town = townOf(me.o);
  if (!town) return undefined;
  const post = postIn(town, me), home = townDimension(town), p = f.entity.location;
  me.ca = false;
  order(f, PATROL, post);
  if (f.entity.dimension.id !== home.id || Math.hypot(p.x - post.x, p.z - post.z) > TRAVEL) {
    if (home.isChunkLoaded(post)) fetch(me, home, post);
    else {
      // die Siedlung schläft: Er wartet als Eintrag, bis sie wieder wach ist
      me.at = [Math.floor(post.x), Math.floor(post.y), Math.floor(post.z)];
      me.d = home.id;
      f.dead = true;
      if (f.mount?.isValid) f.mount.remove();
      me.sw = !!f.type.mounted;
      delete me.e;
      f.entity.remove();
    }
  }
  save();
  return town;
}

/** Wer als Eintrag in einer Siedlung wartet, steht wieder da, sobald sie geladen ist (zwei je Sekunde). */
export function wake(town) {
  const home = townDimension(town);
  let left = 2;
  for (const rider of [town.owner, ...town.rulers.map(r => r.id)]) {
    for (const me of menOf(rider)) {
      if (me.ca || me.e || !me.p || me.d !== home.id || bodyOfMan(me)) continue;
      const at = { x: me.p[0] + 0.5, y: me.p[1], z: me.p[2] + 0.5 };
      if (!home.isChunkLoaded(at) || !left--) return;
      embody(me, home, standNear(home, at, { to: 4 }) ?? at);
    }
  }
}

every(20, () => {
  for (const town of allTowns()) if (town.up && townAwake(town)) wake(town);
}, "Garnison");

/** Auf einen Schlachtzug: Alle folgen. */
export function march(men) {
  const list = men.filter(f => !f.me.ca);
  for (const f of list) {
    f.me.ca = true;
    order(f, FOLLOW);
    salute(f);
  }
  return list.length ? "marched" : "no_soldiers";
}
export function returnHome(player, men) {
  if (!townOf(player.id)) return "no_town";
  const list = men.filter(f => f.me.ca);
  list.forEach(station);
  return list.length ? "returned" : "no_soldiers";
}
/** Mit dem Kommandostab: alle in Rufweite kehren heim. */
export function sendHome(player, list = troops(player.id, player.dimension, player.location, COMMAND)) {
  const town = townOf(player.id);
  if (!town) {
    actionbar(player, "§c", t("message.kingdomsatwar.garrison.no_town"));
    return 0;
  }
  const sent = list.filter(station).length;
  actionbar(player, "§6", t("message.kingdomsatwar.garrison.sent_home", sent, town.name));
  return sent;
}

/** Soldaten, die gerade in dieser Siedlung stehen (sie essen dort mit). */
export const garrisonOf = town => [...everyFighter()].filter(f => f.me?.n && !f.me.ca && f.entity.isValid && townContains(town, f.entity.dimension.id, f.entity.location));
offerGarrison(town => garrisonOf(town).length, (town, attacker) => {
  for (const f of garrisonOf(town)) if (!f.target) setTarget(f, attacker);
});
