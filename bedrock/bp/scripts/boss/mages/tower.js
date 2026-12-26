// Der Turm und die Arkane Sphäre: Betritt jemand den Saal eines meditierenden Erzmagiers, zieht er ihn (samt allen im Saal und ihren Soldaten) in seine
// Arena. Fällt er dort, kehren alle mit der Beute in den Saal zurück; siegt er, sitzt er danach geheilt wieder in seinem Turm (MageArena in Java).
import { world } from "@minecraft/server";
import { on } from "../../core/bus.js";
import { t } from "../../core/text.js";
import { guard } from "../../core/time.js";
import { flat } from "../../core/vec.js";
import { allBosses, arenaWorld, fx, startArena, summonBoss, withArea } from "../core/index.js";

const SPHERE = "arcane_sphere";
/** So weit entfernt er sich von seinem Platz: im Saal eng, in der Sphäre weit. */
export const room = boss => (arenaWorld(boss.dimension) ? 12 : 7.5);

function flash(dimension, at, color) {
  fx.burst(dimension, "glow", { ...at, y: at.y + 1.2 }, { n: 40, radius: 0.6, speed: 3, color });
  fx.burst(dimension, "shadow", { ...at, y: at.y + 1 }, { n: 24, radius: 0.5, speed: 1.6, color: 0xc060ff });
}

/** Er erwacht: Wer im Saal steht, findet sich in der Sphäre wieder. Ist niemand da (ein Schütze von draußen), kämpft er in seinem Turm. */
export async function pull(boss) {
  if (boss.busy) return;
  boss.busy = true;
  const { dimension, id, color } = boss, home = { ...boss.home }, { element } = boss.def;
  try {
    const fight = arenaWorld(dimension) ? undefined : await startArena({
      world: SPHERE, stage: element, dimension, focus: home, loot: home, lair: { mage: element, at: [home.x, home.y, home.z], in: dimension.id, yaw: Math.round(boss.yaw) },
      pulled: t("message.kingdomsatwar.arena.pulled", boss.title),
      boss(sphere, center) {
        if (boss.valid) {
          flash(dimension, boss.pos, color);
          boss.leave();
        }
        return summonBoss(id, sphere, center, { home: center, yaw: 0, awaken: true });
      },
    });
    if (!fight && boss.valid && boss.state === "sleep") boss.awaken(home);
  } finally {
    boss.busy = false;
  }
}

on("arena_over", guard("Heimkehr des Magiers", async ({ lair, won }) => {
  if (!lair?.mage || won) return;
  const dimension = world.getDimension(lair.in), [x, y, z] = lair.at, home = { x, y, z }, id = `kingdomsatwar:${lair.mage}_mage`;
  await withArea(dimension, home, 16, async () => {
    // (er blieb im Turm, wenn der Kampf gar nicht erst begann)
    if (allBosses().some(boss => boss.id === id && boss.dimension.id === dimension.id && boss.home && flat(boss.home, home) < 2)) return;
    const boss = summonBoss(id, dimension, home, { home, yaw: lair.yaw, awaken: false });
    if (!boss) return;
    flash(dimension, home, boss.color);
    boss.sound("PORTAL_TRAVEL", 0.5, 1.6, home);
  });
}));
