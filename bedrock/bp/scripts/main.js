// Kingdoms at War für Bedrock: lädt den Kern und danach die Themen. Jedes Thema meldet sich beim Laden selbst an.
import { world } from "@minecraft/server";
import "./core/lands.js";
import "./core/quiet.js";
import "./core/time.js";
import "./core/store.js";
import "./core/kinds.js";
import "./core/bus.js";
import "./core/damage.js";
import "./core/window.js";
import "./core/stats.js";
import "./core/effects.js";
import "./core/components.js";
import "./core/hub.js";
import "./themes.js";

world.afterEvents.worldLoad.subscribe(() => console.warn("[KAW] FERTIG"));
