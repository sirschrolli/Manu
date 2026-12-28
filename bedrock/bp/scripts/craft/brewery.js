// Brauerei: Braukessel, Gärfass und Brennblase. Regeln: Java brewing/*. Alles steht im Block selbst (minecraft:block_entity); jede Station merkt sich,
// wann sie zuletzt gerechnet hat, und holt nach dem Laden nach, was in der Zwischenzeit geschehen wäre – ein Sud kocht dabei nie über.
import { ItemStack } from "@minecraft/server";
import { BREWS } from "../data/recipes_brewery.js";
import { emit } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { hand } from "../core/coins.js";
import { particle, sound } from "../core/fx.js";
import { list } from "../core/menu.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { soon } from "../core/time.js";
import { clamp, rand } from "../core/vec.js";
import { countOf, creative, give, nameOf, plan, consume, spend } from "./bag.js";
import { drinkStack, starLine, starsOf } from "./dishes.js";
import { heated, onCampfire } from "./heat.js";
import { hoppers } from "./hoppers.js";
import { mark } from "./marks.js";
import { commas } from "./names.js";
import { lid, memory, setState, spotOn, station } from "./station.js";

export const brews = new Map(BREWS.map(b => [b.id, b]));
const INGREDIENTS = new Set(BREWS.flatMap(b => Object.keys(b.needs)));
export const PORTIONS = 3, FERMENT = 24000, AGE = 48000, DISTILL = 600;
const READY = 0.8, OVERDONE = 1.3, BURNT = 2.5;
const SPIRITS = new Set(BREWS.map(b => b.spirit));

// ------------------------------------------------------------------------------------------- Rechnen
/** Der Sud, den genau diese Sorten Zutaten ergeben. */
export const recipeOf = ing => BREWS.find(b => Object.keys(b.needs).length === Object.keys(ing).length && Object.keys(ing).every(id => id in b.needs));
/** … und der, der daraus noch werden kann. */
export const candidateOf = ing => recipeOf(ing) ?? BREWS.find(b => Object.keys(ing).every(id => id in b.needs));
export const doneness = kettle => {
  const recipe = recipeOf(kettle.ing);
  return recipe ? kettle.cook / recipe.ticks : 0;
};
/** Was würde, füllte man jetzt ab: { kind, stars } – ohne `kind` ist es gepanscht. */
export function evaluate(kettle) {
  if (kettle.stars >= 0) return { kind: kettle.kind, stars: kettle.stars };
  const recipe = recipeOf(kettle.ing), done = doneness(kettle);
  if (!recipe || done > BURNT) return { kind: undefined, stars: 0 };
  let stars = 5 - Object.entries(recipe.needs).reduce((sum, [id, n]) => sum + Math.abs((kettle.ing[id] ?? 0) - n), 0);
  stars -= done < 0.5 ? 3 : done < READY ? 1 : done > 1.8 ? 2 : done > OVERDONE ? 1 : 0;
  return { kind: recipe.id, stars: clamp(stars, 1, 5) };
}
/** Lässt den Kessel `ticks` weiterkochen; wer nicht da ist (`away`), dem kocht nichts über: Dann bleibt er beim besten Punkt stehen. */
export function boil(kettle, ticks, away) {
  const recipe = recipeOf(kettle.ing);
  const limit = away && recipe ? Math.max(kettle.cook, recipe.ticks) : Infinity;
  kettle.cook = Math.min(limit, kettle.cook + ticks);
}

