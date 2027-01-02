// Die Rollen der Krieger unter den Namen von Java (war/WarriorRole). Eine eigene Datei, von der nichts anderes abhängt: Die übersetzten Klassen fragen schon beim Laden danach.
import { ROLES } from "../realm/roles.js";

class Role {
  constructor(own) {
    this.own = own;
  }
  id() {
    return this.own.id;
  }
  attack() {
    return this.own.attack;
  }
  health() {
    return this.own.health;
  }
  speed() {
    return this.own.speed;
  }
  beast() {
    return !!this.own.beast;
  }
  archer() {
    return !!this.own.archer;
  }
  crossbow() {
    return !!this.own.crossbow;
  }
  ranged() {
    return !!this.own.ranged;
  }
  support() {
    return !!this.own.support;
  }
  mounted() {
    return !!this.own.mounted;
  }
  patrols() {
    return !!this.own.walks;
  }
  static values() {
    return Object.values(WarriorRole);
  }
}
export const WarriorRole = Object.fromEntries(Object.keys(ROLES).map(id => [id.toUpperCase(), new Role(ROLES[id])]));
Object.defineProperty(WarriorRole, "values", { value: Role.values, enumerable: false });
/** Kennung der Rolle -> dieselbe unter dem Namen von Java */
export const roleOf = id => WarriorRole[id.toUpperCase()];

