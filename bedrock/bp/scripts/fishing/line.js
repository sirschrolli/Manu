// Die Schnur, vom Server aus: Er sagt dem Schwimmer, wo das Auge des Anglers ist und wo – von außen gesehen – die Spitze seiner Rute. Alles andere rechnet
// das Gerät in jedem Bild selbst (rp/entity/bobber, erzeugt von tools/kaw/line.py): in der Ich-Sicht hängt die Schnur genau dort, wo die Rute gezeichnet ist.
import { system, world } from "@minecraft/server";
import { FIRST, HAND, SNEAK, STAND, TURN } from "../data/rods.js";
import { guard } from "../core/time.js";
import { clamp } from "../core/vec.js";
import { t } from "../core/text.js";
import { DEFAULTS, OPTIONS, set, setting } from "../hero/settings.js";

/** Sichtfeld beim Angeln: "auto" (der Auswurf stellt es auf VIEW, dann passt die Schnur auf jedem Gerät) oder das eigene in Grad, wie es in den Einstellungen von Minecraft steht. */
DEFAULTS.rod_view = "auto";
const VIEWS = ["auto", 30, 35, 40, 45, 50, 55, 60, 65, 70, 75, 80, 85, 90, 95, 100, 105, 110];
OPTIONS.push({
  field: player => ({ type: "choice", label: t("handwerk.wahl.blick"), short: t("handwerk.wahl.blick.kurz"), options: VIEWS.map(view => (view === "auto" ? t("handwerk.wahl.blick.auto") : t("handwerk.wahl.blick.grad", view))), value: Math.max(0, VIEWS.indexOf(setting(player, "rod_view"))) }),
  set: (player, choice) => set(player, "rod_view", VIEWS[choice]),
});
const VIEW = 60;                                                      // so ist Minecraft für Bedrock voreingestellt: Wer nichts verstellt hat, merkt nichts davon
const EASE = { easeTime: 0.4, easeType: "InOutSine" };
/** Wessen Sichtfeld gerade verstellt ist, und zum wievielten Mal. */
const narrowed = new Map();
/** Diese Wartezeit läuft, solange die Schnur draußen ist: Daran erkennt die Rute in der Hand, dass kein Haken mehr an ihr hängt. */
const OUT = "kaw_cast";

const RAD = Math.PI / 180;
const wrap = a => ((((a + 180) % 360) + 360) % 360) - 180;
const part = v => ((v % TURN) + TURN) % TURN;
const viewOf = player => {
  const own = setting(player, "rod_view");
  return typeof own === "number" ? clamp(own, 30, 110) : VIEW;
};

/** Die Rute ist ausgeworfen. */
export function begin(cast) {
  const { player } = cast;
  cast.side = cast.hand === "Mainhand" ? 1 : -1;
  cast.body = player.getRotation().y;
  cast.told = {};
  player.startItemCooldown(OUT, 24000);
  if (setting(player, "rod_view") === "auto") {
    player.camera.setFov({ fov: VIEW, easeOptions: EASE });
    narrowed.set(player.id, (narrowed.get(player.id) ?? 0) + 1);
  }
  say(cast, "fov", viewOf(player), 0);
  tell(cast);
}
/** … und wieder eingeholt. */
export function end({ player }) {
  if (!player.isValid) return;
  player.startItemCooldown(OUT, 0);
  const round = narrowed.get(player.id);
  if (round === undefined) return;
  // sein eigenes Sichtfeld kommt sanft wieder; zur Sicherheit danach noch einmal ohne Übergang (was ohne Zahl gilt, steht nirgends)
  player.camera.setFov({ easeOptions: EASE });
  system.runTimeout(guard("Angel: Sichtfeld", () => {
    if (narrowed.get(player.id) !== round) return;                    // er hat schon wieder ausgeworfen
    narrowed.delete(player.id);
    if (player.isValid) player.camera.setFov();
  }), 12);
}
world.afterEvents.playerSpawn.subscribe(guard("Angel: Rute", ({ player, initialSpawn }) => {
  if (initialSpawn && player.getItemCooldown(OUT) > 0) player.startItemCooldown(OUT, 0);
}));

function say(cast, name, value, close) {
  if (Math.abs(value - (cast.told[name] ?? 1e9)) <= close) return;
  cast.told[name] = value;
  cast.hook.setProperty(`kingdomsatwar:${name}`, value);
}

