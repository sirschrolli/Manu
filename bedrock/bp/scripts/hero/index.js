// Der Held: Stufe und Erfahrung, Talentbaum, Anzeige, Zubehör, Rucksack, Regeln der Welt.
//
// Was andere Themen benutzen können (alles auch über den Bus, ohne diesen Ordner zu importieren):
//   emit("hero_xp", { player, amount, reason })                 Heldenerfahrung geben (Zuschläge und Feier macht der Held)
//   emit("hud_line", { player, source, content, order })        eine Zeile über der Schnellleiste; ohne `content` verschwindet sie
//   emit("plain_bar", { player, source, content, color, share, notches, order })     eine schlichte Leiste oben in der Mitte (plain_bars.js), ebenso
//   on("level_up", ({ player, level, before }) => …)            Aufstieg;  on("talent_learned", ({ player, id, points }) => …)
//   ask("hero_level", { player }, 0), ask("kill_xp", { entity }, 0), ask("weapon_damage", { player, stack }, 1), ask("worn", { player }, [])
//   stat(player, "haggle") …                                    was die Knoten bringen, siehe powers.js (dort steht die ganze Liste)
import "../core/attributes.js";
import "./level.js";
import "./hud.js";
import "./plain_bars.js";
import "./powers.js";
import "./strikes.js";
import "./nature.js";
import "./table.js";
import "./craft.js";
import "./abilities.js";
import "./book_key.js";
import "./aura.js";
import "./learn.js";
import "./worn.js";
import "./worn_effects.js";
import "./menu_window.js";
import "./options.js";
import "./keys_window.js";
import "./worn_view.js";
import "./backpack.js";
import "./pack_guard.js";
import "./crystals.js";
import "./in_hand.js";
import "./pat.js";
import "./rules/index.js";
import "./answers.js";
import "./admin.js";
import "./commands.js";
