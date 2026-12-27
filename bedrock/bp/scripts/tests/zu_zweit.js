// Zwei Freunde, eine Siedlung: Der eine hat sie gegründet, dem anderen sagt Kapitel I noch „Gründe deine Siedlung“. Mitregieren zählt genauso (story/track.js) – also muss es dort
// stehen, wo er nachsieht: im Schritt, neben dem Banner des Freundes, im Fenster „Rat“. Und ist er ernannt, gilt der Schritt.
import { ItemStack } from "@minecraft/server";
import { answers, clearAnswers, watchWindows } from "../core/menu.js";
import { watchTexts } from "../core/text.js";
import { PARTS } from "../story/chapters.js";
import { goals } from "../story/chronicle.js";
import { has, resetPlayer, resetWorld, seal } from "../story/state.js";
import { openSteps } from "../story/steps.js";
import { openTown } from "../town/windows.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown } from "./lib/siedlung.js";

const HINT = "kaw.step.town.friend", G = "gui.kingdomsatwar.town.";

probe("Zu zweit: mitregieren", async ({ ok, equal, player, dimension, at, wait }) => {
  resetWorld();
  seal.data.center = null;
  const { me: lord } = await player({ name: "Herrin" }), { me, act } = await player({ name: "Gast", at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } });
  resetPlayer(me);
  const bodies = [], told = [];
  watchWindows((who, { body }) => void (who.id === me.id && bodies.push(JSON.stringify(body ?? ""))));
  watchTexts((who, kind, text) => void (who.id === me.id && kind === "chat" && told.push(JSON.stringify(text))));
  /** Was er liest, wenn er in den ersten Schritten „Gründe deine Siedlung“ antippt */
  const step = async () => {
    bodies.length = 0;
    answers(me, ['kaw.step.town"']);
    await openSteps(me, () => undefined);
    return bodies.at(-1) ?? "";
  };
  ok((await step()).includes("kaw.step.town.how") && !bodies.at(-1).includes(HINT), `noch hat niemand eine Siedlung: ${bodies.at(-1)}`);
  const banner = { x: Math.floor(at.x) - 8, y: at.y, z: Math.floor(at.z) - 8 }, town = newTown(lord, dimension, banner, "Falkenhain");
  try {
    const now = await step();
    equal([now.includes("kaw.step.town.how"), now.includes(HINT), now.includes("Falkenhain"), now.includes("Herrin")], [true, true, true, true], `der Schritt nennt die Siedlung des Freundes: ${now}`);
    // Er stellt sein eigenes Banner daneben
    me.teleport({ x: banner.x + 4.5, y: at.y, z: banner.z + 2.5 });
    me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("kingdomsatwar:town_banner"));
    await wait(10);
    told.length = 0;
    for (let go = 0; go < 3 && !told.length; go++) {                       // (gleich nach dem Beitreten hört der Server einen Klick manchmal noch nicht)
      await act("useOnBlock", 0, { x: banner.x + 4, y: at.y - 1, z: banner.z }, "Up");
      await wait(8);
    }
    equal([told.filter(line => line.includes("found.too_close")).length, told.filter(line => line.includes(HINT)).length], [1, 1], `zu nah – und was stattdessen geht: ${told}`);
    // Er sieht im Rat nach
    bodies.length = 0;
    answers(me, [`${G}tab.council`]);
    await openTown(me, town);
    ok(bodies.at(-1)?.includes(HINT) && bodies.at(-1).includes(`${G}council.none`), `im Rat steht, wie er hineinkommt: ${bodies.at(-1)}`);
    // Und genau so geht es: Beide stehen am Banner, sie ernennt ihn
    lord.teleport({ x: banner.x + 1.5, y: at.y, z: banner.z + 2.5 });
    await wait(4);
    answers(lord, [`${G}tab.council`, `${G}council.appoint"`]);
    await openTown(lord, town);
    await wait(4);
    equal([town.rulers.map(r => r.name), has(me, "town_founded")], [["Gast"], true], "ernannt, und in seiner Chronik ist die Siedlung geschafft");
    bodies.length = 0;
    answers(me, [`${G}tab.council`]);
    await openTown(me, town);
    equal([bodies.at(-1)?.includes(HINT), bodies.at(-1)?.includes(`${G}council.your_rights`)], [false, true], "im Rat steht nun, was er darf");
    // Später, im Kapitel der Krone: Gekrönt wird nur sie. Ihm sagt die Chronik, wie es für ihn weitergeht
    const crown = PARTS.find(({ id }) => id === "crown"), led = who => JSON.stringify(goals(who, crown)).includes("kaw.story.hint.co_ruler");
    equal([led(me), led(lord)], [true, false], "das Kapitel der Krone für beide");
  } finally {
    clearAnswers();
    watchTexts(undefined);
    watchWindows(undefined);
    endTown(town);
  }
}, { seconds: 60 });
