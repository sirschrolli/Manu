// Der Bauplan in der Hand: Ein Rahmen steht immer vor dem Spieler, nie um ihn herum. Antippen hält ihn fest und öffnet das Fenster „Hier bauen“;
// Ducken + Antippen dreht ihn (beim Burgplan: nächster Baustein). Alles geht am Handy mit einem Finger.
import { ItemStack, system, world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { handy } from "../core/handy.js";
import { nameOf as blockName } from "../core/icons.js";
import { drawn, form, list, turnsOf } from "../core/menu.js";
import { onUse } from "../core/press.js";
import { lookedAt } from "../core/ray.js";
import { actionbar, join, lines, t, tell } from "../core/text.js";
import { every, guard, report } from "../core/time.js";
import { artOf } from "./planart.js";
import { bounds, customPlans, designs, drawingOf, nextDesign, planOf, sketchOf, spot } from "./plans.js";
import { buildPrice, buildingName, check, costLine, costs, groundAt, nameOf, place, placeSite, snap } from "./sites.js";
import { showEdge } from "./edge.js";
import { BAD, EVERY, GOLD, GREEN, LABEL, WARN, arrow, frame, label, sheet } from "./ink.js";
import { unsign } from "./signs.js";
import { dimensionOf, managedAt } from "./state.js";
import { stock } from "./storage.js";
import { BUILDINGS, materialName } from "./types.js";

export const BLUEPRINT = "kingdomsatwar:blueprint";
/** Ein selbst gezeichneter ist blau, wie in Java (tools/kaw/landmap.py: own_blueprint). */
export const OWN_BLUEPRINT = "kingdomsatwar:blueprint_custom";
const isPaper = id => id === BLUEPRINT || id === OWN_BLUEPRINT;
const PINNED = 1200;                                                      // so lange bleibt ein festgehaltener Rahmen (Ticks)

const PRECIOUS = 4;
/** Was an einem Bauplan steht (BlueprintItem.appendHoverText): der wievielte Entwurf es ist, Preis, Größe, Betten, Baustoffe – und wie man ihn gebraucht. Was der
 *  Bau taugt, erzählt das Fenster „Bauen“; für die Beschreibung eines Gegenstands ist es zu lang. */
function words(type, d, custom) {
  const b = { type, d, plan: custom }, plan = planOf(b), [x0, y0, z0, x1, y1, z1] = plan.box, all = custom ? [] : designs(type), castle = type === "castle", needs = costs(b), out = [join("§r§6", nameOf(b))];
  const B = (id, ...args) => t(`item.kingdomsatwar.blueprint.${id}`, ...args), beds = custom ? plan.beds?.length : BUILDINGS[type].beds;
  if (custom && plan.by) out.push(join("§e", B("custom.by", plan.by)));
  else if (!custom && all.length > 1) out.push(join("§e", B(castle ? "castle.design" : "design", t(`building.kingdomsatwar.${type}.design.${d}`), all.indexOf(d) + 1, all.length)));
  out.push(join("§7", custom ? B("custom.size", x1 - x0 + 1, y1 - Math.max(0, y0) + 1, z1 - z0 + 1, plan.blocks ?? plan.n ?? 0) : B("size", x1 - x0 + 1, z1 - z0 + 1)));
  out.push(join("§7", costLine(custom ? plan.price : BUILDINGS[type].price)));
  if (beds) out.push(join("§7", B("beds", beds)));
  if (needs.some(Boolean)) out.push(join("§7", B("materials", ...needs)));
  const goods = [...(custom && plan.precious || [])].sort((p, q) => q[1] - p[1]);
  for (const [id, n] of goods.slice(0, PRECIOUS)) out.push(join("§3", B("custom.precious", n, blockName(id))));
  if (goods.length > PRECIOUS) out.push(join("§3", B("custom.more_precious", goods.length - PRECIOUS)));
  out.push(join("§8", t("kaw.town.plan.use")));
  if (castle) out.push(join("§8", B("castle.grid")));
  out.push(join("§8", B(castle ? "castle.next" : "turn")));
  return out;
}
/** Ein Bauplan als Gegenstand. */
export function blueprint(type, d, custom) {
  const stack = new ItemStack(custom ? OWN_BLUEPRINT : BLUEPRINT);
  stack.setDynamicProperty("kaw:type", type);
  stack.setDynamicProperty("kaw:design", d);
  if (custom) stack.setDynamicProperty("kaw:plan", custom);
  stack.setLore(words(type, d, custom));
  return stack;
}
/** Ein eigener Plan, gezeichnet, als er noch aussah wie jeder andere: jetzt auf blauem Papier, gedreht wie zuvor. */
function renew(slot, { type, d, turn, plan: custom }) {
  const stack = blueprint(type, d, custom);
  if (turn) stack.setDynamicProperty("kaw:turn", turn);
  stack.amount = slot.amount;
  slot.setItem(stack);
}
/** Der nächste Baustein, ein anderer Entwurf: Auch die Beschreibung ist dann eine andere. */
function redraw(slot, type, d) {
  slot.setDynamicProperty("kaw:design", d);
  slot.setLore(words(type, d));
}

/** Was in einem Bauplan steht: { type, d, r, plan } (r: vom Spieler gedreht). */
function read(stack) {
  const type = stack.getDynamicProperty("kaw:type") ?? "house";
  if (type !== "custom" && !BUILDINGS[type]) return undefined;
  return { type, d: stack.getDynamicProperty("kaw:design") ?? designs(type)[0], turn: stack.getDynamicProperty("kaw:turn") ?? 0, plan: stack.getDynamicProperty("kaw:plan") };
}
const slotOf = player => player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand");
const held = player => {
  const slot = slotOf(player);
  return slot?.hasItem() && isPaper(slot.typeId) ? slot : undefined;
};

// ------------------------------------------------------------------------------------------------ Wohin?
/** Blickrichtung in Vierteln: 0 Norden, 1 Osten, 2 Süden, 3 Westen. */
const quarter = player => (Math.round(player.getRotation().y / 90) + 2) & 3;
const AHEAD = [[0, -1], [1, 0], [0, 1], [-1, 0]];

/** Schiebt den Bau so, dass sein Rahmen vor dem Spieler beginnt – ab dem angetippten Block, aber nie näher als eine Armlänge. */
export function inFront(b, at, facing, viewer) {
  b.at = [...at];
  const box = bounds(b), midX = Math.floor((box.x0 + box.x1) / 2), midZ = Math.floor((box.z0 + box.z1) / 2);
  if (facing === 0) return [at[0] + at[0] - midX, at[1], at[2] + Math.min(at[2], Math.floor(viewer.z - 0.31) - 1) - box.z1];
  if (facing === 2) return [at[0] + at[0] - midX, at[1], at[2] + Math.max(at[2], Math.floor(viewer.z + 0.31) + 1) - box.z0];
  if (facing === 3) return [at[0] + Math.min(at[0], Math.floor(viewer.x - 0.31) - 1) - box.x1, at[1], at[2] + at[2] - midZ];
  return [at[0] + Math.max(at[0], Math.floor(viewer.x + 0.31) + 1) - box.x0, at[1], at[2] + at[2] - midZ];
}

/** Der Bau, wie er gerade stünde: vor dem Spieler, der Eingang zu ihm. `hit`: { block, face } – sonst zählt, wohin er schaut. */
function aim(player, paper, hit) {
  const facing = quarter(player), p = player.location;
  // die Tür zeigt zum Spieler: Schaut er nach Norden, zeigt sie nach Süden (zwei Vierteldrehungen)
  const b = { type: paper.type, d: paper.d, plan: paper.plan, r: (facing + 2 + paper.turn) & 3, at: [0, 0, 0] };
  hit ??= lookedAt(player, 24);
  let at;
  if (hit) {
    const { x, y, z } = hit.block.location, step = { Up: [0, 1, 0], Down: [0, -1, 0], North: [0, 0, -1], South: [0, 0, 1], East: [1, 0, 0], West: [-1, 0, 0] }[hit.face] ?? [0, 1, 0];
    at = [x + step[0], y + step[1], z + step[2]];
  } else {
    const [dx, dz] = AHEAD[facing], x = Math.floor(p.x + dx * 6), z = Math.floor(p.z + dz * 6);
    at = [x, groundAt(player.dimension, x, z)?.y ?? Math.floor(p.y), z];
    if (Math.abs(at[1] - p.y) > 12) at[1] = Math.floor(p.y);
  }
  if (paper.type === "castle") {
    const town = managedAt(player.id, player.dimension.id, { x: at[0], y: at[1], z: at[2] });
    return town ? Object.assign(b, snap(town, b.d, at, p)) : Object.assign(b, { at });
  }
  b.at = inFront(b, at, facing, p);
  return b;
}
/** Umschlösse der festgehaltene Rahmen den Spieler (gedreht, ein größerer Entwurf), rückt er so weit vor ihn, wie es nötig ist. */
export function clearOf(player, b) {
  const box = bounds(b), p = player.location, near = 0.31, facing = quarter(player);
  if (p.x + near < box.x0 || p.x - near > box.x1 + 1 || p.z + near < box.z0 || p.z - near > box.z1 + 1) return b;
  const [x, y, z] = b.at;
  if (facing === 0) return { ...b, at: [x, y, z + Math.floor(p.z - near) - 1 - box.z1] };
  if (facing === 2) return { ...b, at: [x, y, z + Math.floor(p.z + near) + 1 - box.z0] };
  if (facing === 3) return { ...b, at: [x + Math.floor(p.x - near) - 1 - box.x1, y, z] };
  return { ...b, at: [x + Math.floor(p.x + near) + 1 - box.x0, y, z] };
}

// ------------------------------------------------------------------------------------------------ Der Rahmen
/** Zeichnet, wo der Bau stünde: goldene Kanten (rote, wenn es hier nicht geht), der Boden getönt, ein grüner Pfeil von draußen auf die Tür zu, darüber der Name. */
export function show(player, b, result) {
  const box = bounds(b), y = b.at[1], good = result === "placed", color = good ? GOLD : BAD;
  const low = { x: box.x0 - 0.01, y: Math.max(box.y0, y) + 0.03, z: box.z0 - 0.01 }, high = { x: box.x1 + 1.01, y: box.y1 + 1.01, z: box.z1 + 1.01 };
  frame(player, low, high, color);
  sheet(player, low, high, y + 0.04, color, good ? 0.17 : 0.23);
  const { door } = planOf(b);
  if (door) {
    const at = spot(b, door), [a, c] = [spot(b, [0, 0, 0]), spot(b, [0, 0, -1])], out = r => ({ x: at.x + 0.5 + (c.x - a.x) * r, y: at.y + 0.3, z: at.z + 0.5 + (c.z - a.z) * r });
    arrow(player, out(2.2), out(-0.4), GREEN);
  }
  const top = { x: (low.x + high.x) / 2, y: high.y + 0.7, z: (low.z + high.z) / 2 }, over = result === "outside";
  if (over) top.y += 0.42 * label(player, "over", top, t("gui.kingdomsatwar.town.edge_over"), WARN, 0.42);
  else unsign(`over ${player.id}`);
  label(player, "plan", top, nameOf(b), LABEL, 0.55);
}
/** Er hat den Plan weggelegt. */
const hide = player => ["over", "plan", "edge"].forEach(name => unsign(`${name} ${player.id}`));

// ------------------------------------------------------------------------------------------------ Je Spieler
/** Spieler -> { b, pinned, until, result, checked, tapped } */
const views = new Map();
export const viewOf = player => views.get(player.id);

every(EVERY, () => {
  for (const player of everyone()) {
    if (!player.isValid) continue;
    const slot = held(player), view = views.get(player.id);
    if (!slot) {
      if (view) hide(player);
      if (view && !view.pinned || view?.until < system.currentTick) views.delete(player.id);
      continue;
    }
    const paper = read(slot);
    if (!paper || paper.type === "custom" && !customPlans.find(paper.plan)) continue;
    if (paper.plan && slot.typeId === BLUEPRINT) renew(slot, paper);
    look(player, paper);
  }
}, "Bauplan zeigen");

function look(player, paper) {
  const now = system.currentTick;
  let view = views.get(player.id);
  if (!view || view.pinned && (view.until < now || view.type !== paper.type)) views.set(player.id, (view = { type: paper.type }));
  if (!view.pinned) view.b = aim(player, paper);
  const spotKey = JSON.stringify(view.b);
  if (view.key !== spotKey && now - (view.checked ?? 0) >= 10 || now - (view.checked ?? 0) >= 60) {
    view.key = spotKey;
    view.checked = now;
    view.result = judge(player, view.b, true);
  }
  show(player, view.b, view.result);
  if (now - (view.drawn ?? 0) >= 10) {
    view.drawn = now;
    // … und rings um die Siedlung, wie weit man bauen darf
    const town = townFor(player, view.b);
    if (town && dimensionOf(town)?.id === player.dimension.id) showEdge(player, town);
    if (now - (view.tapped ?? 0) > 30) {
      const hint = view.pinned ? "kaw.town.plan.pinned" : paper.type === "castle" ? "kaw.town.plan.hint_castle" : "kaw.town.plan.hint";
      actionbar(player, "§6", nameOf(view.b), ":§r ", view.result === "placed" ? "" : join("§c", place(view.result), "§r "), "§7", t(hint));
    }
  }
}

/** Die Siedlung, in der er hier bauen würde. */
const townFor = (player, b) => managedAt(player.id, player.dimension.id, { x: b.at[0], y: b.at[1], z: b.at[2] });
function judge(player, b, quick) {
  const town = townFor(player, b);
  return town ? check(town, b, player.dimension, { quick }) : "no_town";
}

/** Angetippt: Rahmen festhalten und fragen. */
function tap(player, hit) {
  const slot = held(player), now = system.currentTick;
  if (!slot) return;
  const paper = read(slot);
  if (!paper) return;
  let view = views.get(player.id);
  if (view?.tapped > now - 6) return;                                     // ein Fingertipp löst zwei Ereignisse aus
  if (!view) views.set(player.id, (view = { type: paper.type }));
  view.tapped = now;
  if (player.isSneaking) return turn(player, slot, paper, view);
  if (!view.pinned) {
    view.b = aim(player, paper, hit);
    view.pinned = true;
  }
  view.until = now + PINNED;
  view.result = judge(player, view.b, false);
  ask(player, view).catch(error => report("Bauplan", error));
}

function turn(player, slot, paper, view) {
  player.playSound("item.book.page_turn");
  if (paper.type === "castle") {
    const d = nextDesign("castle", paper.d);
    redraw(slot, "castle", d);
    view.pinned = false;
    return actionbar(player, "§6", t("item.kingdomsatwar.blueprint.castle.piece", nameOf({ type: "castle", d })));
  }
  if (view.pinned) return spin(player, view);
  slot.setDynamicProperty("kaw:turn", (paper.turn + 1) & 3);
  view.key = undefined;
}

/** Dreht den festgehaltenen Rahmen um seine Mitte. */
function spin(player, view) {
  const before = bounds(view.b);
  view.b = { ...view.b, r: (view.b.r + 1) & 3 };
  const after = bounds(view.b);
  view.b.at = [view.b.at[0] + Math.round((before.x0 + before.x1 - after.x0 - after.x1) / 2), view.b.at[1], view.b.at[2] + Math.round((before.z0 + before.z1 - after.z0 - after.z1) / 2)];
  view.b = clearOf(player, view.b);
  view.key = undefined;
}

async function ask(player, view) {
  const chart = view.b.plan && drawn(player) && await artOf(view.b.plan, () => planOf(view.b));
  const { b } = view, town = townFor(player, b), box = bounds(b), need = costs(b), have = town ? stock(town) : [0, 0, 0];
  const good = view.result === "placed", all = b.plan || b.type === "castle" ? [] : designs(b.type), picture = drawingOf(b), leafed = drawn(player) && !!picture && all.length > 0;
  const verdict = good ? join("§2", t("kaw.town.plan.fits"), "§r") : join("§4", place(view.result), "§r"), about = !b.plan && t(`building.kingdomsatwar.${b.type}.description`);
  // neben der Zeichnung steht das Urteil bei den Zahlen unter den Knöpfen, sonst ganz oben
  const told = leafed ? [join("§l", t(`building.kingdomsatwar.${b.type}.design.${b.d}`), "§r"), about] : [verdict, about && "", about];
  const facts = [leafed && verdict, t("item.kingdomsatwar.blueprint.size", box.x1 - box.x0 + 1, box.z1 - box.z0 + 1)];
  if (town) facts.push(costLine(buildPrice(town, b, player)));
  if (need.some(Boolean)) facts.push(join(t("gui.kingdomsatwar.town.build.materials"), ...need.flatMap((n, m) => (n ? ["\n  ", have[m] >= n ? "§2" : "§4", t("gui.kingdomsatwar.town.build.material", n, materialName(m), have[m]), "§r"] : []))));
  await list(player, {
    title: nameOf(b),
    body: lines(...told), facts: lines(...facts),
    page: chart ? "blueprint" : "plan", chart, picture, turns: leafed && turnsOf(player, all.indexOf(b.d), all.length, to => () => leaf(player, view, all[to])),
    entries: [
      good && { text: join("§l", t("kaw.town.plan.build")), icon: "textures/items/iron_shovel", run: () => build(player, view) },
      { text: t("kaw.town.plan.rotate"), icon: "textures/ui/refresh_light", run: () => {
        if (b.type === "castle") return again(player, view);
        spin(player, view);
        return again(player, view);
      } },
      b.type !== "castle" && { text: t("kaw.town.plan.move"), icon: "textures/ui/icon_expand", run: () => move(player, view) },
      all.length > 1 && !leafed && { text: t("kaw.town.plan.design"), info: t(`building.kingdomsatwar.${b.type}.design.${b.d}`), icon: sketchOf(b) ?? BUILDINGS[b.type].icon, run: () => choose(player, view, all) },
      { text: t("kaw.town.plan.release"), icon: "textures/ui/cancel", run: () => {
        views.delete(player.id);
      } },
    ],
  });
}
/** Ein anderer Entwurf an derselben Stelle. */
function swap(player, view, d) {
  view.b = clearOf(player, { ...view.b, d });
  const slot = held(player);
  if (slot) redraw(slot, view.b.type, d);
}
/** Blättert zum nächsten Entwurf: Der Rahmen in der Welt geht mit, das Fenster bleibt offen. */
function leaf(player, view, d) {
  swap(player, view, d);
  Object.assign(view, { key: undefined, until: system.currentTick + PINNED, result: judge(player, view.b, false) });
  return ask(player, view);
}
/** Zeigt kurz den Rahmen, dann geht das Fenster wieder auf. */
async function again(player, view) {
  view.key = undefined;
  view.until = system.currentTick + PINNED;
  view.result = judge(player, view.b, false);
  view.tapped = system.currentTick;
  actionbar(player, "§7", t("kaw.town.plan.pinned"));
}

async function move(player, view) {
  const values = await form(player, {
    title: t("kaw.town.plan.move"),
    submit: t("kaw.town.plan.show"),
    fields: [
      { type: "slider", label: t("kaw.town.plan.sideways"), min: -16, max: 16, value: 0 },
      { type: "slider", label: t("kaw.town.plan.forward"), min: -16, max: 16, value: 0 },
      { type: "slider", label: t("kaw.town.plan.up"), min: -6, max: 6, value: 0 },
    ],
  });
  if (!values) return;
  const [side, ahead, up] = values, q = quarter(player), [fx, fz] = AHEAD[q], [sx, sz] = AHEAD[(q + 1) & 3];
  view.b = { ...view.b, at: [view.b.at[0] + sx * side + fx * ahead, view.b.at[1] + up, view.b.at[2] + sz * side + fz * ahead] };
  await again(player, view);
}

async function choose(player, view, all) {
  await list(player, {
    title: t("kaw.town.plan.design"),
    entries: all.map(d => ({
      text: t(`building.kingdomsatwar.${view.b.type}.design.${d}`),
      icon: sketchOf({ type: view.b.type, d }) ?? BUILDINGS[view.b.type].icon,
      run: () => {
        swap(player, view, d);
        return again(player, view);
      },
    })),
  });
}

function build(player, view) {
  const result = placeSite(player, view.b), slot = held(player);
  if (result !== "placed") {
    tell(player, "§c", place(result));
    return;
  }
  views.delete(player.id);
  if (slot && player.getGameMode() !== "Creative") slot.setItem(undefined);
}

world.beforeEvents.playerInteractWithBlock.subscribe(guard("Bauplan", event => {
  const { player, itemStack, block, blockFace } = event;
  // (Türen, Truhen und das Banner gehen auch mit dem Plan in der Hand auf, wie in Java)
  if (!isPaper(itemStack?.typeId) || handy(player, block)) return;
  event.cancel = true;
  if (event.isFirstEvent) system.run(() => player.isValid && tap(player, { block, face: blockFace }));
}));
onUse(guard("Bauplan", event => {
  if (isPaper(event.itemStack.typeId)) system.run(() => event.source.isValid && tap(event.source));
}));
export { buildingName };
