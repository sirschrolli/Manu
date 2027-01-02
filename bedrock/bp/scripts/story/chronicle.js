// Die Chronik des Siegels: der erste Eintrag des Hauptmenüs. Vorn stehen das Kapitel, seine Ziele und wohin es geht; dahinter die ganze
// Geschichte, die gefundenen Orte, die Bosse und der Wegweiser (wie `ChronicleScreen` in Java, für kleine Bildschirme geordnet).
import { CommandPermissionLevel, CustomCommandStatus, ItemLockMode, ItemStack, world } from "@minecraft/server";
import { ask, emit } from "../core/bus.js";
import { command } from "../core/components.js";
import { everyone } from "../core/everyone.js";
import { onTouch } from "../core/device.js";
import { hubBody, menuEntry, openHub } from "../core/hub.js";
import { drawn, list, STATE } from "../core/menu.js";
import { option, optionNote } from "../core/options.js";
import { actionbar, join, lines, para, t, tell } from "../core/text.js";
import { every, guard, later, soon } from "../core/time.js";
import { worldOption } from "../core/world_options.js";
import { STORY } from "../data/story.js";
import { openBook } from "./book.js";
import { bearing, ELEMENTS, partOf, PARTS, roundish } from "./chapters.js";
import { aim, brief, nearestNest, nestName, pointer, questTarget, shardWaits, storyTarget, target, toVillage } from "./guide.js";
import * as icons from "./icons.js";
import { lostEntries } from "./keepsakes.js";
import { chapterGoal, chapterLabel, chapterName } from "./narrator.js";
import { creatureName, worldName } from "./names.js";
import { locate, placeName, placesOf } from "./places.js";
import { openPrimer } from "./primer.js";
import { RING } from "./seal.js";
import { AWAKE, current, defeated, DEFEATED, has, lair, own, reach, seal } from "./state.js";
import { begin, invited, newcomer, nextHow, nextLine, stepsEntry } from "./steps.js";
import { COLORS, TARGETS, update } from "./track.js";

export const BOOK = "kingdomsatwar:chronicle";
const ICON = name => `textures/kaw/item/${name}`;
const OVERWORLD = "minecraft:overworld";

// ------------------------------------------------------------------------------------------------------------------ Ziele und Hinweise
const goal = (text, done) => join(done ? `${icons.DONE} §2` : `${icons.OPEN} §f`, text, "§r");
const said = (key, ...args) => t(`chronicle.kingdomsatwar.${key}`, ...args);
const hint = (...parts) => join("§d", ...parts, "§r");
const direction = found => t(`direction.kingdomsatwar.${found.direction}`);

/** „Der Siegelkreis liegt etwa 340 Blöcke im Norden.“ – oder dass man es hier nicht sagen kann. */
function placeHint(player, key, place) {
  if (!place) return said(`${key}.unknown`);
  const found = bearing(player.location, place);
  return found.here ? said(`${key}.here`) : said(`${key}.distance`, roundish(found.distance), direction(found));
}
const circle = player => (player.dimension.id === OVERWORLD ? locate("seal_circle", player.location, OVERWORLD) : undefined);
function targetHint(player, part) {
  const id = part.first.id === current(player).id ? TARGETS[player.dimension.id] : undefined;
  return hint(placeHint(player, `target.${part.id}`, id && locate(id, player.location, player.dimension.id)));
}

/** Spielt gerade noch jemand mit? */
const company = player => everyone().some(other => other.id !== player.id);

/** Was zur Krönung nötig ist, in der Reihenfolge, in der man es angeht. */
const CROWN = [["city", 1], ["reputation", 2], ["hall", 3], ["crown", 4]];