// ------------------------------------------------------------------------------------------- Flaschen
const MUST = /^kingdomsatwar:brew_must_(\w+)$/;
/** Sud aus dem Kessel; `percent`: wie weit er schon gegoren ist. */
export function mustStack(kind, stars, count = 1, percent = 0) {
  const stack = new ItemStack(`kingdomsatwar:brew_must_${kind ?? "spoiled"}`, count);
  stack.setLore(kind
    ? [starLine(stars), join("§7", percent ? t("tooltip.kingdomsatwar.brew.fermenting", percent) : t("tooltip.kingdomsatwar.brew.ferments", nameOf(brews.get(kind).drink)))]
    : [join("§2", percent ? t("tooltip.kingdomsatwar.brew.souring", percent) : t("tooltip.kingdomsatwar.brew.spoiled"))]);
  return stack;
}
const AGED = /^kaw\.brew\.aged\.(\d)$/, PERCENT = /^tooltip\.kingdomsatwar\.brew\.(fermenting|souring|aging)$/;
const agedOf = stack => Number(mark(stack, AGED)?.found[1] ?? 0);
const percentOf = stack => Number(mark(stack, PERCENT)?.args[0] ?? 0);
/** Ein Getränk mit Sternen; `aged`: wie oft es schon nachgereift ist, `percent`: wie weit bis zum nächsten Mal. */
export function brewStack(id, stars, count = 1, aged = 0, percent = 0) {
  const stack = drinkStack(id, stars, count);
  if (ages(id)) {
    const more = stars < 5 && aged < 2;
    stack.setLore([...stack.getRawLore(), join("§7", !more ? t("tooltip.kingdomsatwar.brew.aged") : percent ? t("tooltip.kingdomsatwar.brew.aging", percent) : t("tooltip.kingdomsatwar.brew.can_age")),
      ...(aged ? [join("§8", t(`kaw.brew.aged.${aged}`))] : [])]);
  }
  return stack;
}
/** Wird es im Fass besser? */
export const ages = id => SPIRITS.has(id) || BREWS.some(b => b.drink === id && b.ages);

/** Wie weit eine Flasche im Fass ist: { total, done(stack), age(stack, percent) } – oder `undefined`, wenn sie dort nur liegt. */
export function ferments(stack) {
  const must = MUST.exec(stack.typeId)?.[1];
  if (must) {
    const kind = must === "spoiled" ? undefined : must, stars = kind ? starsOf(stack) : 0;
    return {
      total: FERMENT, percent: percentOf(stack),
      finish: () => (kind ? brewStack(brews.get(kind).drink, stars, stack.amount) : new ItemStack("kingdomsatwar:vinegar", stack.amount)),
      show: percent => mustStack(kind, stars, stack.amount, percent),
    };
  }
  if (!ages(stack.typeId)) return undefined;
  const stars = starsOf(stack), aged = agedOf(stack);
  if (stars >= 5 || aged >= 2) return undefined;
  return {
    total: AGE, percent: percentOf(stack),
    finish: () => brewStack(stack.typeId, stars + 1, stack.amount, aged + 1),
    show: percent => brewStack(stack.typeId, stars, stack.amount, aged, percent),
  };
}

// ------------------------------------------------------------------------------------------- Braukessel
const fresh = () => ({ ing: {}, cook: 0, stars: -1, kind: undefined, last: gameTime() });
const isFresh = kettle => !Object.keys(kettle.ing).length && kettle.stars < 0;
const water = block => block.permutation.getState("kaw:level");
/** Was im Kessel ist, bis jetzt gerechnet. */
function kettleOf(block) {
  // (ohne Wasser ist er leer, auch wenn dort noch Zutaten verzeichnet sind: Bis 1.0.10 kam das vor, und dann ging nie wieder Wasser hinein)
  const kettle = (water(block) > 0 && memory(block).get("kettle")) || fresh();
  const now = gameTime(), gone = Math.max(0, now - kettle.last);
  if (gone && water(block) > 0 && heated(block) && Object.keys(kettle.ing).length && kettle.stars < 0) {
    const before = doneness(kettle);
    boil(kettle, gone, gone > 100);
    const after = doneness(kettle);
    if (before < READY && after >= READY) sound(block.dimension, "random.potion.brewed", block.center(), { volume: 0.8, pitch: 1.2 });
    if (before <= BURNT && after > BURNT) sound(block.dimension, "random.fizz", block.center(), { volume: 0.7, pitch: 0.8 });
  }
  kettle.last = now;
  return kettle;
}
const keep = (block, kettle) => memory(block).set("kettle", kettle);

function colorOf(kettle) {
  if (isFresh(kettle)) return "water";
  if (kettle.stars >= 0) return kettle.kind ?? "spoiled";
  return doneness(kettle) > BURNT ? "spoiled" : candidateOf(kettle.ing)?.id ?? "spoiled";
}
function empty(block) {
  memory(block).set("kettle", undefined);
  setState(block, "kaw:level", 0);
  setState(block, "kaw:liquid", "water");
}

