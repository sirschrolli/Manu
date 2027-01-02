// Dinge, die auf berechneter Bahn durch die Luft fliegen (Meteorit, Lavabombe): Das Wesen hat weder Schwere noch Hindernisse, jeden Tick bekommt
// es genau den Schwung bis zum nächsten Punkt seiner Bahn – so gleitet es auf jedem Gerät weich. Ankommen tut es pünktlich, auch wenn sein
// Stück der Welt gerade ruht.
//
//   launch(entity, { ticks, at: age => ort, trail(ort, age), land(entity) })
import { system } from "@minecraft/server";
import { guard } from "../core/time.js";

const flights = new Set();
let run;

function step() {
  for (const flight of [...flights]) {
    flight.age++;
    const { entity, ticks, age } = flight;
    if (age >= ticks) {
      flights.delete(flight);
      guard("Einschlag", flight.land)(entity);
      continue;
    }
    const next = flight.at(age + 1);
    if (entity?.isValid) {
      try {
        const { x, y, z } = entity.location;
        entity.clearVelocity();
        entity.applyImpulse({ x: next.x - x, y: next.y - y, z: next.z - z });
      } catch {
        // gerade entladen
      }
    }
    guard("Schweif", flight.trail)(flight.at(age), age, next);
  }
  if (!flights.size && run !== undefined) {
    system.clearRun(run);
    run = undefined;
  }
}

export function launch(entity, { ticks, at, trail = () => {}, land = () => {} }) {
  flights.add({ entity, ticks, at, trail, land, age: 0 });
  run ??= system.runInterval(guard("Flug", step), 1);
}
export const flying = () => flights.size;
