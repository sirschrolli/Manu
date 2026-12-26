// Dorfwachen: Schwertkämpfer und Bogenschützen, die ein Bauwerk auf den Dorfplatz stellt (Java: SoldierEntity.guardVillage). Sie haben keinen Herrn, gehen
// dort Streife, lassen sich nicht anwerben – und jagen jeden Vampir davon, den das Dorf nicht duldet. Wer auf einem Turm oder Wehrgang steht, hält dort die Stellung:
// Auf Streife fiel er von der Plattform.
import { ask, on } from "../../core/bus.js";
import { write } from "../../core/store.js";
import { rethink } from "../fighter.js";
import { foeRule } from "../sides.js";
import { OWN, person } from "./men.js";
import { HOLD, PATROL, TYPES } from "./types.js";

on("person_placed", ({ entity, place, high }) => {
  const type = entity.typeId.slice(14);
  if (!TYPES[type]) return;
  const { dimension, location: { x, y, z } } = entity;
  write(entity, OWN, { ...person(type), guard: String(ask("village_name", { dimension, at: place ?? entity.location }, "")) || "-", m: high ? HOLD : PATROL, p: [Math.floor(x), Math.floor(y), Math.floor(z)], ...(high && { y: Math.round(entity.getRotation().y) }) });
  rethink(entity);
});
foeRule((side, { kind, e }) => (side.guard && kind.player && ask("shunned", { player: e }, false) ? true : undefined));
