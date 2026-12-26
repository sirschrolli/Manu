// Was ein Drache aus eigenem Antrieb tut (die Ziele aus DragonEntity): seinem Herrn folgen – zu Fuß oder fliegend, wenn er weit weg oder hoch
// oben ist –, neben ihm landen, umherstreifen, ihn verteidigen, am Boden und in der Luft kämpfen und auf Befehl des Horns in den Krieg fliegen.
import { play } from "../../core/body.js";
import { alive, hurt } from "../../core/combat.js";
import { sound } from "../../core/fx.js";
import { chance, clamp, dist, dot, facing, flat, norm, rand, sub } from "../../core/vec.js";
import { clear } from "../../core/ray.js";
import { later } from "../../core/time.js";
import { isAlly, isFoe, mayFight, presentOwner } from "../bond.js";
import { forgetFlight, groundAt, onFloor, seldom, settle, steer } from "../wings.js";
import { ROAM, SIT, FOLLOW, flies, keepDistance, maxTurn, ridden, setLage, stageOf, toOrders } from "./data.js";
import { middleOf, mouthOf, startBreath } from "./breath.js";
import { leaveLand, takeLand } from "./errand.js";
import { IDLE_TICKS, RETREAT_HEALTH, canWar, nearestEnemy, retreat } from "./war.js";

const voice = (state, name, volume = 1) => sound(state.dragon.dimension, `kaw.entity.${name}`, state.dragon.location, { volume: volume + stageOf(state).scale, pitch: stageOf(state).pitch + rand(-0.05, 0.05) });

export function roar(state) {
  if (state.breath > 0) return;
  play(state.dragon, flies(state) ? "roar_air" : "roar", { quiet: true });
  voice(state, `${state.element}_dragon.roar`);
}

// ------------------------------------------------------------------------------------------- Abheben und Landen
export function takeOff(state) {
  if (!stageOf(state).fly || flies(state)) return false;
  setLage(state, "flying");
  forgetFlight(state);
  state.dragon.applyImpulse({ x: 0, y: 0.5, z: 0 });
  voice(state, "dragon.flap", 0.6);
  return true;
}

export function land(state) {
  forgetFlight(state);
  state.path = undefined;
  toOrders(state);
}

/** Berührt er den Boden, legt er nach ein paar Ticks die Flügel an. */
function touchDown(state) {
  state.flight++;
  if (state.flight > 20 && onFloor(state.dragon, 0.25, state)) {
    if (++state.ground > 5) land(state);
  } else state.ground = 0;
}

// ------------------------------------------------------------------------------------------- Gegner
const FOE_RANGE = 48;
const validFoe = state => {
  const { foe, dragon } = state;
  if (!alive(foe) || foe.dimension.id !== dragon.dimension.id || dist(foe.location, dragon.location) > FOE_RANGE) return false;
  return !(foe.typeId === "minecraft:player" && ["Creative", "Spectator"].includes(foe.getGameMode()));
};
/** Dieser Gegner ist jetzt dran (wenn der Drache kämpfen darf). */
export function face(state, foe) {
  if (!foe?.isValid || state.order || ridden(state) || state.saved.mode === SIT) return;
  if (state.saved.owner !== undefined ? !mayFight(state.dragon, foe) : foe.typeId === state.dragon.typeId) return;
  if (state.foe?.id === foe.id) return;
  state.foe = foe;
  state.fight = { air: flies(state), circling: true, ticks: 0, stuck: 0, bite: 0, orbit: angle(state.dragon.location, foe.location) };
}
const angle = (at, center) => Math.atan2(at.z - center.z, at.x - center.x);

