// Gegenprobe der Klänge: Jeder Boss spielt das Thema, das er in Java hat; auch der Wilde Jäger und der Herrscher eines Reichs haben ihres, obwohl sie nicht am
// Bossgerüst hängen; den Siegesklang hört nur, wer noch steht; beim Enderdrachen schweigt
// die Musik der Welt.
import { world } from "@minecraft/server";
import { conduct, playing } from "../ambience/music.js";
import { definitionOf } from "../boss/core/define.js";
import { accompany, finale } from "../boss/core/music.js";
import { on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { BOSSES } from "../data/music.js";
import { bar } from "../events/hunt/bar.js";
import { muster, vanish } from "../war/realm/warriors.js";
import { greatRealms } from "../war/realm/realms.js";
import { probe } from "./lib/probe.js";

const told = [];
on("fight_music", ({ player, theme, stage, won }) => told.push(`${player.name}: ${theme ? `${theme} ${stage}` : won ? "Sieg" : "Ende"}`));

probe("Gegenprobe Klänge: Themen der Bosse", async ({ equal }) => {
  const loose = [];
  for (const [id, theme] of Object.entries(BOSSES)) {
    const def = definitionOf(`kingdomsatwar:${id}`);
    if (def) equal(def.music, theme, id);
    else if (!id.startsWith("ruler_")) loose.push(id);                     // (ruler_…: die eigenen Leisten der großen und kleinen Herrscher)
  }
  equal(loose.sort(), ["realm_lord", "wild_huntsman"], "ohne Bossgerüst");
});

probe("Gegenprobe Klänge: Kämpfe ohne Bossgerüst", async ({ equal, player, dimension, at, wait }) => {
  const { me } = await player(), foe = dimension.spawnEntity("minecraft:cow", { x: at.x + 4.5, y: at.y, z: at.z + 0.5 });
  const heard = async () => (told.length = 0, await wait(45), told.filter(line => line.startsWith(me.name)).map(line => line.slice(me.name.length + 2)));
  let life = 1, fights = false;
  accompany(foe, { theme: "dark", range: 48, share: () => life, active: () => fights });
  equal(await heard(), [], "er kämpft noch nicht");
  fights = true;
  equal(await heard(), ["dark 1"], "der Kampf beginnt");
  life = 0.4;
  equal(await heard(), ["dark 2"], "unter der Hälfte");
  life = 0.9;
  equal(await heard(), [], "geheilt bleibt es dabei");
  fights = false;
  equal(await heard(), ["Ende"], "er lässt ab");
  fights = true;
  equal(await heard(), ["dark 1"], "der nächste Kampf beginnt leise");
  told.length = 0;
  finale(foe);
  equal(told, [`${me.name}: Sieg`], "gefallen");
  foe.remove();
  equal(await heard(), [], "danach ist es still");
});

probe("Gegenprobe Klänge: Jäger und Herrscher", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), spot = { x: at.x + 6.5, y: at.y, z: at.z + 0.5 };
  me.addEffect("resistance", 6000, { amplifier: 255, showParticles: false });
  const last = async () => (told.length = 0, await wait(45), told.filter(line => line.startsWith(me.name)).at(-1)?.slice(me.name.length + 2));
  // Der Jäger: Seine Leiste geht auf und zu
  const hunter = dimension.spawnEntity("minecraft:cow", spot);
  bar(hunter, "wild_huntsman");
  equal(await last(), "dark 1", "Wilder Jäger");
  bar(hunter, "wild_huntsman", { on: false });
  equal(await last(), "Ende", "die Jagd zieht weiter");
  hunter.remove();
  // Der Herrscher: solange er jemanden bekämpft
  const lord = muster(dimension, "lord", greatRealms()[0], spot);
  if (!ok(!!lord, "kein Herrscher")) return;
  lord.target = me;
  equal(await last(), "royal 1", "Herrscher eines Reichs");
  told.length = 0;
  lord.entity.kill();
  await wait(45);
  equal(told.filter(line => line.startsWith(me.name)), [`${me.name}: Sieg`], "der Herrscher ist gefallen, und nichts spielt hinterher");
  if (lord.entity.isValid && alive(lord.entity)) vanish(lord);
});

probe("Gegenprobe Klänge: Enderdrache", async ({ equal, player }) => {
  const { me } = await player(), end = world.getDimension("minecraft:the_end");
  // Ein Spieler im End, wie ihn die Musik sieht – einmal mit, einmal ohne Drachen
  let dragons = [{}];
  const calls = [], ghost = {
    id: "geist", isValid: true, location: { x: 0, y: 70, z: 0 }, isInWater: false, dimension: { id: end.id, getEntities: () => dragons }, playMusic: id => calls.push(id), queueMusic: id => calls.push(id),
    stopMusic: () => calls.push("stop"), getDynamicProperty: name => me.getDynamicProperty(name), getDynamicPropertyIds: () => [], clientSystemInfo: {}, name: "Geist",
  };
  for (let now = 1000; now < 3000; now += 40) conduct([ghost], now);
  equal(calls, [], "solange er lebt, gehört ihm die Musik");
  dragons = [];
  for (let now = 3000; now < 4000; now += 40) conduct([ghost], now);
  equal([calls.length, playing(ghost)], [1, "music.end"], "danach klingt das Stück des Ends");
  dragons = [{}];
  conduct([ghost], 4040);
  equal(calls.at(-1), "stop", "kommt er wieder, bricht es ab");
});
