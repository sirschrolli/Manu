// Der Bote zum Bildschirm (core/screen.js): alles in einer Nachricht, nie zwei auf einmal, Verlorenes kommt wieder, Leeres dreimal, der Untertitel reist mit.
import { ScreenDisplay, system } from "@minecraft/server";
import { STATE, ZERO, activation, carry, digits, gone, mark, marked, nudge, odd, only, pending, playing, refresh, scene } from "../core/screen.js";
import { join, title } from "../core/text.js";
import { probe } from "./lib/probe.js";

let below = "";
carry(() => below);
const real = ScreenDisplay.prototype.setTitle;
const plain = content => (typeof content === "string" ? content : (content?.rawtext ?? []).map(part => part.text ?? (part.translate ? `<${part.translate}>` : plain(part))).join(""));

/** Schreibt mit, was an die Bildschirme geht, solange `work` läuft. */
async function listen(work) {
  const heard = [];
  ScreenDisplay.prototype.setTitle = function (content, options) {
    heard.push({ at: system.currentTick, text: plain(content), below: options?.subtitle === undefined ? undefined : plain(options.subtitle) });
    return real.call(this, content, options);
  };
  try {
    await work(heard);
  } finally {
    ScreenDisplay.prototype.setTitle = real;
  }
  return heard;
}

