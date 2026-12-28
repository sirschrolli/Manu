// Die Meldungen der Fortschritte wie in Java: Was die älteren Reiter vergeben, steht einzeln auf dem Kärtchen und im Chat aller; die Einträge zum Sammeln teilen sich eines
// („2/3“, zum Schluss nur noch ihre Zahl), und im Chat stehen von ihnen nur volle Gruppen.
import { world, World } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { marked } from "../core/screen.js";
import { find } from "../progress/catalogue.js";
import { give } from "../progress/engine.js";
import { pending, toast } from "../progress/toast.js";
import { has } from "../progress/store.js";
import { silence } from "../story/narrator.js";
import { probe } from "./lib/probe.js";

const plain = content => (typeof content === "string" ? content : Array.isArray(content) ? content.map(plain).join("")
  : content?.rawtext ? plain(content.rawtext) : content?.text ?? (content?.translate ? `<${content.translate}${content.with?.rawtext?.length ? `|${content.with.rawtext.map(plain).join("|")}` : ""}>` : ""));

/** Schreibt mit, was im Chat aller steht, solange `work` läuft. */
async function chat(work) {
  const heard = [], real = World.prototype.sendMessage;
  World.prototype.sendMessage = function (content) {
    heard.push(plain(content));
    return real.call(this, content);
  };
  try {
    await work();
  } finally {
    World.prototype.sendMessage = real;
  }
  return heard.filter(text => text.includes("kaw.progress.told"));
}

probe("Kärtchen der Fortschritte", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ name: "Kaertchen" });
  /** Alles, was nacheinander auf dem Kärtchen steht (ohne den Bildpfad); wer mag, wartet, bis es wieder fort ist. */
  const watch = async (ticks = 700) => {
    const seen = [];
    for (let i = 0; i < ticks / 2; i++) {
      if (ask("chapter_card", { player: me })) silence(me);                  // (die Titelkarte ginge vor)
      const now = plain(marked(me, "kaw:toast") ?? ""), short = now && `${now[0]} ${now.slice(58)}`;
      if (/kaw\.a\.story\.title/.test(short)) {                              // (ein Meilenstein der Geschichte kommt von selbst dazwischen: Um den geht es hier nicht)
        await wait(2);
        continue;
      }
      if (short !== (seen.at(-1) ?? "")) seen.push(short);
      if (seen.length && !now && !pending(me)) break;
      await wait(2);
    }
    await wait(10);                                                          // (kommt es wieder, während es geht, zählt es weiter)
    return seen;
  };
  await wait(60);
  silence(me);
  await watch(200);

  // --- ein Fortschritt aus einem älteren Reiter: „Fortschritt erzielt!“, und alle erfahren es
  let told = await chat(async () => ok(give(me, find("kingdoms/forge")), "Schmiede vergeben"));
  equal(told.length, 1, `im Chat: ${told}`);
  ok(/^<kaw\.progress\.told\.task\|(§6\[§e\d+§6\]§r )?.*Kaertchen(§r)?\|§a\[<kaw\.a\.kingdoms\/forge>§a\]§r>$/.test(told[0]), `grün in Klammern, mit Name: ${told[0]}`);
  let seen = await watch();
  equal(seen, ["a §e<kaw.progress.toast.task>\n§f<kaw.a.kingdoms/forge>", "c §e<kaw.progress.toast.task>\n§f<kaw.a.kingdoms/forge>", ""], "es kommt, steht und schiebt sich hinaus");

  // --- geheim und einfach: nur das Kärtchen
  told = await chat(async () => ok(give(me, find("hero/bat")), "Fledermaus vergeben"));
  equal(told, [], "Geheimes bleibt unter uns");
  equal((await watch())[0], "a §e<kaw.progress.toast.task>\n§f<kaw.a.hero/bat>", "das Kärtchen kommt trotzdem");

  // --- drei Einträge zum Sammeln: ein Kärtchen, und kein Wort im Chat
  const small = ["camel", "cat", "cattle", "chicken", "donkey", "goat", "hare"].map(name => find(`bestiary/seen_${name}`));
  ok(small.every(Boolean), "sieben Einträge zur Hand");
  told = await chat(async () => small.slice(0, 3).forEach(entry => give(me, entry)));
  equal(told, [], "Einträge zum Sammeln stehen nicht im Chat");
  seen = await watch();
  equal(seen.slice(0, 3).map(text => text.split("\n")[0]), [1, 2, 3].map(n => `a §6<kaw.a.bestiary/root>  §7${n}/3`), "der wievielte es ist");
  equal(seen.slice(-2).map(text => text[0]), ["c", undefined], "danach schiebt es sich hinaus");

  // --- sieben auf einmal: vier einzeln, dann nur noch ihre Zahl
  small.forEach(entry => toast(me, entry));
  seen = await watch();
  equal(seen.length, 7, `sieben Bilder nacheinander: ${seen.length}`);
  equal(seen[4], "a §6<kaw.progress.toast.more|3>\n§f<kaw.progress.toast.more.hint>", "… und drei weitere");

  // --- ein Ziel steht vor den kleinen Einträgen, eine volle Gruppe erfahren alle
  const { head } = small[0].group;
  toast(me, small[0]);
  told = await chat(async () => give(me, head));
  ok(told.length === 1 && told[0].startsWith("<kaw.progress.told.goal|"), `volle Gruppe: ${told}`);
  seen = await watch();
  ok(seen[0].startsWith("a §e<kaw.progress.toast.goal>") && seen[1].startsWith("a §6<kaw.a.bestiary/root>\n"), `das Ziel zuerst: ${JSON.stringify(seen)}`);
  ok(has(me, head) && !pending(me) && !marked(me, "kaw:toast"), "Ruhe");
}, { seconds: 150 });
