// Die Monster der Dungeons: Jedes hat seinen gewöhnlichen Hieb und ein bis drei Künste. Abklingzeit, Reichweite, Ausholen und Nachspiel stehen in
// data/combat.js (aus der Java-Mod gelesen), was geschieht, in den Dateien daneben.
import { clipTicks, play } from "../../../core/body.js";
import { onDamage } from "../../../core/damage.js";
import { report } from "../../../core/time.js";
import { DUNGEON } from "../../../data/combat.js";
import { beast } from "../../fight.js";
import { sees } from "../../foes.js";
import { pace } from "../../pace.js";
import { dealing } from "../../strike.js";

/** Wer Abstand hält, schlägt nie zu, auch nicht in die Enge getrieben. */
const SHY = new Set();
onDamage("Dungeon: ohne Hieb", 4, hit => {
  if (hit.melee && SHY.has(hit.attacker.typeId) && !dealing()) hit.cancel = true;
});

/**
 * `dungeon("scarab", { leap: (f, t) => …, swarm: { act, control: false } }, { struck(f, opfer) })`: Name der Kunst wie in Java -> ihr Ablauf. `struck` läuft
 * nur nach dem gewöhnlichen Hieb. `stay: [6, 12]`: hält Abstand und kämpft nur mit seinen Künsten – heran führt ihn das Spiel wie zum Nahkampf, zurück
 * weicht es ihn (tools/kaw/minds), dazwischen bleibt er stehen; seine Hiebe zählen nicht.
 */
export function dungeon(name, skills, { struck, stay, ...more } = {}) {
  const arts = {};
  if (stay) {
    SHY.add(`kingdomsatwar:${name}`);
    const { think } = more;
    more.think = (f, foe) => {
      think?.(f, foe);
      const far = foe ? f.distanceTo(foe) : Infinity;
      pace(f.mob, "Abstand", far >= stay[0] && far <= stay[1] && sees(f.mob, foe) ? 0 : 1);
    };
  }
  DUNGEON[name].skills.forEach((skill, i) => {
    const own = typeof skills[skill.name] === "function" ? { act: skills[skill.name] } : skills[skill.name];
    if (!own) return report("Dungeon", `${name} fehlt die Kunst ${skill.name}`);
    arts[skill.name] = {
      windup: skill.windup, recover: skill.recover, reach: skill.reach, sight: skill.sight, root: skill.root, control: skill.root,
      cooldown: [Math.max(5, skill.cooldown - skill.windup - skill.recover), skill.cooldown / 4], first: () => 20 + Math.random() * skill.cooldown / 2,
      ...(clipTicks(name, `skills_${i}`) ? { clip: `skills_${i}` } : {}), ...own,
    };
    return undefined;
  });
  beast(`kingdomsatwar:${name}`, {
    sure: true, passing: ["flag_blend"], ...more, arts,                       // („flag_blend“: eingeigelt, gerollt, hinter dem Schild – die wenigsten haben es)
    struck(f, victim, hit) {
      if (f.phase !== "idle") return;
      if (clipTicks(name, "attack")) play(f.mob, "attack");              // (Frostgeist, Funkenteufel, Knochenrufer und Klagegeist holen nicht aus: Sie haben nur ihre Künste)
      struck?.(f, victim, hit);
    },
  });
}
/** Zahl einer Art aus ihrer Java-Klasse, etwa num("coral_golem", "WAVE_RADIUS"). */
export const num = (name, key) => DUNGEON[name].num[key];