/** Erreicht das Maul das Ziel (vor dem Drachen, auch ein Stück darunter oder unter dem Hals)? */
function canBite(state, foe) {
  const { scale } = stageOf(state), mouth = mouthOf(state), box = foe.getAABB();
  const off = axis => Math.max(0, Math.abs(mouth[axis] - box.center[axis]) - box.extent[axis]);
  return Math.hypot(off("x"), off("z")) < 1.7 * scale + 0.5 && off("y") < 1.8 * scale + 0.5
    || dist(state.dragon.location, foe.location) < 2.2 * scale + box.extent.x + 0.8;
}
const sees = (state, foe) => {
  const eye = mouthOf(state), to = middleOf(foe);
  return dist(eye, to) < 1 || clear(state.dragon.dimension, eye, to);
};

function bite(state, foe) {
  const { fight } = state;
  if (fight.bite > 0) fight.bite--;
  if (fight.bite > 0 || state.breath > 0 || !canBite(state, foe) || !sees(state, foe)) return false;
  fight.bite = 20;
  showBite(state, foe);
  hurt(foe, stageOf(state).attack, state.dragon);
  return true;
}
/** Wohin er schnappt: tief hinab, hinab, geradeaus, hinauf, hoch hinauf (tools/kaw/entity_looks.py gibt dazu, was Hals, Kopf und Brust anders machen). */
const AIMED = ["bite_deep", "bite_down", undefined, "bite_up", "bite_high"];
/** Der Kopf schnellt dorthin, wo der Gegner ist: hinab zu kleinen, hinauf zu fliegenden. */
export function showBite(state, foe) {
  play(state.dragon, flies(state) ? "bite_air" : "bite", { quiet: true });
  voice(state, "dragon.bite", 0.4);
  if (!foe?.isValid) return;
  const aim = AIMED[2 + Math.round(clamp((middleOf(foe).y - mouthOf(state).y) / (1.5 * stageOf(state).scale), -1, 1) * 2)];
  if (aim) play(state.dragon, aim, { quiet: true });
}

/** Der Odem, wenn das Ziel in Reichweite und vor dem Maul ist. */
function breathe(state, foe) {
  const { range } = stageOf(state);
  if (!range || state.breath > 0 || state.cooldown > 0 || !chance(0.2)) return;
  const far = dist(state.dragon.location, foe.location);
  if (far < 2.5 || far > range + 2) return;
  const to = sub(foe.getHeadLocation(), mouthOf(state)), level = norm({ x: to.x, y: 0, z: to.z });
  // am Boden muss er sich zuwenden, im Flug dreht er den Hals weit zur Seite
  if (dot(facing(state.dragon.getRotation().y), level) < (flies(state) ? 0.1 : 0.45) || !sees(state, foe)) return;
  startBreath(state, norm(to));
}

/** Höhe des Bodens unter dem Ziel; nie tiefer als ein Stück darüber fliegen. */
const above = (state, { x, y, z }, least = 1.2) => ({ x, y: Math.max(y, groundAt(state.dragon.dimension, { x, y, z }) + least), z });

/** In der Luft: um das Ziel kreisen und speien, dann herabstoßen und beißen, wieder hinauf. */
function airFight(state, foe) {
  const { fight, dragon } = state, { scale } = stageOf(state), t = foe.location;
  fight.ticks++;
  if (fight.circling) {
    fight.orbit += 0.045;
    const r = 6 + 4 * scale, a = fight.orbit + 0.6;
    steer(dragon, state, above(state, { x: t.x + Math.cos(a) * r, y: t.y + 3.5 + 2.5 * scale, z: t.z + Math.sin(a) * r }), 0.62, { turn: maxTurn(state), look: t });
    const breathed = state.cooldown > 0 && state.breath <= 0;
    if (fight.ticks > 30 && breathed || fight.ticks > 70) Object.assign(fight, { circling: false, ticks: 0 });
  } else {
    steer(dragon, state, above(state, { ...t, y: t.y + foe.getAABB().extent.y * 0.8 }, 0.6), 0.85, { turn: maxTurn(state) * 1.6, slow: 4, look: t });
    if (fight.ticks > 60) climb(state, foe);
  }
}
function climb(state, foe) {
  Object.assign(state.fight, { circling: true, ticks: 0, orbit: angle(state.dragon.location, foe.location) });
}

