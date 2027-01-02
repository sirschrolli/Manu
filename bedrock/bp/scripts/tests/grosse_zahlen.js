// Rechnet das Spiel mit 64-Bit-Zahlen wie Java, auch bei einem Weltsamen unter null? (`BigInt.asUintN(64, x)` tut es in Minecraft nicht: gemessen auf 1.26.71.)
// Die erwarteten Werte stammen aus java.util.Random, nachgerechnet außerhalb des Spiels.
import { world } from "@minecraft/server";
import { JavaRandom, signed, worldSeed } from "../world/random.js";
import { probe } from "./lib/probe.js";

const SEED = -4172144997902289642n;

probe("Große Zahlen", async ({ ok, equal }) => {
  const r = new JavaRandom(SEED);
  equal([r.next(32), r.int(100), r.int(64), String(r.long()), r.double()], [1377526227, 90, 7, "-6898795425718669121", 0.1639099224551691], "Javas Zufallszahlen aus einem Samen unter null");
  equal(Number(BigInt.asUintN(32, SEED)), 3097261334, "die unteren 32 Bit eines Samens unter null");
  equal(String(signed(14274599075807261974n)), String(SEED), "in 64 Bit mit Vorzeichen");
  equal(String(SEED & 0xFFFFFFFFFFFFFFFFn), "14274599075807261974", "in 64 Bit ohne Vorzeichen");
  equal(String((SEED & 0xFFFFFFFFFFFFFFFFn) >> 33n), "1661782045", "ohne Vorzeichen geschoben");
  ok(String(worldSeed()) === String(BigInt(world.seed)), "der Samen dieser Welt kommt ganz an");
  console.warn(`[KAW] ZAHLEN Samen ${world.seed}; asUintN(64, -5) = ${BigInt.asUintN(64, -5n)}`);
});
