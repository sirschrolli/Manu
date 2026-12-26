// Wenn niemand mehr kämpft: Heimkehr, Einschlafen, Heilen, seine Diener. Teil der Klasse Boss (boss.js).
import { emit } from "../../core/bus.js";
import { report } from "../../core/time.js";
import { flat } from "../../core/vec.js";
import { hideBar } from "./bar.js";
import { fighter, middle } from "./foes.js";
import { burst } from "./fx.js";

/** Was keinem Boss anhaftet: Sein Script führt ihn, da darf ihn nichts heben oder verbergen. */
const NEVER = ["levitation", "slow_falling", "jump_boost", "invisibility"];

export const HOMING = {
  giveUp() {
    if (this.attack) this.endAttack();
    this.target = undefined;
    this.lonely = 0;
    this.setState("returning");
    emit("boss_left", { boss: this.entity, id: this.id, lair: this.lair });
  },
  returns() {
    if (!this.home) return this.setState("slumber");
    const target = this.pickTarget();
    if (target && (!this.def.leash || flat(this.pos, this.home) < this.def.leash - 8)) {
      this.target = target;
      return this.setState("fight");
    }
    if (this.age % 20 === 0) this.heal(this.health.effectiveMax * 0.02);
    if (this.def.goHome) return this.def.goHome(this);
    const d = flat(this.pos, this.home);
    if (this.def.flies && this.mode === "ground" && d > 12 && this.entity.isOnGround) {
      this.setMode("air");
      this.vel = { x: 0, y: 0.8, z: 0 };
    }
    if (this.flying) {
      this.flyTo({ x: this.home.x, y: this.home.y + (d > 10 ? 10 : 0), z: this.home.z }, 0.6, 0.08, { floor: d > 10 ? 3 : 0 });
      if (d < 4 && this.pos.y - this.home.y < 3) this.setMode("ground");
    } else if (d > 3 && this.stateTicks < 1200) {
      this.chase(this.home, { stopAt: 1, speed: this.def.stride?.(this, d) ?? 2.16 * this.body.speed * this.body.speed });
    } else {
      this.stop();
      if (this.share >= 0.99) this.setState("slumber");
    }
  },
  /** Eingeschlafen: Der Kampf ist vergessen. Nester räumen ihn fort (def.slumber.vanish), andere schlafen an ihrem Platz weiter. */
  slumbers() {
    hideBar(this);
    this.dismiss();
    this.call("slumber", "end");
    emit("boss_asleep", { id: this.id, lair: this.lair, home: this.home });
    if (this.def.slumber?.vanish) {
      this.leave();
      return;
    }
    if (this.home) this.place(this.home);
    this.reset();
  },
  /** Alles auf Anfang: heil, erste Phase, schlafend. */
  reset() {
    if (this.attack) this.endAttack();
    this.rest();
    this.setMode(this.still);
    this.setState("sleep");
    this.phase = 1;
    this.stage = 0;
    this.lastStand = false;
    this.tough = 1;
    this.transition = this.dazed = 0;
    this.shielded = this.armored = false;
    this.scene = undefined;
    this.threat.clear();
    this.members.clear();
    this.jobs = [];
    this.fury?.reset();
    this.health.resetToMaxValue();
    hideBar(this);
    this.def.onReset?.(this);
    this.save();
  },
  /**
   * Einmal je Sekunde: Tränke und Zustände prallen ab – alle, mit `immune: ["wither"]` nur diese (und was ihn hebt oder verbirgt), mit `immune: false` keiner –,
   * und trifft ihn zehn Sekunden niemand und ist keiner in der Nähe, heilt er zwei von hundert (HardCombat).
   */
  recover() {
    const { immune } = this.def;
    if (immune !== false) for (const { typeId } of this.entity.getEffects()) {
      const name = typeId.replace("minecraft:", "");
      if (!Array.isArray(immune) || immune.includes(name) || NEVER.includes(name)) this.entity.removeEffect(typeId);
    }
    if (!this.fighting || this.age - this.lastHurt < 200 || this.share >= 1) return;
    if (this.dimension.getPlayers({ location: this.pos, maxDistance: 32 }).some(fighter)) return;
    this.heal(this.health.effectiveMax * 0.02);
  },
  dismiss() {
    for (const id of this.minions) {
      const e = this.known(id);
      if (e) {
        burst(e.dimension, "cloud", middle(e), { n: 10 });
        e.remove();
      }
    }
    this.minions.clear();
  },
  /** Ruft einen Diener herbei, der mit ihm vergeht. */
  summon(id, at, setup) {
    try {
      const e = this.dimension.spawnEntity(id, at);
      this.minions.add(e.id);
      this.dirty = true;                                                     // (gleich gespeichert: Auch nach einem Neustart geht er mit seinem Boss)
      setup?.(e);
      return e;
    } catch (error) {
      if (!/LocationInUnloaded|OutOfWorldBoundar/.test(String(error))) report(`Boss ${this.name}: Diener ${id}`, error);      // (dort ist das Land gerade nicht geladen)
      return undefined;
    }
  },
  minionCount() {
    for (const id of this.minions) if (!this.known(id)) this.minions.delete(id);
    return this.minions.size;
  },
};