/** Steht ihm einer unter dem Hals, weicht er ein, zwei Schritte zurück, bis er ihn wieder vor dem Maul hat – aber nie über eine Kante. */
function stepBack(state, foe) {
  const { dragon } = state, { scale } = stageOf(state), at = dragon.location;
  if (flat(at, foe.location) >= 3 * scale - 0.6 || Math.abs(foe.location.y - at.y) > 2 * scale || !dragon.isOnGround) return;
  const ahead = facing(dragon.getRotation().y), behind = { x: at.x - ahead.x * (1.1 * scale + 0.6), y: at.y, z: at.z - ahead.z * (1.1 * scale + 0.6) };
  if (Math.abs(groundAt(dragon.dimension, behind) - at.y) > 1.2) return;
  dragon.applyImpulse({ x: -ahead.x * 0.11, y: 0, z: -ahead.z * 0.11 });
}

function fight(state) {
  const { foe, dragon } = state, stage = stageOf(state);
  state.fight.age = (state.fight.age ?? 0) + 1;
  if (!flies(state)) {
    // hinlaufen und beißen macht das Verhalten selbst; hier: Odem, und in die Luft, wenn es am Boden nicht geht
    breathe(state, foe);
    if (state.fight.age % 2 === 0) stepBack(state, foe);
    if (state.fight.age % 5) return;
    const at = dragon.location, far = dist(at, foe.location), reach = 3 * stage.scale + foe.getAABB().extent.x + 0.9;
    const moved = state.fight.at ? dist(state.fight.at, at) : 1;
    state.fight.at = at;
    state.fight.stuck = far > reach + 0.6 && moved < 0.25 ? state.fight.stuck + 5 : 0;
    const high = foe.location.y - groundAt(dragon.dimension, foe.location) > 2.5 || foe.location.y - at.y > 4;
    if (stage.fly && (high || state.fight.stuck >= 40 || far > 18)) {
      state.fight.air = true;
      climb(state, foe);
      takeOff(state);
    }
    return;
  }
  airFight(state, foe);
  breathe(state, foe);
  if (bite(state, foe) && !state.fight.circling) climb(state, foe);
}

// ------------------------------------------------------------------------------------------- Beim Herrn bleiben
const grounded = owner => owner.isOnGround || owner.isInWater || owner.location.y - groundAt(owner.dimension, owner.location) < 0.6;

function follow(state, owner) {
  const { dragon } = state, at = dragon.location, to = owner.location, level = flat(at, to), keep = keepDistance(state);
  const still = seldom(state, "still", 4, () => grounded(owner));
  const close = level < keep + 4;
  if (still && close && level > keep * 0.5 && onFloor(dragon, 0.25, state)) return land(state);
  const up = level > 12 ? 3 : still && level < 10 + keep ? -0.5 : 1.5;
  // neben dem Herrn landen, nicht auf ihm: mit Abstand (der Hals reicht weit nach vorn)
  const away = level > 1 ? norm({ x: at.x - to.x, y: 0, z: at.z - to.z }) : facing(dragon.getRotation().y + 90);
  const spot = { x: to.x + away.x * (keep + 1), y: to.y + up, z: to.z + away.z * (keep + 1) };
  steer(dragon, state, spot, clamp(level / 16, 0.7, 1.6) * 0.75, { turn: maxTurn(state), slow: 7, direct: close ? 14 : 2.5, look: close ? to : undefined });
}

