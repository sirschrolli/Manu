// Nur zum Messen, gehört nicht zum Addon: zählt je Spieler, wie viele Textzeilen der Server ihm schickt, auch die des Spiels selbst, die sonst kein Script sieht (Punkteliste „netz“).
// `@minecraft/server-net` gibt es nur auf Mojangs Server und nur mit Erlaubnis: config/<Kennung des Moduls in manifest.json>/permissions.json mit {"allowed_modules": ["@minecraft/server",
// "@minecraft/server-net"]}. Darum läuft es als Serverpaket (bds.sh, Ordner „paket“): dort liegen das Addon mit seinen Proben, spieler und dieses hier in development_behavior_packs,
// dazu server.properties, diese Erlaubnis und worlds/probe mit level.dat (leveldat.py … gametest) und world_behavior_packs.json; die letzte Probe schreibt „PROBENENDE“.
import { system, world } from "@minecraft/server";
import { PacketId, beforeEvents } from "@minecraft/server-net";

beforeEvents.packetSend.subscribe(({ recipients }) => {
  const names = recipients.filter(player => player?.isValid).map(player => player.name);
  system.run(() => {
    const board = world.scoreboard.getObjective("netz") ?? world.scoreboard.addObjective("netz", "netz");
    for (const name of names) board.addScore(name, 1);
  });
}, { monitoredPacketIds: [PacketId.TextPacket] });