/** Der Stand des Kessels in einer Zeile. */
function kettleStatus(block, kettle) {
  const level = water(block);
  if (!level) return join("§7", t("block.kingdomsatwar.brew_kettle.empty"));
  if (isFresh(kettle)) return join("§b", t("block.kingdomsatwar.brew_kettle.water", level, PORTIONS));
  const candidate = candidateOf(kettle.ing);
  if (!candidate) return join("§2", t("block.kingdomsatwar.brew_kettle.spoiled"));
  const parts = Object.entries(candidate.needs).map(([id, n]) => {
    const have = kettle.ing[id] ?? 0;
    return join(have === n ? "§a" : have > n ? "§c" : "§f", `${have}/${n} `, nameOf(id));
  });
  const line = [join("§6", t(`item.kingdomsatwar:brew_must_${candidate.id}`), "§7: "), commas(parts)];
  if (recipeOf(kettle.ing)) {
    const done = doneness(kettle), key = done > BURNT ? "burnt" : done > OVERDONE ? "overdone" : done >= READY ? "ready" : "cooking";
    line.push("§7 · ", heated(block) ? join({ burnt: "§4", overdone: "§c", ready: "§a", cooking: "§e" }[key], t(`block.kingdomsatwar.brew_kettle.${key}`, Math.round(Math.min(done, 9.99) * 100)))
      : join("§9", t("block.kingdomsatwar.brew_kettle.cold")));
  }
  return join(...line);
}

/** Zutaten hinein: `count` Stück aus der Hand (Honigflaschen kommen leer zurück). */
function addIngredient(player, block, kettle, id, count) {
  const takes = creative(player) ? [] : plan(player, [{ items: [id], count }]);          // (im Kreativmodus kostet es nichts und muss auch nicht da sein)
  if (!takes) return;
  consume(player, takes);
  kettle.ing[id] = (kettle.ing[id] ?? 0) + count;
  sound(block.dimension, "random.splash", block.center(), { volume: 0.4, pitch: 1.4 });
  keep(block, kettle);
  setState(block, "kaw:liquid", colorOf(kettle));
  emit("brew_started", { player, id });
}

/** Tauscht ein Gefäß in der Hand gegen seinen Inhalt. */
function swap(player, filled) {
  if (creative(player)) return typeof filled === "string" ? undefined : void hand(player, filled);
  spend(player);
  give(player, filled);
}

const VESSELS = new Set(["minecraft:bucket", "minecraft:water_bucket", "minecraft:glass_bottle"]);
/** Eine Flasche mit schlichtem Wasser? */
export function waterBottle(stack) {
  if (stack?.typeId !== "minecraft:potion") return false;
  try {
    return stack.getComponent("minecraft:potion").potionEffectType.id === "minecraft:water";
  } catch {
    return false;                                                       // ein Trank ohne Art (nur ein Script kann ihn so machen)
  }
}
function useKettle({ player, block, item }) {
  const kettle = kettleOf(block), level = water(block), id = item?.typeId;
  const clink = (name, pitch = 1) => sound(block.dimension, name, block.center(), { pitch });
  if (id === "minecraft:water_bucket" && level < PORTIONS && isFresh(kettle)) {
    swap(player, "minecraft:bucket");
    setState(block, "kaw:level", PORTIONS);
    keep(block, fresh());
    clink("bucket.empty_water");
  } else if (waterBottle(item)) {
    // eine Wasserflasche gibt eine Portion
    if (level < PORTIONS && isFresh(kettle)) {
      swap(player, "minecraft:glass_bottle");
      setState(block, "kaw:level", level + 1);
      keep(block, fresh());
      clink("bottle.empty");
    }
    actionbar(player, kettleStatus(block, kettleOf(block)));
  } else if (id === "minecraft:bucket" && level === PORTIONS && isFresh(kettle)) {
    swap(player, "minecraft:water_bucket");
    empty(block);
    clink("bucket.fill_water");
  } else if (id === "minecraft:glass_bottle" && level > 0 && !isFresh(kettle)) {
    const made = evaluate(kettle);
    Object.assign(kettle, { stars: made.stars, kind: made.kind });
    swap(player, mustStack(made.kind, made.stars));
    clink("bottle.fill");
    if (level === 1) empty(block);
    else {
      keep(block, kettle);
      setState(block, "kaw:level", level - 1);
    }
    emit("brewed", { player, id: made.kind, stars: made.stars });
  } else if (INGREDIENTS.has(id)) {
    if (!level || kettle.stars >= 0) return actionbar(player, "§7", t(`block.kingdomsatwar.brew_kettle.${level ? "bottling" : "no_water"}`));
    addIngredient(player, block, kettle, id, 1);
    actionbar(player, kettleStatus(block, kettle));
  } else if (VESSELS.has(id)) actionbar(player, kettleStatus(block, kettle));
  else soon(() => openKettle(player, block), "Braukessel");
}