/** Ab und zu eine Runde durch die Luft (streifende Drachen), nie weiter als vierzig Blöcke von dort, wo er bleiben soll. */
function roam(state) {
  const { dragon } = state, home = state.saved.home ?? dragon.location;
  state.path ??= { ticks: 0 };
  state.path.ticks++;
  if (!state.path.to || dist(dragon.location, state.path.to) < 3) {
    if (state.path.ticks > 300) state.path.to = { ...dragon.location, y: groundAt(dragon.dimension, dragon.location) - 0.5 };
    else {
      const a = rand(0, Math.PI * 2), r = rand(8, 24), from = flat(home, dragon.location) > 40 ? home : dragon.location;
      const x = from.x + Math.cos(a) * r, z = from.z + Math.sin(a) * r;
      state.path.to = { x, y: groundAt(dragon.dimension, { x, y: dragon.location.y, z }) + rand(6, 16), z };
    }
  }
  if (state.path.ticks > 600) return settle(dragon, state);
  steer(dragon, state, state.path.to, 0.5, { turn: maxTurn(state) });
}

// ------------------------------------------------------------------------------------------- Kriegsflug
/** Anflug hoch über dem Ziel, Sturzflug mit Brüllen, im Vorbeiflug der Odem, danach hinauf und herum. Ohne Ziel kreist er über dem Ort. */
function warFlight(state) {
  const { dragon, order } = state, stage = stageOf(state), at = dragon.location;
  if (!flies(state)) takeOff(state);
  const foe = state.foe;
  order.ticks++;
  order.roar = Math.max(0, order.roar - 1);
  if (!alive(foe)) {
    const c = order.at ?? at, r = 12 + stage.scale * 2;
    order.orbit += 0.045;
    order.phase = "approach";
    order.ticks = 0;
    return steer(dragon, state, { x: c.x + Math.cos(order.orbit) * r, y: seldom(state, "place", 20, () => groundAt(dragon.dimension, c)) + 15, z: c.z + Math.sin(order.orbit) * r }, 0.6, { turn: maxTurn(state) });
  }
  const t = foe.location, level = Math.max(0.1, flat(at, t)), away = { x: (at.x - t.x) / level, z: (at.z - t.z) / level };
  const phase = name => Object.assign(order, { phase: name, ticks: 0 });
  if (order.phase === "approach") {
    // seitlich versetzt hinauf, gut zehn Blöcke über dem Ziel und sechzehn davor
    const a = Math.atan2(away.z, away.x) + order.side * 0.5;
    const spot = above(state, { x: t.x + Math.cos(a) * 16, y: t.y + 10 + stage.scale * 2, z: t.z + Math.sin(a) * 16 }, 2.5);
    steer(dragon, state, spot, 0.85, { turn: maxTurn(state) });
    if (at.y - t.y > 7 && level > 9 && level < 22 || dist(at, spot) < 6 || order.ticks > 140) {
      phase("dive");
      order.end = undefined;
      if (!order.roar) {
        roar(state);
        order.roar = 200;
      }
    }
  } else if (order.phase === "dive") {
    // herab und knapp über das Ziel hinweg; der Endpunkt steht fest, sobald er nah ist (sonst pendelte er darüber hin und her)
    if (!order.end || dist(at, t) >= stage.range + 3) order.end = { x: t.x - away.x * 9, y: t.y + 3 + stage.scale, z: t.z - away.z * 9 };
    steer(dragon, state, above(state, order.end, 2.5), state.breath > 0 ? 0.6 : 1.1, { turn: maxTurn(state) * 1.3, slow: 3, lowest: 0.6 });
    const to = norm(sub(foe.getHeadLocation(), mouthOf(state)));
    if (state.breath <= 0 && dist(at, t) < stage.range + 6 && dot(facing(state.yaw), norm({ ...to, y: 0 })) > 0.3) startBreath(state, to);
    const leaving = state.v.x * (t.x - at.x) + state.v.z * (t.z - at.z) < 0;
    if ((level > 5 && leaving && order.ticks > 12 || dist(at, order.end) < 3) && state.breath <= 0 || order.ticks > 100) {
      phase("climb");
      order.side = -order.side;
      const ahead = facing(state.yaw);
      order.up = { x: at.x + ahead.x * 12, y: at.y + 8, z: at.z + ahead.z * 12 };
      nextPrey(state);
    }
  } else {
    steer(dragon, state, order.up ?? { ...at, y: at.y + 6 }, 0.9, { turn: maxTurn(state) });
    if (order.up && dist(at, order.up) < 4 || order.ticks > 40) phase("approach");
  }
}

