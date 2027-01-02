// Die Riesenschildkröte (GiantTurtle): Wer sie angreift, vor dem zieht sie sich in den Panzer – fast alles prallt ab. Gezähmt (Seegras, Seetang)
// und gesattelt trägt sie zwei Reiter, taucht, wohin man schaut, und niemandem auf ihr geht die Luft aus. Springen: ein kräftiger Flossenschlag.
import { ItemStack } from "@minecraft/server";
import { hasPose, play, pose } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { onDamage } from "../../core/damage.js";
import { particle, sound } from "../../core/fx.js";
import { rand } from "../../core/vec.js";
import { owns } from "../bond.js";
import { onPress } from "../inputs.js";
import { isYoung, pet, petOf } from "../pets.js";
import { passengers, ridingOn } from "../ride.js";
import { consume } from "../touch.js";
import { later, now } from "../../core/time.js";

const TURTLE = "kingdomsatwar:giant_turtle";
/** So lange bleibt sie im Panzer; so viel kommt hindurch; so tief unter dem Meeresspiegel (63) gilt sie als abgetaucht. */
const HIDE = 100, THROUGH = 0.3, DEEP = 63 - 20, DASH = 40;
const saddledUp = turtle => turtle.hasComponent("minecraft:is_saddled");

function hide(state, ticks) {
  const { pet: turtle } = state, on = ticks > 0;
  state.hides = ticks;
  if (on === hasPose(turtle, "hiding")) return;
  pose(turtle, "hiding", on);
  if (!passengers(turtle).length) turtle.triggerEvent(on ? "kaw:be_still" : "kaw:be_free");
  if (!on) return;
  sound(turtle.dimension, "entity.giant_turtle.hide", turtle.location, { volume: 1.2, pitch: rand(0.9, 1.05) });
  particle(turtle.dimension, turtle.isInWater ? "bubble" : "poof", { ...turtle.location, y: turtle.location.y + 0.6 }, { count: 8, spread: 0.8, speed: 0.05 });
}
const PLAIN = new Set(["entityAttack", "projectile", "entityExplosion", "blockExplosion", "thorns", "contact", "fallingBlock", "anvil", "maceSmash"]);
// (vor ihrer angewachsenen Rüstung, mobs/armor.js: Was der Panzer durchlässt, ist schwach, und schwache Hiebe hält sie besser ab)
onDamage("Riesenschildkröte: Panzer", 107, hit => {
  if (hit.target.typeId === TURTLE && PLAIN.has(hit.cause) && hasPose(hit.target, "hiding")) hit.amount *= THROUGH;
});

function dropSaddle(turtle) {
  turtle.triggerEvent("kaw:saddle_off");
  turtle.dimension.spawnItem(new ItemStack("minecraft:saddle"), { ...turtle.location, y: turtle.location.y + 1.2 });
}
/** Mit Reitern: Im Wasser schwimmt sie frei, an Land kriecht sie; alle Reiter atmen. */
function carry(state, riders) {
  const { pet: turtle } = state, water = turtle.isInWater;
  if (state.hides) hide(state, 0);
  if (state.water !== water) {
    state.water = water;
    turtle.triggerEvent(water ? "kaw:be_ridden_water" : "kaw:be_ridden_land");
  }
  for (const rider of riders) {
    if (rider.typeId === "minecraft:player" && (state.age % 40 < 5 || !rider.getEffect("water_breathing"))) rider.addEffect("water_breathing", 60, { showParticles: false });
  }
  if (water && state.age % 20 < 5 && turtle.location.y < DEEP && riders[0].typeId === "minecraft:player") emit("feat", { player: riders[0], id: "adventure/giant_turtle_dive" });
}
onPress((player, button) => {
  const turtle = button === "jump" && ridingOn(player);
  if (!turtle || turtle.typeId !== TURTLE || !saddledUp(turtle) || now() < (petOf(turtle).dash ?? 0)) return;
  petOf(turtle).dash = now() + DASH;
  sound(turtle.dimension, "entity.giant_turtle.dash", turtle.location, { volume: 1.2 });
  if (turtle.isInWater) {
    play(turtle, "dash", { quiet: true });
    particle(turtle.dimension, "bubble", turtle.location, { count: 14, spread: 0.9, speed: 0.1 });
  }
  // Sie ist wieder bei Kräften: Das hört, wer auf ihr sitzt
  later(DASH, () => turtle.isValid && passengers(turtle).length && sound(turtle.dimension, "entity.giant_turtle.dash_ready", turtle.location, { volume: 0.8 }), "Flossenschlag");
});

pet(TURTLE, {
  food: ["minecraft:seagrass", "minecraft:kelp"], chance: 5, heal: 4, sits: false, tap: false, every: 5, hint: "kaw.begleiter.giant_turtle.hint",
  order: () => {},
  eats: state => sound(state.pet.dimension, "entity.giant_turtle.eat", state.pet.location, { volume: 1 }),
  rules: [
    {
      name: "saddle", when: ({ entity, player, item }) => item?.typeId === "minecraft:saddle" && owns(player, entity) && !saddledUp(entity) && !isYoung(entity),
      run({ entity, player, item }) {
        if (item?.typeId !== "minecraft:saddle" || saddledUp(entity)) return;
        consume(player);
        entity.triggerEvent("kaw:saddle_on");
        sound(entity.dimension, "mob.horse.leather", entity.location, { volume: 1 });
      },
    },
    { name: "shear", when: ({ entity, player, item }) => item?.typeId === "minecraft:shears" && owns(player, entity) && saddledUp(entity) && !passengers(entity).length, run: ({ entity }) => saddledUp(entity) && dropSaddle(entity) },
  ],
  hurt(state, event) {
    if (event.damageSource.damagingEntity && !passengers(state.pet).length) hide(state, HIDE);
  },
  tick(state) {
    const { pet: turtle } = state, riders = passengers(turtle);
    pose(turtle, "swimming", turtle.isInWater);
    if (riders.length) return carry(state, riders);
    if (state.water !== undefined) {
      state.water = undefined;
      turtle.triggerEvent("kaw:be_free");
    }
    if (state.hides) hide(state, Math.max(0, state.hides - 5));
    return undefined;
  },
  die: state => saddledUp(state.pet) && dropSaddle(state.pet),
});