/** Woraus er schaut: Der „Kopf“ des Spiels liegt ein Stück tiefer als die Kamera (gemessen: 1,52 über den Füßen, geduckt 1,17; die Kamera 1,62 und 1,27). */
const eyeOf = player => {
  const at = player.location;
  return { x: at.x, y: player.getHeadLocation().y + 0.1, z: at.z };
};

/** Wohin der Körper zeigt (das verrät das Spiel nicht): Wer geht, dreht sich in seine Richtung; wer steht, folgt dem Blick erst, wenn der Hals nicht weiter kann. */
export function lean(cast) {
  const { player, stood } = cast, head = player.getRotation().y, at = player.location;
  let to = cast.body;
  if (stood && (at.x - stood.x) ** 2 + (at.z - stood.z) ** 2 > 0.0025) {
    to = Math.atan2(stood.x - at.x, at.z - stood.z) / RAD;
    if (Math.abs(wrap(head - to)) > 95) to += 180;                    // rückwärts
  }
  cast.stood = at;
  cast.body = wrap(cast.body + wrap(to - cast.body) * 0.3);
  const off = wrap(head - cast.body);
  if (Math.abs(off) > 50) cast.body = wrap(cast.body + off - Math.sign(off) * 50);
}

/** Die Spitze von außen, vom Auge aus (in Blöcken der Welt). */
function outside(cast, eye) {
  const { player, side } = cast, feet = player.location, [right, up, ahead] = player.isSneaking ? SNEAK : STAND, s = Math.sin(cast.body * RAD), c = Math.cos(cast.body * RAD);
  return { x: feet.x - c * right * side - s * ahead - eye.x, y: feet.y + up - eye.y, z: feet.z - s * right * side + c * ahead - eye.z };
}
/** Die Spitze in der Ich-Sicht, vom Auge aus. */
function inside(cast) {
  const { player, side } = cast, turn = player.getRotation(), [right, up, deep] = FIRST, k = Math.tan(viewOf(player) * RAD / 2) / Math.tan(HAND * RAD / 2);
  const sy = Math.sin(turn.y * RAD), cy = Math.cos(turn.y * RAD), sp = Math.sin(turn.x * RAD), cp = Math.cos(turn.x * RAD), r = right * k * side, u = up * k;
  return { x: deep * (-sy * cp - cy * r - sy * sp * u), y: deep * (-sp + cp * u), z: deep * (cy * cp - sy * r + cy * sp * u) };
}
/** Ungefähr da ist die Spitze für alle zugleich: Hier fliegt der Schwimmer los, und hierhin kommt er zurück. */
export function tipOf(cast) {
  const eye = eyeOf(cast.player), a = outside(cast, eye), b = inside(cast);
  return { x: eye.x + (a.x + b.x) / 2, y: eye.y + (a.y + b.y) / 2, z: eye.z + (a.z + b.z) / 2 };
}

/** Was das Gerät wissen muss. Wer still steht, schickt nichts. */
export function tell(cast) {
  const { player, hook, side } = cast, eye = eyeOf(player), tip = outside(cast, eye);
  for (const k of ["x", "y", "z"]) {
    say(cast, `eye_${k}`, part(eye[k]), 0.004);
    say(cast, `tip_${k}`, clamp(tip[k], -8, 8), 0.02);
  }
  // dasselbe noch einmal als Richtung vom Schwimmer aus – für Geräte, die nicht sagen, wo er ist
  const at = hook.location, d = { x: eye.x + tip.x - at.x, y: eye.y + tip.y - at.y - 0.22, z: eye.z + tip.z - at.z }, long = Math.max(0.01, Math.hypot(d.x, d.y, d.z));
  say(cast, "line_yaw", clamp(Math.atan2(-d.x, d.z) / RAD, -180, 180), 0.3);
  say(cast, "line_pitch", clamp(-Math.asin(clamp(d.y / long, -1, 1)) / RAD, -90, 90), 0.3);
  say(cast, "line_len", Math.min(63, long), 0.05);
  // nur bei ihm selbst; mehrmals, falls sein Gerät den Schwimmer beim ersten Mal noch nicht kennt
  if ([2, 6, 20].includes(cast.ticks) || cast.ticks % 200 === 0) player.setPropertyOverrideForEntity(hook, "kingdomsatwar:mine", side);
}
