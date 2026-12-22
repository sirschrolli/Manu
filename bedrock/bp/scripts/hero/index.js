// Der Held: Stufe und Erfahrung, Talentbaum, Anzeige, Zubehör, Rucksack, Regeln der Welt.
//
// Was andere Themen benutzen können (alles auch über den Bus, ohne diesen Ordner zu importieren):
//   emit("hero_xp", { player, amount, reason })                 Heldenerfahrung geben (Zuschläge und Feier macht der Held)
//   emit("hud_line", { player, source, content, order })        eine Zeile über der Schnellleiste; ohne `content` verschwindet sie
//   on("level_up", ({ player, level, before }) => …)            Aufstieg;  on("talent_learned", ({ player, id, points }) => …)
//   ask("hero_level", { player }, 0), ask("kill_xp", { entity }, 0)
//   stat(player, "haggle") …                                    was die Knoten bringen, siehe powers.js (dort steht die ganze Liste)
import "./level.js";
import "./hud.js";
