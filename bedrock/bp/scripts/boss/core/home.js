// Wer einen Boss ruft, behält ihn; wer sich im Kampf verirrt, kommt zurück; und wenn niemand mehr kämpft: Heimkehr, Einschlafen, Heilen, seine Diener. Teil der Klasse Boss
// (boss.js).
import { emit } from "../../core/bus.js";
import { report, trail } from "../../core/time.js";
import { flat } from "../../core/vec.js";
import { hideBar } from "./bar.js";
import { fighter, middle } from "./foes.js";
import { impact } from "./fury.js";
import { burst } from "./fx.js";
import { clear, groundY } from "./space.js";

/** Was keinem Boss anhaftet: Sein Script führt ihn, da darf ihn nichts heben oder verbergen. */
const NEVER = ["levitation", "slow_falling", "jump_boost", "invisibility"];
/** Ein gerufener Boss bleibt, solange so nah bei ihm oder seinem Platz ein Spieler ist (Blöcke; mindestens anderthalb Kampfplätze). Erst wenn so lange (Ticks) keiner
 *  mehr da war, kehrt er heim und schläft ein oder verschwindet, wie es seine Art ist. */
const COMPANY = 64;
export const ALONE = 3600;
/** Verirrt (`astray`): so weit neben seinem Kampfplatz; so tief unter ihm und seinem Gegner, wenn er so lange (Ticks) keine Höhe gewinnt; im Abgrund gleich, auch wenn er schon
 *  steigt. */
const WIDE = 12, BELOW = 6, LATE = 160, ABYSS = 24, SOON = 40;
/** Erstarrt (`numb`): So lange (Ticks) rührte er sich in der Luft oder im Wasser nicht von der Stelle, obwohl er wollte, und so weit (Blöcke) ist kein Spieler. */
const NUMB = 40, REMOTE = 40;

/** So tief darf er unter seinem Platz sein, ohne dass es ihn wundert. */
const deepOf = boss => (typeof boss.def.deep === "function" ? boss.def.deep(boss) : boss.def.deep ?? BELOW);
/** Der Boden an seinem Platz; wo keiner mehr ist, der bei seinem Gegner. Wer im Wasser lebt oder schwebt, kehrt auf seine Höhe zurück. */
function foothold(boss) {
  const { home, target } = boss;
  if (boss.still === "ground") for (const at of [home, target?.isValid && target.location]) {
    const y = at && groundY(boss.dimension, { x: at.x, y: at.y + 0.6, z: at.z }, 3, 10);
    if (y === undefined) continue;
    if (at === home && home.y - y > 3) boss.home = { ...home, y };         // (dort ist jetzt eine Grube: Sie ist von nun an sein Platz)
    return boss.apart({ x: at.x, y, z: at.z });
  }
  return { ...home };
}