/** Die Ziele und Hinweise eines Abschnitts als Zeilen. */
export function goals(player, part) {
  const now = current(player);
  const past = part.last.index < now.index;
  const reached = flag => past || has(player, flag);
  switch (part.id) {
    case "kingdom": {
      const next = past ? undefined : nextLine(player);
      // (wer bei einem Freund mitregiert, hat auch ein Zuhause. Hat schon einer eine Siedlung, nennt ihn der nächste Schritt beim Namen)
      const together = !reached("town_founded") && company(player) && !invited(player);
      return [goal(said("goal.town"), reached("town_founded")), goal(said("goal.recruit"), reached("recruited")), ...(together ? [hint(said("hint.rule_together"))] : []),
        ...(next ? ["", join("§e", next, "§r"), nextHow(player)] : [])];
    }
    case "chronicle": return [goal(said("goal.read"), true), goal(said("goal.find_circle"), reached("found_circle")), hint(placeHint(player, "circle", circle(player)))];
    case "dragons": return [
      goal(said("goal.defeat", defeated()), defeated() >= 6),
      goal(said("goal.insert", seal.data.inserted.length), seal.data.broken || seal.data.inserted.length >= 6),
      ...(past ? [] : [hint(nextDragon(player))]),
      ...(shardWaits() ? [hint(placeHint(player, "circle", circle(player)))] : []),
    ];
    case "seal": return [goal(said("goal.enter_shadow"), reached("entered_shadow")), hint(placeHint(player, "gate", circle(player)))];
    case "nyxar": return [goal(said("goal.nyxar"), reached("nyxar_defeated")), ...(past ? [] : [targetHint(player, part)])];
    case "crown": {
      const done = reached("crowned");
      const steps = ask("crown", { player }), town = ask("town", { player });
      const before = done ? [] : !town ? [goal(said("goal.town"), false)] : steps ? CROWN.map(([, bit]) => goal(t(`gui.kingdomsatwar.town.crown.${bit}`), !!steps[bit])) : [];
      // (wer nur mitregiert oder gar keine Siedlung hat, wird nie gekrönt; durch den Riss, den ein Gekrönter öffnet, darf er trotzdem: story/gate.js)
      const friend = done || steps ? undefined : town ? t("kaw.story.hint.co_ruler", town.name) : reached("town_founded") || company(player) ? said("hint.friend_crowned") : undefined;
      return [...before, goal(said("goal.crown"), done), ...(friend ? [hint(friend)] : [])];
    }
    case "void": return [goal(said("goal.enter_void"), reached("entered_void")), goal(said("goal.king"), reached("king_defeated")), ...(past ? [] : [targetHint(player, part)])];
    case "abyss": return [goal(said("goal.enter_abyss"), reached("entered_abyss")), goal(said("goal.eater"), reached("eater_defeated")), ...(past ? [] : [targetHint(player, part)])];
    case "creator": return [goal(said("goal.creator"), reached("creator_defeated"))];
    default: return [];
  }
}

function nextDragon(player) {
  if (shardWaits()) return said("next.shard");
  const nest = nearestNest(player);
  if (!nest) return t(player.dimension.id === OVERWORLD ? "kaw.story.hint.nests" : "kaw.story.hint.nests_elsewhere");
  const found = bearing(player.location, nest.place);
  return found.here ? said("next.here", nestName(player, nest.element)) : said("next.dragon", nestName(player, nest.element), roundish(found.distance), direction(found));
}

/** Die sechs Drachen mit ihrem Stand. */
function dragons(player) {
  return ELEMENTS.flatMap(element => {
    const { phase } = lair(element);
    const inserted = seal.data.broken || seal.data.inserted.includes(element);
    const known = own.of(player).found.includes(element) || phase === DEFEATED;
    const place = player.dimension.id === OVERWORLD ? locate(`${element}_dragon_lair`, player.location, OVERWORLD) : undefined;
    const name = join(`${icons.element(element, inserted || phase === DEFEATED)} ${known ? COLORS[element] : "§7"}`, known ? t(`boss.kingdomsatwar.${element}`) : t(`lair.kingdomsatwar.${element}.unknown`), "§r");
    let state;
    if (inserted) state = join("§2", said("dragon.inserted"));
    else if (phase === DEFEATED) state = join("§6", said("dragon.defeated"));
    else if (phase === AWAKE) state = join("§c", said("dragon.awake"));
    else state = join("§7", said(known ? "dragon.sleeps" : "dragon.rumor", t(`lair.kingdomsatwar.${element}.${known ? "name" : "hint"}`), where(player, place, known)));
    return [name, join("§r    ", state, "§r")];
  });
}

/** Lage eines Nests: genau (wenn entdeckt) oder nur ungefähr („weit im Norden“). */
function where(player, place, exact) {
  if (!place) return said(player.dimension.id === OVERWORLD ? "where.nowhere" : "where.unknown");
  const found = bearing(player.location, place);
  if (found.here) return said("where.here");
  if (exact) return said("where.exact", roundish(found.distance), direction(found));
  return said(`where.${found.distance < 500 ? "near" : found.distance < 1200 ? "some" : "far"}`, direction(found));
}