/** Luftangriff: nach jedem Sturzflug ein anderer – zuerst die, die noch keinen abbekommen haben. */
function nextPrey(state) {
  const { order, foe } = state;
  if (!order.at) return;
  if (foe) order.struck.add(foe.id);
  const next = nearestEnemy(state, order.at, order.radius, e => !order.struck.has(e.id)) ?? nearestEnemy(state, order.at, order.radius, e => e.id !== foe?.id);
  if (next && order.struck.has(next.id)) order.struck = new Set(foe ? [foe.id] : []);
  if (next) state.foe = next;
}

/** Befehle verwalten: abgelaufen, schwer verwundet, Ziel gefallen, zu lange kein Gegner mehr (alle zehn Ticks). */
function warOrders(state) {
  const { order, dragon } = state;
  const health = dragon.getComponent("minecraft:health");
  if (!canWar(state) || order.left <= 0) return recall(state);
  order.left -= 10;
  takeLand(state);
  if (health.currentValue < health.effectiveMax * RETREAT_HEALTH) {
    recall(state);
    roar(state);
    return retreat(state);
  }
  if (order.target) {
    if (alive(state.foe)) return;
    const next = nearestEnemy(state, order.last ?? dragon.location, 16);
    if (next) return void (state.foe = next);
    recall(state);
    return roar(state);
  }
  if (!alive(state.foe) || dist(state.foe.location, order.at) > order.radius + 8) state.foe = nearestEnemy(state, order.at, order.radius);
  order.idle = state.foe ? 0 : order.idle + 10;
  if (order.idle > IDLE_TICKS) recall(state);
}

/** Zurück zum Herrn (Befehl aufgehoben). */
export function recall(state) {
  state.order = undefined;
  state.foe = undefined;
  leaveLand(state.id);
}

// ------------------------------------------------------------------------------------------- Der Takt
/** Jeden Tick, solange er fliegt oder kämpft (ohne Reiter). */
export function act(state) {
  if (state.order) {
    if (state.foe?.isValid) state.order.last = state.foe.location;
    return warFlight(state);
  }
  if (state.foe && !validFoe(state)) state.foe = undefined;
  if (state.foe) {
    if (flies(state)) state.flight++;
    return fight(state);
  }
  if (!flies(state)) return;
  touchDown(state);
  if (!flies(state)) return;
  const owner = state.saved.mode === FOLLOW ? seldom(state, "owner", 10, () => presentOwner(state.dragon)) : undefined;
  if (state.saved.mode === ROAM) roam(state);
  else if (!owner?.isValid) settle(state.dragon, state);
  // Weiter fort als vier Chunks von jedem Spieler steht für Wesen die Zeit still: Dort bliebe er in der Luft stehen, bis ihn jemand holt
  else if (flat(owner.location, state.dragon.location) > 44) {
    if (state.flight % 10 === 0) comeAlong(state, owner);
  } else follow(state, owner);
}