export const HOMING = {
  /**
   * Ist er erstarrt? Die Welt tickt nur ein paar Chunks um jeden Spieler und um das, was arena.js wach hält. Wer weiter hinausfliegt, nimmt keinen Anstoß mehr an und hinge dort, bis jemand
   * kommt – über dem Nichts also für immer. (Wird mit `astray` alle zehn Ticks gefragt.)
   */
  get numb() {
    const { pos, vel, stood } = this;
    this.stood = pos;
    if (this.mode === "ground" || !stood || Math.hypot(pos.x - stood.x, pos.y - stood.y, pos.z - stood.z) > 0.01) this.stiff = 0;
    else if (Math.hypot(vel.x, vel.y, vel.z) > 0.15) this.stiff += 10;
    if (this.stiff < NUMB || this.dimension.getPlayers({ location: pos, maxDistance: REMOTE }).length) return false;
    trail.note?.(`${this.name} war erstarrt, ${Math.round(flat(pos, this.home))} Blöcke neben seinem Platz`);
    return true;
  },
  /**
   * Hat er sich verirrt? Er ist ins Nichts gestürzt, weit neben seinen Kampfplatz geraten, oder er steckt unter ihm fest: unter einer schwebenden Insel, am Fuß einer Klippe, wohin er
   * einem Gegner nachsprang, der längst wieder oben ist. Wer dort unten noch jemanden vor sich hat, kämpft da weiter; wer Höhe gewinnt, findet selbst zurück. In Java prüft
   * das jeder Hüter für sich (`keepInArena` …), hier gilt es für alle. `def.deep`: So tief taucht er von sich aus.
   */
  get astray() {
    const { pos, home, def, target, numb } = this, deep = deepOf(this), far = flat(pos, home);
    if (numb) return true;
    if (pos.y < Math.min(this.dimension.heightRange.min + 2, home.y - 1)) return true;
    // (ein Drache fliegt von so weit her selbst heim)
    if (far > Math.max(this.reach, def.leash ?? 0) + WIDE && !(def.flies && this.state === "returning" && this.stateTicks < 600)) return true;
    const under = Math.min(home.y, target?.isValid ? target.location.y : home.y) - pos.y;
    if (under < deep || this.attack?.away) {
      this.depth = undefined;
      return false;
    }
    const abyss = under > Math.max(ABYSS, deep);
    if (this.depth === undefined || !abyss && under < this.depth - 3) [this.depth, this.sunk] = [under, 0];
    this.sunk += 10;
    return this.sunk >= (abyss ? SOON : LATE);
  },
  /** … dann vergeht er dort und steht im nächsten Augenblick wieder an seinem Platz; wer fliegt, stößt über ihm aus dem Himmel herab. `def.comeBack(boss)`: So sieht es bei ihm aus. */
  comeBack() {
    const { def, body, dimension } = this, element = def.element ?? def.fury?.element ?? "shadow";
    if (!dimension.isChunkLoaded(this.home)) return;                         // (dort ist noch kein Land, er fragt gleich wieder)
    if (this.attack) this.endAttack();
    this.depth = this.recoil = this.detour = undefined;
    this.blocked = this.lonely = this.stiff = 0;
    if (def.comeBack) def.comeBack(this);
    else {
      const at = foothold(this), high = def.flies ? 26 : this.flying ? 10 : 0;
      burst(dimension, element, this.center, { n: 40, radius: body.width * 0.6, speed: 4, size: 0.5 });
      this.sound("ENDERMAN_TELEPORT", 2, 0.6);
      impact(dimension, element, at, Math.max(1.2, body.width * 0.6));
      // (unter einem Dach nicht höher, als dort Platz ist)
      const top = { x: at.x, y: at.y + high + body.height, z: at.z }, open = !high || clear(dimension, { x: at.x, y: at.y + 0.5, z: at.z }, top);
      if (def.flies && open) this.setMode("air");
      this.place(open ? { x: at.x, y: at.y + high, z: at.z } : at);
      if (def.flies && open) this.vel = { x: 0, y: -0.5, z: 0 };
      burst(dimension, element, this.center, { n: 50, radius: body.width * 0.7, speed: 5, size: 0.5 });
      if (def.fury) this.say(def.fury.voice ?? "roar", 5, def.fury.pitch ?? 0.9);
      this.gesture("roar");
      this.shake(40, 0.4, 14);
    }
    this.idle = Math.max(this.idle, 24);
    if (this.target?.isValid) this.turnTo(this.target.location, 360);
    this.dirty = true;
  },
  /**
   * Jemand hat ihn gerufen – mit dem Ei, über das Spielleiter-Menü, mit einem Befehl (define.js): Er steht auf festem Boden, erwacht sofort, auch wer sonst erst
   * schläft, zeigt seine Leiste und bleibt. Wer dabeisteht, darf im Kreativmodus sein: Sobald einer ins Überleben wechselt, hat er einen Gegner.
   */
  appear() {
    this.called = true;
    const { x, y, z } = this.home, floor = this.entity.isInWater ? undefined : groundY(this.dimension, { x, y: y + 0.6, z }, 1, 40);
    if (floor !== undefined && Math.abs(floor - y) > 0.6) {                    // über einem Abhang oder im Fels gerufen
      this.home = { x, y: floor, z };
      this.place({ ...this.pos, y: this.pos.y + floor - y });
    }
    if (this.state === "sleep") this.awaken();
    this.save();
  },
  /** Gerufen, und irgendein Spieler ist noch in der Nähe, gleich in welchem Spielmodus? (Einmal je Sekunde nachgesehen.) */
  get awaited() {
    if (!this.called) return false;
    if (this.age >= (this.askAt ?? 0)) {
      this.askAt = this.age + 20;
      const maxDistance = Math.max(COMPANY, this.reach * 1.5), near = location => this.dimension.getPlayers({ location, maxDistance }).length > 0;
      this.watched = near(this.pos) || !!this.home && near(this.home);
    }
    return this.watched;
  },
  /** Ohne Gegner behält er im Auge, wer ihn gerufen hat. */
  regard() {
    if (this.age % 10 === 0) this.guest = this.dimension.getPlayers({ location: this.pos, maxDistance: COMPANY, closest: 1 })[0];
    const { guest } = this;
    if (!guest?.isValid) return;
    this.lookAt(guest);
    if (this.angleTo(guest.location) > 40) this.turnTo(guest.location, 3);
  },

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
    this.alone++;
    const { even } = this.def;
    if (this.age % 20 === 0 && !even) this.heal(this.health.effectiveMax * 0.02);      // (nur die Drachen heilen auf dem Heimweg)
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
      if (even || this.share >= 0.99) this.setState("slumber");      // (Drachen heilen erst aus; die anderen legen sich gleich hin und sind dann heil)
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
    this.called = false;                                   // (lange allein: Wer jetzt noch da ist, schläft und erwacht wie jeder andere)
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
   * Einmal je Sekunde: Tränke und Zustände prallen ab – alle, mit `immune: ["wither"]` nur diese (und was ihn hebt oder verbirgt), mit `immune: false` keiner. Und er heilt:
   * wen Java zu den gewöhnlichen Feinden zählt (`hard`), ein halbes Leben, sobald ihn fünf Sekunden niemand trifft, auch wenn jemand danebensteht; die anderen zwei von hundert,
   * wenn ihn zehn Sekunden niemand trifft und keiner in der Nähe ist (HardCombat) – keiner, solange er brennt. Ganz ohne Gegner kommt dazu, was er sich selbst gönnt:
   * `rest` Lebenspunkte nach zehn Sekunden (`restAfter` Ticks).
   */
  recover() {
    const { immune } = this.def;
    if (immune !== false) for (const { typeId } of this.entity.getEffects()) {
      const name = typeId.replace("minecraft:", "");
      if (!Array.isArray(immune) || immune.includes(name) || NEVER.includes(name)) this.entity.removeEffect(typeId);
    }
    if (!this.fighting && this.state !== "returning" || this.share >= 1) return;
    const { rest, restAfter = 200 } = this.def, quiet = this.age - this.lastHurt;
    if (rest && this.alone > restAfter) this.mend(rest);
    if (this.entity.getComponent("minecraft:onfire")) return;
    if (this.body.hard) quiet >= 100 && this.mend(0.5);
    else if (quiet >= 200 && !this.dimension.getPlayers({ location: this.pos, maxDistance: 32 }).some(fighter)) this.heal(this.health.effectiveMax * 0.02);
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
      e.addTag("kaw_called");                                                  // (es kam nicht von selbst: mobs/lamplight.js)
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