const sealLine = () => join(ELEMENTS.map(element => icons.element(element, seal.data.broken || seal.data.inserted.includes(element))).join(""), " §7",
  seal.data.broken ? said("seal.broken") : said("seal.count", seal.data.inserted.length), "§r");

// ------------------------------------------------------------------------------------------------------------------ Seiten
const heading = found => join("§l§6", chapterLabel(found), " – ", chapterName(found), "§r");

/** Die erste Seite: wo man steht und was als Nächstes zu tun ist. In unseren Fenstern ist sie ein Buch wie in Java, mit dem Finger und in Mojangs Listen eine Liste. */
export function openChronicle(player) {
  update(player);
  reach(player, "chronicle_read");
  const now = current(player), part = partOf(now);
  if (drawn(player) && !onTouch(player)) return openAt(player, part);
  const { steps, help, guide, places, bosses } = ways(player, part);
  const body = lines(heading(now), "", ...goals(player, part), ...(part.id === "dragons" ? ["", sealLine()] : []));
  return list(player, {
    title: t("gui.kingdomsatwar.chronicle.title"),
    body,
    entries: [
      ...lostEntries(player),
      steps,
      { text: t("kaw.story.read"), icon: ICON("chronicle"), run: p => openChapter(p, part) },
      help,
      guide,
      { text: t("kaw.story.chapters"), icon: ICON("fire_seal_shard"), run: openChapters },
      places,
      bosses,
    ],
  });
}
/** Wohin man von der Chronik aus kommt (Java hat dafür eigene Tasten und den Kompass am Bildschirm). */
function ways(player, part) {
  const found = target(player);
  return {
    steps: stepsEntry(player, openChronicle),
    help: part.id === "kingdom" ? { text: t("kaw.help.title"), icon: "textures/items/spyglass", run: p => openPrimer(p, openChronicle) } : undefined,
    guide: { text: t("kaw.story.guide"), info: found ? brief(player, found) : t(own.of(player).guide === "off" ? "kaw.story.guide.off" : "kaw.story.guide.free"), icon: ICON("dragon_compass_icon"), run: openGuide },
    places: { text: t("kaw.story.places"), icon: ICON("waystone_compass_16"), run: openPlaces },
    bosses: { text: t("kaw.story.bosses"), icon: ICON("shattered_crown"), run: openBosses },
  };
}

/** Das Buch, aufgeschlagen bei diesem Abschnitt. */
function openAt(player, part) {
  const now = current(player), tasks = goals(player, part), lost = lostEntries(player), { steps, help, guide, places, bosses } = ways(player, partOf(now));
  const label = part.id === "dragons" ? t("chapter.kingdomsatwar.label", part.numeral) : chapterLabel(part.first);
  // (Java nennt bei den Drachen immer zum Schluss, wo der Siegelkreis liegt)
  const nests = part.id === "dragons" ? ["", ...dragons(player), ...(shardWaits() ? [] : [hint(placeHint(player, "circle", circle(player)))])] : [];
  const called = lost.length > 1 ? { text: t("kaw.story.lost.some", lost.length), icon: lost[0].icon, run: p => list(p, { title: t("kaw.story.lost.some", lost.length), entries: [...lostEntries(p), { text: t("kaw.story.back"), run: openChronicle }] }) } : lost[0];
  return openBook(player, {
    head: t("gui.kingdomsatwar.chronicle.title"),
    chapters: PARTS.map(other => ({
      name: t(`chapter.kingdomsatwar.${other.id}.short`), here: other === part, state: other.first.index > now.index ? "locked" : other.last.index < now.index ? "done" : "active",
      run: other.first.index > now.index ? undefined : p => {
        p.playSound("item.book.page_turn");
        return openAt(p, other);
      },
    })),
    signs: RING.map(element => ({ element, lit: seal.data.broken || seal.data.inserted.includes(element) })),
    seal: seal.data.broken ? join("§5", said("seal.broken")) : said("seal.count", seal.data.inserted.length),
    label, title: t(`chapter.kingdomsatwar.${part.id}`),
    goals: tasks.length ? [join("§l§m", said("goals"), "§r"), ...tasks, ...nests] : [],
    tale: para(`chronicle.kingdomsatwar.${part.id}.text`),
    tabs: [called, steps, guide, places, bosses, help].filter(Boolean),
    back: { text: t("kaw.story.back"), run: openHub },
  });
}

