// Was der Rundgang zeigt, in der Reihenfolge, in der man es sieht: in der Hand, am Leib, Anzeigen, Drache, Boss, Häuser, Fenster. Wie eine Station
// aufgebaut ist, steht in tour.js. Die Texte gibt es nur auf Deutsch, denn das fertige Addon enthält nichts davon.
import { ItemStack, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { give } from "../core/coins.js";
import { addMana, setMana } from "../core/mana.js";
import { confirm, form, list } from "../core/menu.js";
import { offersOf, openTrade } from "../core/trade.js";
import { openPack, sessionOf } from "../hero/backpack.js";
import { openHero } from "../hero/menu_window.js";
import { showTree } from "../hero/tree_view.js";
import { withSpells } from "../magic/staff.js";
import { find } from "../progress/catalogue.js";
import { toast } from "../progress/toast.js";
import { queue, silence } from "../story/narrator.js";
import { BOSSES, bossBar, DRAGON, HOME } from "./figures.js";

const MEADOW = [0, 0];
const noon = () => world.setTimeOfDay(6000), midnight = () => world.setTimeOfDay(18000);

// ------------------------------------------------------------------------------------------- 1 · In der Hand
const FRONT = "minecraft:third_person_front", BACK = "minecraft:third_person";
/** Fünf Ansichten, die von selbst wechseln; die linke Hand nur in der ersten Runde (danach probiert man das Benutzen aus). */
const VIEWS = [
  { label: "aus deinen Augen", ticks: 60, show: v => (v.left(), v.camera(), v.right(v.thing)) },
  { label: "von hinten", ticks: 46, show: v => v.camera(BACK) },
  { label: "von vorn", ticks: 46, show: v => v.camera(FRONT) },
  { label: "linke Hand, aus deinen Augen", ticks: 46, once: true, show: v => (v.camera(), v.right(), v.left(v.thing)) },
  { label: "linke Hand, von vorn", ticks: 46, once: true, show: v => v.camera(FRONT) },
];
/** `what`: Kennung oder eine Funktion, die den Stapel macht; `use`: was man damit tun kann, sobald man alles gesehen hat. */
const hand = (name, what, use) => ({
  name, views: VIEWS, after: use ?? "Alle Seiten gesehen? Dann der grüne Pfeil.",
  async enter(v) {
    v.thing = typeof what === "function" ? what() : new ItemStack(what.includes(":") ? what : `kingdomsatwar:${what}`);
    if (/bow$/.test(v.thing.typeId)) v.player.getComponent("minecraft:inventory").container.setItem(12, new ItemStack("minecraft:arrow", 16));
    await v.go(MEADOW);
  },
});
const HOLD = "Jetzt ausprobieren: gedrückt halten.";
const HANDS = [
  hand("Schwert", "steel_sword"), hand("Großschwert", "abyssite_greatsword"), hand("Dolch", "nightsteel_dagger"), hand("Doppelaxt", "steel_double_axe"),
  hand("Kriegshammer", "draconium_warhammer", HOLD), hand("Morgenstern", "morning_star"), hand("Speer", "glut_spear", HOLD), hand("Hellebarde", "steel_halberd"),
  hand("Wurfspeer", "javelin", HOLD), hand("Dreizack", "storm_trident", HOLD), hand("Ritterlanze", "knight_lance", HOLD), hand("Sense", "soul_scythe"),
  hand("Zauberstab", () => withSpells({ ice: 3, fire: 3 }, 5000), "Jetzt ausprobieren: antippen, gedrückt halten."), hand("Peitsche", "flame_whip"),
  hand("Bogen", "star_bow", HOLD), hand("Armbrust", "meteor_crossbow", HOLD), hand("Schild", "dragon_shield", "Jetzt ausprobieren: ducken hebt ihn."), hand("Spitzhacke", "miner_hammer"),
  hand("Angel", "gold_fishing_rod"), hand("Trank", "potion_ember_skin"), hand("Buch", "chronicle"), hand("Karte", "legend_map"), hand("Block", "echo_crystal_block"), hand("Totem", "totem_ember"),
];

// ------------------------------------------------------------------------------------------- 2 · Am Leib
const PIECES = [["Head", "helmet"], ["Chest", "chestplate"], ["Legs", "leggings"], ["Feet", "boots"]];
const dress = (v, set) => {
  const worn = v.player.getComponent("minecraft:equippable");
  for (const [slot, piece] of PIECES) worn.setEquipment(slot, set && new ItemStack(`kingdomsatwar:${set}_${piece}`));
};
const suit = (name, set) => ({
  name, after: "Alles gesehen? Dann der grüne Pfeil.",
  async enter(v) {
    noon();
    v.finally(() => {
      noon();
      if (v.player.isValid) dress(v);
    });
    await v.go(MEADOW);
    dress(v, set);
  },
  views: [
    { label: "von vorn", ticks: 70, show: v => (noon(), v.camera(FRONT)) }, { label: "von hinten", ticks: 60, show: v => v.camera(BACK) },
    { label: "geh ein paar Schritte", ticks: 90, show: v => v.camera(BACK) }, { label: "bei Nacht: Was glüht, leuchtet", ticks: 70, show: v => (midnight(), v.camera(FRONT)) },
  ],
});
const stands = {
  name: "Rüstungen auf Ständern", hint: "Kupfer, Eisen, Gold, Diamant, Netherit", after: "Alles gesehen? Dann der grüne Pfeil.",
  async enter(v) {
    await v.go(MEADOW);
    ["copper", "iron", "golden", "diamond", "netherite"].forEach((metal, i) => {
      const stand = v.spawn("minecraft:armor_stand", v.at((2 - i) * 1.5, 3.4), { initialRotation: 180 });
      for (const [slot, piece] of PIECES) stand.runCommand(`replaceitem entity @s slot.armor.${slot.toLowerCase()} 0 minecraft:${metal}_${piece}`);
    });
    v.note = "geh an ihnen vorbei";
    v.rounds = 1;
  },
};

// ------------------------------------------------------------------------------------------- 3 · Anzeigen
const hero = {
  name: "Heldenstufe", hint: "Neben der Schnellleiste, am Handy darüber", after: "Gesehen? Dann der grüne Pfeil.",
  async enter(v) {
    await v.go(MEADOW);
    v.note = "Stufe und Balken";
    await v.wait(50);
    for (const [amount, note] of [[60, "der Balken wächst"], [4000, "Aufstieg: Feier und Zahl"], [300, "der Balken wächst weiter"]]) {
      v.note = note;
      emit("hero_xp", { player: v.player, amount, reason: "schau" });
      await v.wait(90);
    }
    v.rounds = 1;
  },
};
const manaBar = {
  name: "Mana", hint: "Blaue Leiste über dem Hunger", after: "Zauber ruhig: Jeder kostet Mana.",
  async enter(v) {
    await v.go(MEADOW);
    v.right(withSpells({ fire: 3, ice: 3, nature: 3 }, 10000));
    v.note = "sie füllt sich";
    setMana(v.player, 10);
    await v.wait(110);
    v.note = "sie ist voll";
    setMana(v.player, 999);
    await v.wait(50);
    v.note = "sie leert sich";
    for (let i = 0; i < 5; i++) {
      addMana(v.player, -35);
      await v.wait(16);
    }
    v.rounds = 1;
  },
};
const toasts = {
  name: "Meldungen", hint: "Kärtchen oben rechts", after: "Gesehen? Dann der grüne Pfeil.",
  async enter(v) {
    await v.go(MEADOW);
    v.note = "drei nacheinander";
    for (const [id, frame] of [["bestiary/seen_deer"], ["bestiary/seen_fox", "g"], ["bestiary/seen_horse", "c"]]) toast(v.player, { ...find(id), frame });
    await v.wait(260);
    v.rounds = 1;
  },
};
const narrator = {
  name: "Titelkarte und Erzähler", hint: "Karte oben, Satz unten, eine Stimme", after: "Gesehen und gehört? Dann der grüne Pfeil.",
  async enter(v) {
    await v.go(MEADOW);
    v.finally(() => silence(v.player));
    queue(v.player, { chapter: "kingdom", lines: ["kingdom"] });
    v.quiet = true;                            // die Zeile gehört jetzt dem Erzähler
    await v.wait(300);
    v.quiet = false;
    v.rounds = 1;
  },
};

// ------------------------------------------------------------------------------------------- 7 · Fenster
/** Öffnet nach einem Augenblick ein Fenster; geht es zu, steht dort, wie es weitergeht. */
const shown = (name, hint, show) => ({
  name, hint, after: "Alles lesbar? Dann der grüne Pfeil.",
  async enter(v) {
    await v.go(MEADOW);
    v.note = "gleich geht es auf";
    await v.wait(40);
    v.note = "sieh es dir an und schließ es";
    await show(v);
    v.note = "zu";
    v.rounds = 1;
  },
});
const WINDOWS = [
  shown("Liste mit Bildern", "Charakter: Bilder, Zeichen, Farben", v => openHero(v.player)),
  shown("Talentbaum", "gezeichnetes Fenster: Wege links, Knoten, Tafel rechts, zurück", v => showTree(v.player)),
  shown("Handel", "Preise, Münzen, Bilder der Waren", async v => {
    give(v.player, 250);
    const trader = v.spawn("kingdomsatwar:dungeon_trader", v.at(0, 3), { initialRotation: 180 });
    await openTrade(v.player, trader, { title: "Händler", about: "Kauf ruhig etwas: Es kostet nur Schau-Münzen.", offers: offersOf("citizen/smith") });
  }),
  shown("Formular", "Textfeld, Schalter, Auswahl, Regler", v => form(v.player, { title: "Formular", submit: "Fertig", fields: [
    { type: "text", label: "Ein Name (tippen, Umlaute prüfen)", hint: "Drachenfels", value: "" }, { type: "toggle", label: "Ein Schalter", value: true },
    { type: "choice", label: "Eine Auswahl", options: ["Eisenmark", "Dornfels", "Silberau", "Rabenstein"], value: 1 }, { type: "slider", label: "Ein Regler", min: 1, max: 20, value: 8 },
  ] })),
  shown("Ja oder Nein", "Zwei Knöpfe", v => confirm(v.player, { title: "Eine Frage", body: "Steht dieser Satz ganz auf dem Bildschirm, mit ä, ö, ü und ß – und passen beide Knöpfe?", yes: "Ja", no: "Nein" })),
  shown("Text mit Überschriften", "Überschrift, Trennlinie, Absätze", v => list(v.player, { title: "Text mit Überschriften", body: "§7Oben steht ein kurzer Absatz.", entries: [
    { header: "Erste Überschrift" }, { text: "Ein längerer Absatz, der über mehrere Zeilen läuft. Er soll sauber umbrechen, §egelb§r, §bblau§r und §agrün§r zeigen und nirgends abgeschnitten sein." }, { divider: true },
    { header: "Zweite Überschrift" }, { text: "Noch ein Absatz. Darunter kommt ein Knopf mit Bild." }, { text: "Schließen", info: "§8kleine Zeile darunter", icon: "textures/kaw/item/chronicle", run: () => true },
  ] })),
  {
    name: "Rucksack", hint: "Ein echtes Fach zum Hineinlegen", after: "Tipp ihn an, leg etwas hinein, schließ ihn. Dann der grüne Pfeil.",
    async enter(v) {
      await v.go(MEADOW, { pitch: 30 });
      const { player } = v, bag = player.getComponent("minecraft:inventory").container;
      bag.setItem(9, new ItemStack("kingdomsatwar:fire_opal", 5));
      v.right("backpack");
      await v.wait(4);
      openPack(player);
      v.finally(() => {
        const own = sessionOf(player);
        if (own?.entity.isValid) own.entity.remove();
        for (let i = 0; i < bag.size; i++) if (/backpack$/.test(bag.getItem(i)?.typeId ?? "")) bag.setItem(i);
      });
      v.note = "er steht vor dir";
      v.rounds = 1;
    },
  },
];

export const PARTS = [
  { name: "1 · In der Hand", text: "Die Ansicht wechselt von selbst: deine Augen, von hinten, von vorn, linke Hand", stations: HANDS },
  { name: "2 · Am Leib", text: "Drei Rüstungen, dann fünf auf Ständern", stations: [suit("Feuerdrachen-Schuppen", "fire_dragon_scale"), suit("Abyssit", "abyssite"), suit("Leerwandler", "voidwalker"), stands] },
  { name: "3 · Anzeigen", text: "Was auf dem Bildschirm steht", stations: [hero, manaBar, bossBar, toasts, narrator] },
  { name: "4 · Ein Drache", text: "Stehend, fliegend, geritten", stations: DRAGON },
  { name: "5 · Ein Boss", text: "Er bewegt sich, tut aber nichts", stations: BOSSES },
  { name: "6 · Häuser", text: "Drei Häuser, einmal rundherum und hinein", stations: HOME },
  { name: "7 · Fenster", text: "Von jeder Art eines", stations: WINDOWS },
];