probe("Anzeige: Bote", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  await wait(260);                       // nach dem Betreten wiederholt der Bote eine Weile alles jede Sekunde
  equal([digits(7, 3), digits(1234, 3), gone(1), gone(0), gone(0.346)], ["007", "999", "0000", "1000", "0654"], "feste Stellen");
  equal(["020", "inf", "=x", "no", "Nordwind", "§e4", "h020", "kaw"].map(odd), [true, true, true, true, false, false, false, false], "womit nichts beginnen darf");

  // Ein Feld: sofort, nach einer Sekunde noch einmal, dann alle drei; leer dreimal, danach Ruhe
  const start = system.currentTick, field = heard => heard.filter(({ text }) => text.startsWith("kaw:kombo"));
  const first = field(await listen(async () => {
    mark(me, "kaw:kombo", join("§e", "Probe"));
    await wait(150);
  }));
  equal(first[0]?.text, "kaw:kombo§eProbe", "was darin steht");
  const gaps = first.map(({ at }, i) => at - (first[i - 1]?.at ?? start));
  ok(gaps[0] <= 12 && gaps[1] >= 16 && gaps[1] <= 40 && gaps[2] >= 56 && gaps[2] <= 90, `sofort, nach einer Sekunde, nach drei: ${gaps}`);
  const last = field(await listen(async () => {
    mark(me, "kaw:kombo", "");
    await wait(170);
  }));
  equal(last.map(({ text }) => text), ["kaw:kombo", "kaw:kombo", "kaw:kombo"], "geleert: dreimal, dann Ruhe");
  equal(marked(me, "kaw:kombo"), undefined, "vergessen");
  // Wer jede Sekunde „nichts“ nennt (so tun es die Zeilen über der Schnellleiste), schickt dadurch nichts
  const nothing = field(await listen(async () => {
    for (let i = 0; i < 6; i++) {
      for (const none of ["", [], "aus"]) mark(me, "kaw:kombo", none);
      await wait(20);
    }
  }));
  equal(nothing.length, 0, "leer bleibt still");

  // Der Zustand: mehrere Themen, eine Nachricht, jedes an seinen Stellen
  const at = name => [...STATE].reduce((sum, [other, room], i, all) => (i < all.findIndex(([n]) => n === name) ? sum + room : sum), 5);
  const whole = await listen(async () => {
    mark(me, "kaw:dunU", "sand5");
    mark(me, "kaw:dunZ", "§e4:50");
    await wait(30);
  });
  const now = whole.find(({ text }) => text.startsWith("kaw:z"))?.text ?? "";
  // (das Zeichen § zählt am Bildschirm zwei Stellen, hier eine)
  equal([now.slice(at("kaw:dunU"), at("kaw:dunU") + 6), now.includes("§e4:50...")], ["sand5.", true], `Stellen: ${now}`);
  ok(whole.filter(({ text }) => text.startsWith("kaw:z")).length <= 3, "beides zusammen");
  mark(me, "kaw:dunU", "");
  mark(me, "kaw:dunZ", "");

  // Nie zwei auf einmal, auch wenn vieles zugleich geschieht; nach einem Fenster kommt alles wieder
  const many = await listen(async () => {
    for (const name of ["karte", "toast", "gruppe", "hilfe", "boden"]) mark(me, `kaw:${name}`, "§rProbe");
    await wait(40);
    refresh(me, 20);
    await wait(40);
  });
  ok(many.every(({ at }, i) => !i || at - many[i - 1].at >= 4), `Abstände: ${many.map(({ at }, i) => at - (many[i - 1]?.at ?? at))}`);
  ok(["karte", "toast", "gruppe", "hilfe", "boden"].every(name => many.filter(({ text }) => text.startsWith(`kaw:${name}`)).length >= 2), "alles kam an und nach dem Fenster noch einmal");
  for (const name of ["karte", "toast", "gruppe", "hilfe", "boden"]) mark(me, `kaw:${name}`, "");

  // Der Vorrat an Bildern: nicht nach einem Fenster; nach einem Neuaufbau kurz, dann verschwindet er (jeder Punkt kostete sonst jedes Bild)
  refresh(me, 60);
  equal(marked(me, "kaw:vorrat"), undefined, "Vorrat nach einem Fenster");
  refresh(me);
  equal(marked(me, "kaw:vorrat"), "v1", "Vorrat beim Laden");
  await wait(112);
  equal(marked(me, "kaw:vorrat"), undefined, "danach ohne Vorrat");

  // Szenen: Die nächste löst die vorige ab (die andere Fabrik) und geht von selbst wieder
  scene(me, "aufstieg", 20);
  const first_scene = marked(me, "kaw:szene");
  await wait(12);
  scene(me, "unsterblich", 40);
  const second = marked(me, "kaw:szene");
  await wait(16);
  equal([first_scene.startsWith("a0") !== second.startsWith("a0"), /^a(?:[1-9A-F]b0|0b[1-9A-F])$/.test(second), playing(me), marked(me, "kaw:szene")], [true, true, "unsterblich", second], "Aufstieg, dann Unsterblichkeit");
  await wait(30);
  equal(marked(me, "kaw:szene"), undefined, "danach ist die Bühne leer");

  // Was in einer Szene steht, ist vor ihr da und geht mit ihr; die nächste räumt fort, was sie nicht braucht
  const words = () => ["kaw:stufe", "kaw:offen", "kaw:relikt"].map(name => marked(me, name));
  const told = await listen(async () => {
    scene(me, "aufstieg_offen", 60, { "kaw:stufe": "§r5", "kaw:offen": "textures/items/feather" });
    await wait(16);
  });
  const order = ["kaw:stufe", "kaw:offen", "kaw:z"].map(name => told.findIndex(({ text }) => text.startsWith(name)));
  ok(order[0] >= 0 && order[1] > order[0] && order[2] > order[1], `erst die Worte, dann die Szene: ${order}`);
  scene(me, "unsterblich", 20, { "kaw:stufe": "§r6" });
  equal(words(), ["§r6", undefined, undefined], "die nächste Szene räumt auf");
  await wait(26);
  equal(words(), [undefined, undefined, undefined], "die Worte gehen mit der Szene");
  ok(activation(me, "totem_ember") && words()[2] === "totem_ember", "das Totem fliegt");
  await wait(50);
  equal(words(), [undefined, undefined, undefined], "und ist wieder fort");

  // Der Untertitel: reist mit allem mit; ändert nur er sich, geht der Zustand mit ihm hinaus
  await wait(120);
  const under = await listen(async () => {
    below = "kaw:bEins";
    nudge(me);
    await wait(8);
    below = "kaw:bZwei";
    nudge(me);
    await wait(80);
    below = "";
  });
  ok(under[0]?.below === "kaw:bEins" && under[0].text.startsWith("kaw:z") && under.some(line => line.below === "kaw:bZwei"), `Untertitel: ${JSON.stringify(under.slice(0, 3))}`);
  ok(under.every(line => line.below), "jede Nachricht bringt ihn mit");

  // Bühne frei: nur, was das Intro zeigt; danach steht alles wieder da
  mark(me, "kaw:gruppe", "§rBert");
  await wait(12);
  const stage = await listen(async () => {
    only(me, ["kaw:intro"]);
    await wait(100);
    mark(me, "kaw:gruppe", "§rBert und Cora");
    await wait(40);
    only(me);
    await wait(30);
  });
  const group = stage.filter(({ text }) => text.startsWith("kaw:gruppe")).map(({ text }) => text);
  equal([group.slice(0, 3), group.at(-1)], [["kaw:gruppe", "kaw:gruppe", "kaw:gruppe"], "kaw:gruppe§rBert und Cora"], `Bühne: ${group}`);
  mark(me, "kaw:gruppe", "");

  // Ein großer Titel ist eine Karte und geht von selbst
  const big = await listen(async () => {
    title(me, join("§6", "Oben"), "Unten", { fadeIn: 5, stay: 40, fadeOut: 5 });
    await wait(70);
  });
  ok(["a", "c"].every(sign => big.some(({ text }) => text === `kaw:titel${sign}^§r§6Oben\n§rUnten`)), "Titelkarte: Sie steht, dann verblasst sie");
  ok(!JSON.stringify(marked(me, "kaw:titel") ?? "").includes("Oben"), "sie geht von selbst");          // (ein Reich, das er gerade entdeckt, darf dort stehen)
  ok(big.every(({ text }) => text.startsWith("kaw:")), "kein echter Titel dazwischen");
  ok(Object.entries(ZERO).every(([name, nothing]) => nothing.length <= STATE.get(name)) && pending(me) < 4, "Ruhe");
}, { seconds: 90 });