/** Ein Abschnitt mit Zielen, Drachen und der Erzählung. */
export function openChapter(player, part) {
  const label = part.id === "dragons" ? t("chapter.kingdomsatwar.label", part.numeral) : chapterLabel(part.first);
  const name = t(`chapter.kingdomsatwar.${part.id}`);
  const tasks = goals(player, part);
  return list(player, {
    title: name,
    body: lines(join("§l§6", label, "§r"), "", ...tasks, ...(tasks.length ? [""] : []), ...(part.id === "dragons" ? [...dragons(player), "", sealLine(), ""] : []), para(`chronicle.kingdomsatwar.${part.id}.text`)),
    entries: [{ text: t("kaw.story.back"), run: openChapters }],
  });
}

export function openChapters(player) {
  const now = current(player);
  return list(player, {
    title: t("kaw.story.chapters"),
    body: sealLine(),
    entries: [
      ...PARTS.map(part => {
        const label = part.id === "dragons" ? part.numeral : part.first.numeral;
        if (part.first.index > now.index) return { text: join(`§8${icons.LOCK} ${label}  · · ·`) };
        return { text: join(`${label}  `, t(`chapter.kingdomsatwar.${part.id}.short`)), icon: STATE[part.last.index < now.index ? "done" : "active"], run: p => openChapter(p, part) };
      }),
      { text: t("kaw.story.back"), run: openChronicle },
    ],
  });
}

// ------------------------------------------------------------------------------------------------------------------ Wegweiser, Orte, Bosse
export function openGuide(player) {
  const { guide } = own.of(player);
  const goalNow = storyTarget(player), quest = questTarget(player);
  const here = player.dimension.id.replace("minecraft:", "").replace("kingdomsatwar:", "");
  const near = nearPlaces(player, here).slice(0, 12);
  const choose = value => p => {
    aim(p, value);
    p.playSound("lodestone_compass.link_compass_to_lodestone");
    const text = pointer(p);
    if (text) tell(p, t("kaw.story.guide.set"), " ", text);
    else tell(p, "§7", t(value === "off" ? "kaw.story.guide.off" : "kaw.story.guide.none"));
  };
  return list(player, {
    title: t("kaw.story.guide"),
    body: t("kaw.story.guide.body"),
    entries: [
      { text: t("kaw.story.guide.story"), info: goalNow ? goalNow.name : t("kaw.story.guide.free"), icon: ICON("chronicle"), run: choose(quest ? "story" : null) },
      quest && { text: t("kaw.story.guide.quest"), info: quest.name, icon: ICON("wanted_poster"), run: choose(null) },
      player.dimension.id === OVERWORLD && { text: t("kaw.story.guide.village"), icon: ICON("map_village"), run: toVillage },
      ...(guide === "off" ? [] : [{ text: t("kaw.story.guide.turn_off"), run: choose("off") }]),
      ...(near.length ? [{ header: t("kaw.story.guide.known") }] : []),
      ...near.map(({ place, x, z, found }) => ({ text: placeName(place), info: said("where.exact", roundish(found.distance), direction(found)), run: choose({ place, x, z, dimension: here }) })),
      { text: t("kaw.story.back"), run: openChronicle },
    ],
  });
}

const nearPlaces = (player, here) => placesOf(player).filter(([, , , dimension]) => dimension === here)
  .map(([place, x, z]) => ({ place, x, z, found: bearing(player.location, { x, z }) })).sort((a, b) => a.found.distance - b.found.distance);

/** Alle Bauwerke, die der Spieler schon betreten hat, nach Welten geordnet. */
export function openPlaces(player) {
  const places = placesOf(player);
  const here = player.dimension.id.replace("minecraft:", "").replace("kingdomsatwar:", "");
  const worlds = [here, ...new Set(places.map(entry => entry[3]).filter(world => world !== here))];
  const total = Object.keys(STORY.places ?? {}).length;
  const body = [t("kaw.story.places.body", new Set(places.map(entry => entry[0])).size, total)];
  for (const name of worlds) {
    const list = name === here ? nearPlaces(player, here) : places.filter(entry => entry[3] === name).map(([place]) => ({ place }));
    if (!list.length) continue;
    body.push("", join("§l§6", worldName(name), "§r"));
    for (const { place, found } of list) body.push(join(`${icons.PIN} `, placeName(place), ...(found ? [" §7– ", said("where.exact", roundish(found.distance), direction(found)), "§r"] : [])));
  }
  if (!places.length) body.push("", join("§7", t("kaw.story.places.none"), "§r"));
  return list(player, { title: t("kaw.story.places"), body: lines(...body), entries: [{ text: t("kaw.story.guide"), icon: ICON("dragon_compass_icon"), run: openGuide }, { text: t("kaw.story.back"), run: openChronicle }] });
}