/** Mit leerer Hand oder irgendetwas, das nicht hineingehört: was darin ist, alle Rezepte (fehlende Zutaten rot), auskippen. */
function openKettle(player, block) {
  const kettle = kettleOf(block), level = water(block), shown = JSON.stringify(kettle.ing);
  const have = id => countOf(player, stack => stack.typeId === id);
  const ready = level > 0 && isFresh(kettle), gone = () => block.typeId !== "kingdomsatwar:brew_kettle";          // abgebaut, während das Fenster offen war
  return list(player, {
    title: t("block.kingdomsatwar.brew_kettle"),
    body: lines(kettleStatus(block, kettle), "", join("§7", t("kaw.brew.how"))),
    entries: [
      ...BREWS.map(b => {
        const needs = Object.entries(b.needs), enough = creative(player) || needs.every(([id, n]) => have(id) >= n);
        const text = join(ready && enough ? "§l" : "", t(`item.kingdomsatwar:brew_must_${b.id}`), "§r §7(", t("kaw.brew.seconds", Math.round(b.ticks / 20)), ")");
        const info = commas(needs.map(([id, n]) => join(enough || have(id) >= n ? "" : "§c", `${n} × `, nameOf(id), "§r")));
        return {
          text, info, icon: `textures/kaw/item/brew_must_${b.id}`,
          run: () => {
            if (gone()) return undefined;
            // (es gilt, was jetzt darin ist: Während sein Fenster offen war, kann ein anderer hier gebraut oder ausgegossen haben)
            const now = kettleOf(block);
            if (!water(block)) return actionbar(player, "§c", t("block.kingdomsatwar.brew_kettle.no_water"));
            if (!isFresh(now)) return actionbar(player, "§7", t("kaw.brew.occupied"));
            if (!creative(player) && !needs.every(([id, n]) => have(id) >= n)) return actionbar(player, "§c", t("kitchen.kingdomsatwar.missing"));
            for (const [id, n] of needs) addIngredient(player, block, now, id, n);
            return actionbar(player, kettleStatus(block, now));
          },
        };
      }),
      level > 0 && {
        text: join("§c", t("kaw.brew.pour_out")), icon: "textures/items/bucket_empty", run: () => {
          if (gone()) return;
          if (JSON.stringify(kettleOf(block).ing) !== shown) return actionbar(player, "§7", t("kaw.brew.occupied"));          // inzwischen braut ein anderer darin
          empty(block);
          sound(block.dimension, "random.splash", block.center(), { volume: 0.8, pitch: 0.8 });
          actionbar(player, "§7", t("block.kingdomsatwar.brew_kettle.emptied"));
        },
      },
    ],
  });
}

