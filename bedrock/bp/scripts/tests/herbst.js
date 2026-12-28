// Der Herbst ohne Eingriff in die Welt: Es regnet Laub, Windstöße treiben es vorbei, wer läuft, wirbelt es auf; die Ferne steht in warmem Licht. Kein Block ändert sich.
import { BlockVolume, Player, world } from "@minecraft/server";
import { particlesAlive } from "../core/fx.js";
import { nextStart } from "../events/calendar.js";
import { DAY } from "../events/clock.js";
import { pretend } from "../events/land.js";
import { checkSeason, haze } from "../events/seasons.js";
import { fogOf } from "../events/veil.js";
import { rewind } from "./lib/ereignisse.js";
import { probe } from "./lib/probe.js";

probe("Herbst", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ name: "Herbstkind" });
  const before = world.getAbsoluteTime(), roof = new BlockVolume({ x: at.x - 14, y: at.y + 7, z: at.z - 14 }, { x: at.x + 14, y: at.y + 7, z: at.z + 14 });
  const real = Player.prototype.spawnParticle, leaves = [];
  Player.prototype.spawnParticle = function (id, ...rest) {
    if (this.id === me.id && id.includes("tinted_leaves")) leaves.push(rest[0].y - at.y);
    return real.call(this, id, ...rest);
  };
  try {
    dimension.fillBlocks(roof, "minecraft:oak_leaves");
    pretend.biome = "forest";
    // --- mitten im Herbst, am Vormittag
    world.setAbsoluteTime((nextStart("autumn") + 10) * DAY + 4000);
    await wait(3);
    checkSeason();
    await wait(200);
    const rain = leaves.length;
    ok(rain >= 60, `in zehn Sekunden rieselt es ${rain}-mal`);
    ok(particlesAlive(me) > 60 && particlesAlive(me) < 520, `${particlesAlive(me)} Blätter zugleich`);
    equal(fogOf(me), "autumn_2", "die Ferne in warmem Licht");
    // --- ein Windstoß treibt es auf Augenhöhe vorbei
    leaves.length = 0;
    await wait(480);
    ok(leaves.some(y => y > 0.5 && y < 4.5), "ein Windstoß treibt Laub vorbei");
    // --- wer läuft, wirbelt es auf
    leaves.length = 0;
    await act("goto", { x: at.x + 0.5, y: at.y, z: at.z + 9.5 }, 1);
    await wait(40);
    ok(leaves.some(y => y > 0 && y < 0.5), "beim Laufen wirbelt es auf");
    // --- früh am Morgen Nebel, in der Wüste nichts davon
    equal([haze("autumn", 1, 23000), haze("autumn", 0.3, 6000), haze("winter", 1, 6000), haze("winter", 0.5, 6000), haze("summer", 1, 6000)], ["autumn_mist", "autumn_1", "winter", undefined, undefined], "der Dunst der Jahreszeiten");
    pretend.biome = "desert";
    await wait(45);
    equal(fogOf(me), "", "in der Wüste ist kein Herbst");
    equal(dimension.getBlock({ x: at.x + 3, y: at.y + 7, z: at.z + 3 })?.typeId, "minecraft:oak_leaves", "kein Block hat sich geändert");
  } finally {
    Player.prototype.spawnParticle = real;
    pretend.biome = undefined;
    dimension.fillBlocks(roof, "minecraft:air");
    await rewind(before, wait);
    checkSeason();
  }
}, { seconds: 60 });
