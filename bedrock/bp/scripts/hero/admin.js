// Werkzeuge für Spielleiter (core/admin.js): Talentpunkte schenken, den Baum umsonst zurücksetzen, Zubehör geben. Heldenerfahrung gibt es dort schon.
import { ItemStack } from "@minecraft/server";
import { adminEntry, openAdmin } from "../core/admin.js";
import { hand } from "../core/coins.js";
import { confirm, form, list } from "../core/menu.js";
import { itemName, join, lines, t, tell } from "../core/text.js";
import { ACCESSORIES, GARMENTS, SLOTS } from "../data/accessories.js";
import { clearTree } from "./learn.js";
import { hero, save } from "./state.js";
import { earned, spent, unspent } from "./tree.js";
import { describe, pieceIcon, pieceName } from "./worn_window.js";

const back = run => ({ text: join("§8", t("kaw.admin.back")), icon: "textures/kaw/gui/hero/lock", run });

adminEntry({ order: 41, text: t("kaw.admin.points"), icon: "textures/kaw/gui/hero/badge", run: async player => {
  const data = hero(player);
  const values = await form(player, { title: t("kaw.admin.points"), fields: [{ type: "slider", label: t("kaw.admin.points.gift"), min: 0, max: 1000, step: 25, value: Math.min(1000, data.gift ?? 0) }] });
  if (!values) return;
  // nie weniger, als schon verteilt ist – sonst müsste der Baum auseinander
  data.gift = Math.max(values[0], spent(data) - (earned(data) - (data.gift ?? 0)));
  save(player);
  tell(player, "§a", t("kaw.admin.points.free", unspent(data)));
} });

adminEntry({ order: 42, text: t("kaw.admin.tree"), icon: "textures/kaw/gui/hero/rose", run: async player => {
  const had = spent(hero(player));
  if (had && !(await confirm(player, { title: t("kaw.admin.tree"), body: t("kaw.admin.tree.sure", had), yes: t("kaw.hero.tree.reset_yes"), no: t("kaw.admin.back") }))) return void openAdmin(player);
  clearTree(player);
  tell(player, "§a", t("kaw.admin.tree.done", had));
} });

const KINDS = Object.keys(SLOTS);
const all = kind => [
  ...Object.keys(ACCESSORIES).filter(name => ACCESSORIES[name].slot === kind),
  ...Object.keys(GARMENTS).filter(name => (kind === "back" ? name.includes("backpack") : name === kind)),
].map(name => `kingdomsatwar:${name}`);

const openKinds = player => list(player, { title: t("kaw.admin.worn"), entries: [
  ...KINDS.map(kind => ({ text: t(`accessory.kingdomsatwar.slot.${kind}`), info: join("§8", String(all(kind).length)), icon: `textures/kaw/gui/hero/slot/${kind}`, run: () => openKind(player, kind) })), back(openAdmin)] });
const openKind = (player, kind) => list(player, { title: t(`accessory.kingdomsatwar.slot.${kind}`), entries: [
  ...all(kind).map(id => ({ text: pieceName(id), icon: pieceIcon(id), run: () => openPiece(player, kind, id) })), back(() => openKinds(player))] });
const openPiece = (player, kind, id) => list(player, { title: itemName(id), body: lines(...describe(id), ""), picture: pieceIcon(id), entries: [
  { text: join("§2§l", t("kaw.admin.worn.give")), icon: pieceIcon(id), run: () => (hand(player, new ItemStack(id)), openKind(player, kind)) }, back(() => openKind(player, kind))] });

adminEntry({ order: 43, text: t("kaw.admin.worn"), icon: "textures/kaw/gui/hero/slot/ring", run: openKinds });