const BOSS_PICTURE = { dragons: "fire_dragon_scale", mages: "aetherit_staff_icon", great: "jeweled_crown", keepers: "master_die" };
export function openBosses(player) {
  const groups = STORY.bosses ?? {};
  const won = id => seal.data.bosses[id] ?? 0;
  return list(player, {
    title: t("kaw.story.bosses"),
    body: t("kaw.story.bosses.body", Object.values(groups).flat().filter(id => won(id)).length, Object.values(groups).flat().length),
    entries: [
      ...Object.entries(groups).map(([group, ids]) => ({
        text: t(`kaw.story.bosses.${group}`), info: t("kaw.story.bosses.count", ids.filter(id => won(id)).length, ids.length), icon: ICON(BOSS_PICTURE[group] ?? "shattered_crown"),
        run: p => list(p, {
          title: t(`kaw.story.bosses.${group}`),
          body: lines(...ids.flatMap(id => [
            join(won(id) ? `${icons.SKULL} §6` : "§f", creatureName(id), won(id) > 1 ? ` §7×${won(id)}` : "", "§r"),
            join("§7    ", t("kaw.story.bosses.where", t(`kaw.boss.${id.replace(/^.*:/, "")}.where`)), "§r")])),
          entries: [{ text: t("kaw.story.back"), run: openBosses }],
        }),
      })),
      { text: t("kaw.story.back"), run: openChronicle },
    ],
  });
}

// ------------------------------------------------------------------------------------------------------------------ Einstellungen
/** Weitere Zeilen bei den Einstellungen: { group, text, icon, run, show } (etwa „Intro ansehen“); ohne `group` stehen sie unter „Geschichte“. */
export const setting = entry => option({ group: "story", ...entry });
const MOMENTS = "kingdomsatwar.configuration.narratorMoments";
option({
  group: "story", order: 10, field: player => ({ type: "toggle", label: t(MOMENTS), value: own.of(player).moments }),
  set(player, value) {
    own.of(player).moments = value;
    own.touch(player);
  },
});
optionNote("story", () => join("§6", t(MOMENTS), "§r: ", t(`${MOMENTS}.tooltip`)));
worldOption("storyInOrder", { order: 70, value: true, read: () => seal.data.ordered, write(value) {
  seal.data.ordered = value;
  seal.touch();
} });

// ------------------------------------------------------------------------------------------------------------------ Der Gegenstand
/** Hält er sie in der zweiten Hand oder gerade am Mauszeiger (er räumt sein Inventar um)? */
const aside = player => player.getComponent("minecraft:equippable")?.getEquipment("Offhand")?.typeId === BOOK || player.getComponent("minecraft:cursor_inventory")?.item?.typeId === BOOK;
const holds = player => {
  const { container } = player.getComponent("minecraft:inventory");
  for (let i = 0; i < container.size; i++) if (container.getItem(i)?.typeId === BOOK) return true;
  return aside(player);
};

/** Unverlierbar: Sie lässt sich nicht wegwerfen, in keine Truhe legen und nicht verarbeiten, und auch nach dem Tod bleibt sie bei ihm. */
function bind(book) {
  book.keepOnDeath = true;
  book.lockMode = ItemLockMode.inventory;
  return book;
}

/** Legt die Chronik ins Inventar, wenn der Spieler keine hat und Platz ist. Wahr, wenn sie neu da liegt. */
export function giveChronicle(player) {
  const { container } = player.getComponent("minecraft:inventory");
  if (holds(player) || !container.emptySlotsCount) return false;
  const book = bind(new ItemStack(BOOK, 1));
  // am liebsten auf den letzten Platz der Schnellleiste, damit sie jeder sieht
  if (container.getItem(8)) container.addItem(book);
  else container.setItem(8, book);
  return true;
}

/** Beim ersten Betreten: Die Chronik liegt im Inventar, und der Spieler erfährt, wozu sie da ist – mit der Tastatur auch gleich, welche Zahl sie öffnet. */
export function welcome(player) {
  giveChronicle(player);
  if (!reach(player, "chronicle_given")) return;
  begin(player);
  const key = ask("menu_key", { player });
  tell(player, "§e", key ? t("kaw.story.welcome.key", key) : t("kaw.story.welcome"));
  emit("welcomed", { player, key });
}

