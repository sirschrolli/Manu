// Was im Handwerk und beim Angeln für Fortschritte und Strichliste zählt: die Kennungen aus Java (`Achievements.grant`) zu unseren Nachrichten. Das
// erste Gericht vergibt progress/feats.js selbst; die Zahlen aus dem Fischbuch beantwortet fishing/log.js, die der Rezepte kitchen.js.
import { world } from "@minecraft/server";
import { emit, on } from "../core/bus.js";
import { culprit } from "../core/combat.js";
import { guard } from "../core/time.js";
import { seasonOf, SEASONS } from "../events/calendar.js";
import { won } from "../fishing/log.js";
import { isBane } from "../items/shots.js";

const feat = (player, id, more) => void (player?.isValid && emit("feat", { player, id, ...more }));
/** Die Jahreszeit als Zahl: Frühling 0 … Winter 3. */
const season = () => SEASONS.indexOf(seasonOf(world.getDay()));

// Was an der Werkbank entsteht, meldet das Spiel; wir sagen es weiter
world.afterEvents.playerCraftRecipe.subscribe(({ player, itemStack }) => {
  if (itemStack && player.isValid) emit("crafted", { player, id: itemStack.typeId, count: itemStack.amount });
});

on("cooked", ({ player, id, quality, world: realm }) => {
  if (realm !== "legend") feat(player, "kingdoms/world_kitchen", { step: realm });
  if (quality === 3) feat(player, "kingdoms/masterful_dish");
  if (id === "royal_fish_feast") feat(player, "kingdoms/royal_feast");
});
on("brew_started", ({ player }) => feat(player, "kingdoms/brewing"));
on("brewed", ({ player, id, stars }) => void (id && stars >= 5 && feat(player, "kingdoms/brewmaster")));
on("distilled", ({ player }) => feat(player, "kingdoms/distiller"));
on("hangover", ({ player }) => feat(player, "kingdoms/hangover"));

on("forged", ({ player, grade }) => {
  feat(player, "kingdoms/forge");
  if (grade >= 3) feat(player, "kingdoms/masterwork");
  if (grade === 4) feat(player, "kingdoms/legendary_forge");
});
on("rune_set", ({ player }) => feat(player, "kingdoms/runes"));
on("glass_blown", ({ player, count }) => feat(player, "kingdoms/glassblower", { amount: count }));      // jedes Fenster zählt
on("tailored", ({ player, banner }) => {
  feat(player, "kingdoms/tailor");
  if (banner) feat(player, "kingdoms/coat_of_arms");
});
on("outfit_changed", ({ player, cursed, runes }) => {
  if (cursed) feat(player, "adventure/cursed_item", { amount: 0 });
  if (runes) feat(player, "kingdoms/rune_warrior", { amount: 0 });
});
on("curse_lifted", ({ player }) => feat(player, "adventure/curse_lifted"));

// Mit dem Silberpfeil erlegt, was Silber fürchtet
world.afterEvents.entityDie.subscribe(guard("Silberjagd", ({ deadEntity, damageSource }) => {
  if (damageSource.damagingProjectile?.typeId !== "kingdomsatwar:silver_arrow_shot" || !deadEntity.isValid || !isBane(deadEntity)) return;
  const hunter = culprit(damageSource);
  if (hunter?.typeId === "minecraft:player") feat(hunter, "kingdoms/silver_hunt");
}));

on("trapped", ({ player, prey }) => {
  feat(player, "adventure/trapper");
  if (prey === "silver_fox") feat(player, "adventure/silver_fox");
});
on("saga_heard", ({ player, keeper }) => {
  feat(player, "adventure/campfire_tale");
  if (keeper) feat(player, "adventure/legend_keeper");
});
on("saga_true", ({ player }) => feat(player, "adventure/legend_true"));

on("fish_caught", ({ player, perfect }) => void (perfect && feat(player, "fishing/perfect")));
on("contest_placed", ({ player, place }) => {
  if (place !== 1) return;
  feat(player, "adventure/fishing_contest");
  if (won(player, season()) === 0b1111) feat(player, "adventure/angler_king");                          // in jeder Jahreszeit einmal
});
