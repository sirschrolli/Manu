// Spielleiter: „Standard-Bauwerke in der Nähe“. Welten, die es schon länger gibt, haben noch Minecrafts Dörfer, Tempel und Wracks – in neuem Land entstehen
// keine mehr. Hier sieht man, was davon wirklich in der Nähe steht, was beim Abtragen verschwände und was bleibt. Nach einer Rückfrage geht es los, und das
// Land heilt (world/oldworld.js). Wo ein Dorf stand, kann danach eines von uns entstehen (world/instead.js). Von allein geschieht nichts.
import { adminEntry, openAdmin } from "../core/admin.js";
import { confirm, list } from "../core/menu.js";
import { actionbar, join, lines, t, tell } from "../core/text.js";
import { report } from "../core/time.js";
import { bearing, roundish } from "../story/chapters.js";
import { instead } from "../world/instead.js";
import { NotNow } from "../world/load.js";
import { raze, search, survey } from "../world/oldworld.js";

const RADIUS = 300;
const a = (key, ...args) => t(`kaw.alt.${key}`, ...args);
const nameOf = kind => a(`kind.${kind}`);
/** Es wird immer nur eines auf einmal angesehen oder abgetragen. */
let busy = false;

/** Zeigt, wie weit es ist – höchstens einmal je Prozent-Zehner, damit nichts flackert. */
function progress(player, what) {
  let last = -1;
  return share => {
    const now = Math.floor(share * 10) * 10;
    if (now === last || !player.isValid) return;
    last = now;
    actionbar(player, what, ` ${now} %`);
  };
}
async function alone(player, run) {
  if (busy) return tell(player, a("busy"));
  busy = true;
  try {
    return await run();
  } catch (error) {
    if (!(error instanceof NotNow)) report("Standard-Bauwerke", error);
    tell(player, a("later"));
  } finally {
    busy = false;
  }
  return undefined;
}

async function open(player) {
  const found = await alone(player, () => {
    tell(player, a("search"));
    return search(player.dimension, player.location, RADIUS, progress(player, a("search.short")));
  });
  if (!found || !player.isValid) return;
  if (!found.length) return void tell(player, a("none", RADIUS));
  const entries = found.map(one => {
    const { distance, here, direction } = bearing(player.location, one, 24);
    return { text: nameOf(one.kind), info: here ? a("here") : a("where", roundish(distance), t(`direction.kingdomsatwar.${direction}`)), run: () => look(player, one) };
  });
  await list(player, { title: a("title"), body: a("body"), entries: [...entries, { text: t("kaw.admin.back"), run: openAdmin }] });
}

/** Sieht sich eines genau an, sagt, was verschwindet und was bleibt, und fragt. */
async function look(player, found) {
  const { dimension } = player, name = nameOf(found.kind), plan = await alone(player, () => survey(dimension, found, progress(player, join(a("look"), " "))));
  if (!plan || !player.isValid) return;
  if (!plan.houses && found.kind === "village") return void tell(player, a("unknown"));
  const warnings = [
    plan.foreign > 0 && a("warn.foreign", plan.foreign), plan.full.length > 0 && a("warn.full", plan.full.length),
    plan.sleepers.length > 0 && a(found.kind === "village" ? "warn.sleep" : "warn.sleep.single", plan.sleepers.join(", ")), !["village", "portal"].includes(found.kind) && a("warn.single"),
  ].filter(Boolean);
  const body = lines(
    found.kind === "village" ? a("goes.village", plan.houses, plan.paths) : found.kind === "portal" ? a("goes.portal") : a("goes.single", plan.cells.length),
    ...(plan.folk ? [a("folk", plan.folk)] : []), a("heals"), "", found.kind === "village" ? a("safe") : a("safe.single"), ...(warnings.length ? ["", a("warn"), ...warnings] : []),
  );
  if (!(await confirm(player, { title: a("ask", name), body, yes: a("yes"), no: a("no") }))) return;
  const gone = await alone(player, () => raze(dimension, plan, progress(player, join(a("work"), " "))));
  if (gone === undefined || !player.isValid) return;
  tell(player, gone ? a("done", name) : a("nothing"));
  if (gone && found.kind === "village") await offer(player, dimension, found);
}

/** Wo das alte Dorf stand, kann eines von uns entstehen. */
async function offer(player, dimension, { x, z }) {
  if (!(await confirm(player, { title: a("ours"), body: a("ours.body"), yes: a("ours.yes"), no: a("ours.no") }))) return;
  const place = await alone(player, () => {
    tell(player, a("ours.work"));
    return instead(dimension, { x, z });
  });
  if (place && player.isValid) tell(player, a(place === "built" ? "ours.built" : place === "none" ? "ours.none" : "ours.done"));
}

adminEntry({ order: 22, text: a("title"), icon: "textures/kaw/item/draconium_warhammer", show: player => ["minecraft:overworld", "minecraft:nether"].includes(player.dimension.id), run: open });