/** Alle paar Sekunden: Jeder hat genau eine, und sie ist gebunden (Bücher aus älteren Fassungen sind es noch nicht). */
every(100, () => {
  for (const player of everyone()) {
    if (!player.isValid || !has(player, "chronicle_given") || ask("waiting", { player })) continue;
    const { container } = player.getComponent("minecraft:inventory");
    let found = aside(player);
    for (let i = 0; i < container.size; i++) {
      const stack = container.getItem(i);
      if (stack?.typeId !== BOOK) continue;
      if (found) container.setItem(i);
      else if (stack.lockMode !== ItemLockMode.inventory || !stack.keepOnDeath) container.setItem(i, bind(stack));
      found = true;
    }
    if (!found) giveChronicle(player);
  }
}, "Chronik behalten");

/** Liegt doch einmal eine am Boden (aus einer zerbrochenen Kiste, von einem Gerät, das die Bindung nicht kennt): Sie kehrt sofort zu dem zurück, dem sie fehlt. */
const fallen = guard("Chronik am Boden", ({ entity }) => {
  if (!entity.isValid || entity.typeId !== "minecraft:item" || entity.getComponent("minecraft:item")?.itemStack.typeId !== BOOK) return;
  const near = { location: { ...entity.location }, maxDistance: 16 }, { dimension } = entity;
  entity.remove();
  for (const player of dimension.getPlayers(near)) if (has(player, "chronicle_given")) giveChronicle(player);
});
world.afterEvents.entitySpawn.subscribe(fallen);
world.afterEvents.entityLoad.subscribe(fallen);

// Sie geht nie verloren: Beim Betreten der Welt und nach jedem Tod liegt sie wieder da
world.afterEvents.playerSpawn.subscribe(({ player }) => later(20, () => player.isValid && giveChronicle(player), "Chronik"));
// … und wer sie zwischendurch vermisst, benutzt einfach eine Werkbank
world.afterEvents.playerInteractWithBlock.subscribe(guard("Chronik holen", ({ block, player, isFirstEvent }) => {
  if (block.typeId !== "minecraft:crafting_table" || !isFirstEvent || !giveChronicle(player)) return;
  player.playSound("item.book.page_turn");
  actionbar(player, "§e", t("kaw.story.returned"));
}));
command({ name: "kingdomsatwar:chronik", description: "Chronik des Siegels / Chronicle of the Seal", permissionLevel: CommandPermissionLevel.Any, cheatsRequired: false }, origin => {
  const player = origin.sourceEntity;
  if (player?.typeId !== "minecraft:player") return undefined;
  soon(() => (giveChronicle(player) ? undefined : openHub(player)), "Chronik");
  return { status: CustomCommandStatus.Success };
});

menuEntry({ order: 0, text: t("kaw.story.menu"), icon: ICON("chronicle"), run: openChronicle });
/** Dieses Ziel ist erreicht, sobald er das Hauptmenü einmal aufgeschlagen hat. */
const OPENED = "menu_opened";
// Über dem Hauptmenü steht immer, wo man gerade ist und was als Nächstes kommt
hubBody(player => {
  reach(player, OPENED);
  const now = current(player);
  const next = chapterGoal(now), step = nextLine(player);
  return [heading(now), next && join("§e", t("chapter.kingdomsatwar.goal", next), "§r"), step && join("§f", step, "§r"), step && newcomer(player) && join("§7", t("kaw.step.where"), "§r")].filter(Boolean);
}, { order: 10 });

// Wer das Menü nach ein paar Minuten noch nie geöffnet hat, erfährt es noch einmal
const REMIND = [2, 6, 12];
const minutes = new Map();
every(1200, () => {
  for (const player of everyone()) {
    if (has(player, OPENED) || has(player, "chronicle_read") || !has(player, "chronicle_given") || ask("waiting", { player })) continue;
    minutes.set(player.id, (minutes.get(player.id) ?? 0) + 1);
    if (!REMIND.includes(minutes.get(player.id)) || !holds(player) && !giveChronicle(player)) continue;
    const key = ask("menu_key", { player });
    tell(player, "§e", key ? t("kaw.story.remind.key", key) : t("kaw.story.remind"));
  }
}, "Erinnerung ans Menü");
world.afterEvents.playerLeave.subscribe(({ playerId }) => void minutes.delete(playerId));