station("brew_kettle", {
  use: useKettle,
  place: ({ block }) => setState(block, "kaw:low", onCampfire(block)),
  tick({ block }) {
    setState(block, "kaw:low", onCampfire(block));
    const level = water(block);
    if (!level || !heated(block)) {
      const kettle = memory(block).get("kettle");
      if (kettle) keep(block, { ...kettle, last: gameTime() });       // kalt: Die Zeit vergeht, ohne dass etwas kocht
      return;
    }
    const kettle = kettleOf(block);
    keep(block, kettle);
    if (!isFresh(kettle)) setState(block, "kaw:liquid", colorOf(kettle));
    const base = block.bottomCenter(), top = base.y + (block.permutation.getState("kaw:low") ? -0.56 : 0) + 0.25 + 0.22 * level;
    const spot = high => ({ x: base.x + rand(-0.25, 0.25), y: top + high, z: base.z + rand(-0.25, 0.25) }), above = { x: base.x, y: top + 0.1, z: base.z }, wide = { x: 0.2, y: 0.05, z: 0.2 };
    particle(block.dimension, "white_smoke", spot(0.15), { motion: { x: 0, y: rand(0.03, 0.05), z: 0 } });
    particle(block.dimension, "bubble_pop", spot(0), { motion: { x: 0, y: 0.02, z: 0 } });
    const done = doneness(kettle);
    if (recipeOf(kettle.ing) && kettle.stars < 0) {
      if (done >= READY && done <= OVERDONE) particle(block.dimension, "dust", above, { color: 0xffd24a, size: 0.8, count: 4, spread: wide });
      else if (done > BURNT) particle(block.dimension, "smoke", above, { count: 3, spread: wide, speed: 0.01 });
    }
    if (Math.random() < 0.4) sound(block.dimension, "bubble.pop", base, { volume: 0.4, pitch: rand(0.8, 1.1) });
  },
});

// ------------------------------------------------------------------------------------------- Gärfass
/** Lässt alles im Fass weitergären: Alter je Platz im Block (genau), der Fortschritt steht in Prozent an der Flasche. */
export function fermentAll(block, ticks) {
  const bag = block.getComponent("minecraft:inventory").container, store = memory(block), old = store.get("ages", []);
  let done = false;
  const next = [];
  for (let i = 0; i < bag.size; i++) {
    const stack = bag.getItem(i), kind = stack && ferments(stack);
    if (!kind) continue;
    // derselbe Stapel wie beim letzten Mal? Sonst gilt, was an der Flasche steht
    const known = old[i] && Math.floor(old[i] / kind.total * 100) === kind.percent ? old[i] : kind.percent / 100 * kind.total;
    const age = known + ticks;
    if (age >= kind.total) {
      let made = kind.finish(), rest = age - kind.total;
      for (let more = ferments(made); more && rest >= more.total; more = ferments(made)) {          // lange fort gewesen: gleich mehrere Schritte
        rest -= more.total;
        made = more.finish();
      }
      const more = ferments(made), percent = more ? Math.floor(rest / more.total * 100) : 0;
      if (more) next[i] = rest;
      bag.setItem(i, more && percent ? more.show(percent) : made);
      done = true;
      continue;
    }
    next[i] = age;
    const percent = Math.floor(age / kind.total * 100);
    if (percent !== kind.percent) bag.setItem(i, kind.show(percent));
  }
  store.set("ages", next.length ? Array.from({ length: next.length }, (_, i) => Math.round(next[i] ?? 0)) : undefined);
  return done;
}

const BARREL_STEP = 100;
lid("fermenting_barrel", { open: ["block.barrel.open", 0.6, 0.9], close: ["block.barrel.close", 0.6, 0.9] });
station("fermenting_barrel", {
  tick({ block }) {
    hoppers(block, stack => ferments(stack) !== undefined, stack => ferments(stack) === undefined);       // heraus kommt erst, was ausgereift ist
    const store = memory(block), now = gameTime(), last = store.get("last", now);
    if (now - last < BARREL_STEP && now !== last) return;
    store.set("last", now);
    if (now === last) return;
    if (fermentAll(block, now - last)) {
      const at = block.bottomCenter();
      sound(block.dimension, "bottle.fill", at, { volume: 0.7, pitch: 0.7 });
      particle(block.dimension, "bubble_pop", { x: at.x, y: at.y + 1.02, z: at.z }, { count: 6, spread: { x: 0.2, y: 0.02, z: 0.2 }, speed: 0.02 });
    }
  },
});

