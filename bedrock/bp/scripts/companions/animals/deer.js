// Rothirsch und Mondhirsch (DeerEntity, MoonStagEntity): scheu – aus sechzehn Blöcken fliehen sie vor jedem, der aufrecht geht und kein Futter in der
// Hand hält. Wer die Hindin angreift, sieht sie davonlaufen; der Hirsch mit Geweih stellt sich und ruft die anderen Hirsche. Der Mondhirsch frisst
// Seelenbeeren, und um sein Kristallgeweih glimmen Funken.
import { everyone } from "../../core/everyone.js";
import { particle } from "../../core/fx.js";
import { dist } from "../../core/vec.js";
import { creature } from "../creatures.js";
import { isYoung } from "../pets.js";
import { graze, startled } from "./herd.js";
import { angered, fighter, stillAngry } from "./temper.js";

const DEER = "kingdomsatwar:deer", MOON = "kingdomsatwar:moon_stag";
export const isStag = deer => deer.getProperty("kingdomsatwar:stag") === true;
/** Nur der ausgewachsene Hirsch kämpft. */
const fights = state => isStag(state.pet) && !isYoung(state.pet);

fighter([DEER, MOON], { rage: "rage", hit: "attack", cry: ["entity.deer.ambient", 1, 0.8], lift: 0.2, helps: fights });
creature([DEER, MOON], {
  every: 20,
  hurt(state, event) {
    startled(state);
    if (fights(state)) angered(state, event);
  },
  tick(state) {
    const { pet: deer } = state;
    if (stillAngry(state)) return;
    graze(state, "special", 20);
    if (deer.typeId !== MOON || !fights(state) || !everyone().some(p => p.dimension.id === deer.dimension.id && dist(p.location, deer.location) < 24)) return;
    particle(deer.dimension, "dust", { x: deer.location.x, y: deer.location.y + 1.9, z: deer.location.z }, { color: 0xBFE6FF, count: 2, spread: 0.35, speed: 0.01, size: 0.7 });
  },
});
