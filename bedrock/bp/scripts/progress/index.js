// Fortschritte: rund 2.300 Ziele wie in der Java-Mod, mit eigener Meldung und eigenem Fenster (Bedrock kennt keine Errungenschaften für
// Addons). Andere Themen melden, was nur sie wissen:
//   emit("feat", { player, id: "kingdoms/forge" })            zählt auf der Strichliste und verleiht den Fortschritt dieses Namens
//   emit("feat", { player, id: "adventure/all_constellations", step: "bear" })    ein Teil von mehreren
//   answer("meter", ({ player, id }) => …)                    Zahlen, die sie selbst führen (Liste oben in meters.js)
//   answer("enchantments", ({ item }) => ["lifesteal"])       eigene Verzauberungen auf einem Gegenstand
//   answer("worn", ({ player }) => [Kennungen])               angelegter Schmuck
//   answer("owner", ({ entity }) => Kennung des Spielers)     wem ein Tier oder Soldat gehört
// Welche Kennungen es gibt, steht in der Java-Mod (`Achievements.grant`) und in data/progress.js (Ziel „f“ und „#…“).
// Erreichtes erfährt man mit `on("achievement", ({ player, id, frame, xp }) => …)` (die Heldenerfahrung dafür gibt hero/level.js).
import "./feats.js";
import "./menu.js";
import "./watch.js";