// ------------------------------------------------------------------------------------------- Brennblase
const INPUTS = 4, OUTPUTS = 2;
const FAMILY = Object.fromEntries(BREWS.map(b => [b.family, b.spirit]));
const familyOf = id => BREWS.find(b => b.drink === id)?.family;
/** Brennt `ticks` weiter: aus je zwei Getränken ein Brand, so gut wie die beiden im Mittel. */
export function distill(still, ticks) {
  let rest = ticks, made = 0;
  while (rest > 0 && still.in.length >= 2 && still.out.length < OUTPUTS) {
    const step = Math.min(rest, DISTILL - still.progress);
    still.progress += step;
    rest -= step;
    if (still.progress >= DISTILL) {
      still.out.push(Math.round((still.in.shift() + still.in.shift()) / 2));
      still.progress = 0;
      made++;
    }
  }
  return made;
}
const running = (block, still) => still.in.length >= 2 && still.out.length < OUTPUTS && heated(block);
function stillOf(block) {
  const still = memory(block).get("still") ?? { family: undefined, in: [], out: [], progress: 0, last: gameTime() };
  const now = gameTime();
  if (heated(block) && distill(still, now - still.last)) sound(block.dimension, "random.potion.brewed", block.center(), { volume: 0.8, pitch: 0.9 });
  still.last = now;
  return still;
}
function stillStatus(block, still) {
  if (!still.family) return join("§7", t("block.kingdomsatwar.still.empty"));
  const spirit = nameOf(FAMILY[still.family]), parts = [join("§6", t("block.kingdomsatwar.still.contents", still.in.length, INPUTS, spirit))];
  if (still.in.length >= 2 && still.out.length < OUTPUTS) {
    parts.push("§7 · ", heated(block) ? join("§e", t("block.kingdomsatwar.still.running", Math.floor(still.progress * 100 / DISTILL))) : join("§9", t("block.kingdomsatwar.brew_kettle.cold")));
  } else if (still.in.length < 2 && !still.out.length) parts.push("§7 · ", t("block.kingdomsatwar.still.needs_two"));
  if (still.out.length) parts.push("§7 · ", join("§a", t("block.kingdomsatwar.still.ready", still.out.length, spirit)));
  return join(...parts);
}

station("still", {
  use({ player, block, item }) {
    const still = stillOf(block), family = familyOf(item?.typeId);
    if (item?.typeId === "minecraft:glass_bottle" && still.out.length) {
      swap(player, brewStack(FAMILY[still.family], still.out.shift()));
      sound(block.dimension, "bottle.fill", block.center(), { pitch: 1.2 });
      emit("distilled", { player, id: FAMILY[still.family] });
      if (!still.in.length && !still.out.length) still.family = undefined;
    } else if (family) {
      const full = still.in.length >= INPUTS;
      if (full || (still.family && still.family !== family)) return actionbar(player, "§7", t(`block.kingdomsatwar.still.${full ? "full" : "mixed"}`));
      still.family = family;
      still.in.push(starsOf(item));
      swap(player, "minecraft:glass_bottle");
      sound(block.dimension, "bottle.empty", block.center(), { pitch: 0.9 });
    }
    memory(block).set("still", still);
    return actionbar(player, stillStatus(block, still));
  },
  place: ({ block }) => setState(block, "kaw:low", onCampfire(block)),
  tick({ block }) {
    setState(block, "kaw:low", onCampfire(block));
    const stored = memory(block).get("still");
    if (!stored) return;
    const still = stillOf(block), on = running(block, still);
    memory(block).set("still", still);
    setState(block, "kaw:running", on);
    if (!on) return;
    const low = block.permutation.getState("kaw:low") ? -9 : 0;
    // Dampf über der Blase, und am Auslauf des Kühlfasses (vorn rechts unten) sammelt sich Tropfen für Tropfen der Brand
    for (let i = 0; i < 2; i++) particle(block.dimension, "white_smoke", spotOn(block, 6.1 + rand(-1, 1), 15.2 + low, 8 + rand(-1, 1)), { motion: { x: 0, y: 0.02, z: 0 } });
    if (Math.random() < 0.7) particle(block.dimension, "dripping_dripstone_water", spotOn(block, 13.3, 1.3 + low, 3.5));
    if (Math.random() < 0.5) sound(block.dimension, "bubble.pop", block.bottomCenter(), { volume: 0.35, pitch: 0.7 });
  },
});