/** Alle zehn Ticks: was als Nächstes zu tun ist. */
export function think(state) {
  const { dragon, saved } = state, stage = stageOf(state);
  if (state.order) return warOrders(state);
  leaveLand(state.id);
  if (state.foe || ridden(state)) return;
  if ((state.roar -= 10) <= 0) {
    state.roar = rand(600, 1800);
    if (saved.stage >= 3 && chance(1 / 3)) roar(state);
  }
  if (flies(state)) {                                                        // auch im Flug an der Seite seines Herrn hält er Wache
    const owner = saved.mode === FOLLOW ? presentOwner(dragon) : undefined;
    return void (owner && guard(state, owner));
  }
  if (saved.mode === ROAM) {
    if (stage.fly && chance(1 / 40)) {
      takeOff(state);
      state.path = undefined;
    }
    return;
  }
  if (saved.mode !== FOLLOW) return;
  const owner = presentOwner(dragon);
  if (!owner) return;
  guard(state, owner);
  if (state.foe) return;
  const at = dragon.location, to = owner.location, far = dist(at, to);
  if (far > 14 || to.y - at.y > 4) {
    if (far > 40) return comeAlong(state, owner);
    if (stage.fly && !(grounded(owner) && far < keepDistance(state) + 3)) takeOff(state);
  }
}

/** Sehr weit weg: Er kommt nach, wie ein Wolf – aber hoch in der Luft hinter seinem Herrn, wenn er schon fliegen kann. */
function comeAlong(state, owner) {
  const { dragon } = state, back = facing(owner.getRotation().y), keep = keepDistance(state) + 6;
  const high = stageOf(state).fly ? 9 : 0;
  const x = owner.location.x - back.x * keep, z = owner.location.z - back.z * keep;
  const spot = { x, y: Math.max(owner.location.y + high, high ? groundAt(owner.dimension, { x, y: owner.location.y + high, z }) + 3 : owner.location.y), z };
  if (!dragon.tryTeleport(spot, { checkForBlocks: true })) dragon.tryTeleport(owner.location, { checkForBlocks: true });
  forgetFlight(state);
  if (high) takeOff(state);
}

/** So nah am Herrn ist jedes Ungeheuer eine Gefahr; so weit reicht die Wache für eines, das es auf ihn abgesehen hat. */
const CLOSE = 10, WATCH = 20;
/** Hat es jemand auf ihn abgesehen? Wen ein Ungeheuer jagt, verrät das Spiel nicht – aber es schaut ihn an, und zwischen ihnen ist nichts. */
function stalks(foe, victim) {
  const way = sub(victim.getHeadLocation(), foe.getHeadLocation());
  return dot(foe.getViewDirection(), norm(way)) > 0.94 && clear(foe.dimension, foe.getHeadLocation(), victim.getHeadLocation());
}
/** Im Kreativmodus hat es niemand auf ihn abgesehen (in Java wacht der Drache nur gegen Ungeheuer, die einen von beiden schon jagen). */
const hunted = owner => !["Creative", "Spectator"].includes(owner.getGameMode());
/**
 * Wache: Ungeheuer, die seinem Herrn oder ihm zu nahe kommen, stellt er, bevor sie zuschlagen – auch Schützen, die von fern auf einen von beiden zielen. Nur, wenn es etwas zu
 * bewachen gibt: Sonst ginge ein eben geschlüpfter Drache auf jedes Ungeheuer los, das bloß in der Nähe steht, und wäre nach zwei Hieben tot (so geschah es im Film des Nutzers).
 */
function guard(state, owner) {
  const { dragon } = state;
  if (!hunted(owner) || dist(owner.location, dragon.location) >= 24) return;
  const threat = owner.dimension.getEntities({ location: owner.location, maxDistance: WATCH, families: ["monster"], closest: 8 })
    .find(e => isFoe(e) && !isAlly(dragon, e) && alive(e) && (dist(e.location, owner.location) < CLOSE ? sees(state, e) : stalks(e, owner) || stalks(e, dragon)));
  if (threat) prey(state, threat);
}
/** Macht ein Wesen für kurze Zeit zur Beute: Das Verhalten am Boden greift alles mit diesem Zeichen an. */
export function prey(state, foe) {
  face(state, foe);
  if (state.foe?.id !== foe.id || foe.hasTag("kaw_prey")) return;
  foe.addTag("kaw_prey");
  later(200, () => void (foe.isValid && foe.removeTag("kaw_prey")), "Beute");
}
