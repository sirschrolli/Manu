// Das Fenster des Wegkompasses in sechs Zuständen: was darin steht, und seine Formulardaten fürs Nachzeichnen (tools/fenster.py PAKET PROTOKOLL ZIEL).
import { EquipmentSlot } from "@minecraft/server";
import { pretendDevice } from "../core/device.js";
import { decides } from "../core/menu.js";
import { compassWith, openCompass, STONE } from "../story/waystones.js";
import { open, scene } from "./lib/augen.js";
import { probe } from "./lib/probe.js";

const WINDOW = "gui.kingdomsatwar.waystone_compass.";
/** Namen der Steine (ohne: der seiner Landschaft) und wie weit sie weg sind */
const NAMES = ["Heimat", undefined, "Burg Falkenstein am See", "Turm", undefined, "Hafen der tausend Schiffe", "Mine", "Drachenhort"];
const AWAY = [[240, -30], [-90, -200], [30, 260], [700, 700], [-1500, 100], [60, -45], [400, -900], [-330, 330]];

probe("Kompassfenster", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Annika" });
  const gear = me.getComponent("minecraft:equippable");
  open();
  pretendDevice(me, "KeyboardAndMouse");
  let seen;
  decides(me, window => void (seen = window));
  const stone = dimension.getBlock({ x: at.x + 2, y: at.y, z: at.z });
  stone.setType(STONE);
  await wait(3);
  /** Öffnet das Fenster mit den ersten `count` Steinen; `worlds`: Nummer -> andere Welt */
  const show = async (title, count, goal, yaw, worlds = {}) => {
    const stack = compassWith(Array(count).fill(stone), goal), state = JSON.parse(stack.getDynamicProperty("kaw:stones"));
    // (nur die Merkliste des Kompasses bekommt die Namen, nicht der Stein: Sonst hieße er in der nächsten Probe noch so)
    state.list.forEach((one, i) => Object.assign(one, { x: at.x + AWAY[i][0], z: at.z + AWAY[i][1], n: NAMES[i] ?? one.n, d: worlds[i] ?? one.d }));
    stack.setDynamicProperty("kaw:stones", JSON.stringify(state));
    gear.setEquipment(EquipmentSlot.Mainhand, stack);
    me.setRotation({ x: 0, y: yaw });
    await wait(5);
    scene(title);
    seen = undefined;
    await openCompass(me);
    await wait(2);
    return JSON.stringify(seen?.body ?? "");
  };
  const says = (body, ...keys) => keys.filter(key => !body.includes(key));

  equal(says(await show("leer, Blick nach Norden", 0, -1, 180), `${WINDOW}no_target`, `${WINDOW}to_north`, "direction.kingdomsatwar.north\"", `${WINDOW}spawn`, `${WINDOW}free_hint`), [], "ohne Steine: kein Ziel, wohin man blickt, der Weltspawn");
  // die längste Richtung: Sie braucht zwei Zeilen, der Rat vier; dann darf „0/8 Wegsteine“ nicht auch noch darunterstehen (ob alles passt, sagt tools/fenster.py --pruefen)
  equal((await show("leer, Blick nach Nordwesten", 0, -1, 135)).includes(`${WINDOW}count`), false, "ohne Steine steht der Rat statt der Zahl der Steine da");
  equal(says(await show("ohne Ziel, Blick nach Nordosten", 3, -1, -135), `${WINDOW}no_target`, "direction.kingdomsatwar.northeast\""), [], "die Blickrichtung stimmt");
  const aimed = await show("mit Ziel, Blick nach Süden", 5, 0, 0);
  equal([says(aimed, "Heimat", `${WINDOW}distance"`), aimed.includes("no_target") || aimed.includes("to_north")], [[], false], "mit Ziel: sein Name und wie weit es ist");
  await show("acht Steine, Ziel mit langem Namen", 8, 5, 70);
  equal(says(await show("Ziel in einer anderen Welt", 4, 2, -90, { 2: "minecraft:nether" }), "Burg Falkenstein am See", `${WINDOW}dimension.nether`), [], "ein Ziel im Nether");
  ok(!!seen, "das Fenster war offen");
  stone.setType("minecraft:air");
}, { seconds: 30 });
