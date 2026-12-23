// Die Monster der Dungeons: Jedes hat seinen gewöhnlichen Hieb und ein bis drei Künste. Abklingzeit, Reichweite, Ausholen und Nachspiel stehen in
// data/combat.js (aus der Java-Mod gelesen), was geschieht, in den Dateien daneben.
import { clipTicks, play } from "../../../core/body.js";
import { report } from "../../../core/time.js";
import { DUNGEON } from "../../../data/combat.js";
import { beast } from "../../fight.js";

/**
 * `dungeon("scarab", { leap: (f, t) => …, swarm: { act, control: false } }, { struck(f, opfer) })`: Name der Kunst wie in Java -> ihr Ablauf. `struck` läuft
 * nur nach dem gewöhnlichen Hieb.
 */
export function dungeon(name, skills, { struck, ...more } = {}) {
  const arts = {};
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
    sure: true, ...more, arts,
    struck(f, victim, hit) {
      if (f.phase !== "idle") return;
      play(f.mob, "attack");
      struck?.(f, victim, hit);
    },
  });
}
/** Zahl einer Art aus ihrer Java-Klasse, etwa num("coral_golem", "WAVE_RADIUS"). */
export const num = (name, key) => DUNGEON[name].num[key];
