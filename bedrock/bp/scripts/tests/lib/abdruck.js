// Der Abdruck eines Dungeons: alles, was sich allein aus seinem Samen ergibt – Räume, Durchgänge, Fallen –, für jede Ebene auf ein paar Zeichen gebracht. Was schon
// steht, wird nie neu gebaut, ausgerechnet wird der Grundriss aber nach jedem Start neu. Käme in einer späteren Fassung etwas anderes heraus, stünden Leute, die
// gerade darin sind, zwischen Mauern, die nicht mehr zu ihm passen. (Läuft auch in der alten Fassung: tools/umzug.sh legt die Datei dort hinein.)
import { doorsOf } from "../../dungeon/floors.js";
import { layoutOf } from "../../dungeon/traps.js";

function hash(text) {
  let h = 0x811c9dc5;
  for (let i = 0; i < text.length; i++) h = Math.imul(h ^ text.charCodeAt(i), 0x01000193);
  return (h >>> 0).toString(36);
}
const plain = (key, value) => (typeof value?.getSerializedName === "function" ? value.getSerializedName() : value);
export function imprint(dungeon) {
  const { plan, index } = dungeon, floors = Array.from({ length: plan.floors }, () => []);
  for (const room of plan.rooms()) {
    const doors = [...doorsOf(plan, index, room)].map(({ link, dir, i, j, other, cells }) => [`${link}`, dir.x, dir.z, i, j, other?.id ?? -1, cells]), trap = layoutOf(dungeon, room);
    floors[room.floor]?.push([room.id, `${room.kind}`, `${room.form}`, room.i0, room.j0, room.i1, room.j1, doors, trap && Object.values({ ...trap, room: 0, type: `${trap.type}` })]);
  }
  return floors.map(rooms => hash(JSON.stringify(rooms, plain)));
}
