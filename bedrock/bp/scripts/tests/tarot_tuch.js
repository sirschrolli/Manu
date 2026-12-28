// Das Tuch der Wahrsagerin (tools/kaw/tarot_ui.py): drei verdeckte Karten, die gezogene liegt danach offen da, mit Namen, Prophezeiung und Wirkung – und seine Formulardaten fürs
// Nachzeichnen (tools/fenster.py PAKET PROTOKOLL ZIEL).
import { ItemStack } from "@minecraft/server";
import { level } from "../core/effects.js";
import { hand } from "../core/coins.js";
import { pretendDevice } from "../core/device.js";
import { decides } from "../core/menu.js";
import { marked } from "../core/screen.js";
import { CLOTH, PAGES } from "../data/windows.js";
import { TAROT } from "../data/events.js";
import { ask } from "../core/bus.js";
import { openTarot, TELLER } from "../events/fortune.js";
import { open, scene } from "./lib/augen.js";
import { probe } from "./lib/probe.js";

probe("Tuch der Wahrsagerin", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Fragende" });
  const teller = dimension.spawnEntity(TELLER, { x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
  await wait(20);
  open();
  pretendDevice(me, "KeyboardAndMouse");
  scene("Die Wahrsagerin");
  const seen = [], path = [1];
  decides(me, window => {
    seen.push(window);
    return path.shift();
  });
  hand(me, new ItemStack("kingdomsatwar:silver_coin", 3));
  await openTarot(me, teller);
  const [first, second] = seen, card = TAROT.find(({ id }) => id === ask("tarot", { player: me }));
  if (!ok(first && second && card, `zwei Fenster, eine Karte: ${seen.length}, ${card?.id}`)) return teller.remove();
  const says = (window, place, ...keys) => keys.filter(key => !JSON.stringify(window.buttons[place]?.text ?? "").includes(key));
  equal([first.page, first.buttons.filter(({ run }) => run).length, says(first, CLOTH.price, "tarot.price"), says(first, CLOTH.choose, "tarot.choose")], [PAGES.tarot, 3, [], []], "drei Karten zur Wahl");
  equal([second.page, second.buttons.slice(0, 3).map(({ ready }) => ready)], [PAGES.tarot, ["§c§2", "§c§1", "§c§2"]], "die zweite liegt offen, die anderen dunkel");
  equal([second.buttons[1].icon, second.buttons[CLOTH.glows + 1].icon], [`textures/kaw/gui/tarot/${card.id}`, `textures/kaw/gui/fenster/tarot_schein_${card.id}`], "ihr Bild und ihr Schein");
  equal([says(second, CLOTH.name, `tarot.kingdomsatwar.${card.id}`), says(second, CLOTH.prophecy, `${card.id}.prophecy`), says(second, CLOTH.effect, `${card.id}.effect`), says(second, CLOTH.close, "tarot.close")], [[], [], [], []], "Name, Prophezeiung, Wirkung");
  equal(marked(me, "kaw:evT"), undefined, "keine zweite Karte groß im Bild");
  await wait(20);
  ok(!card.effect || level(me, card.effect) > 0 || me.getEffects().length > 0, `sie wirkt: ${card.id}`);      // (`level` kennt nur unsere eigenen Wirkungen, etwa das Glück; Stärke ist eine von Minecraft)
  teller.remove();
  for (const effect of me.getEffects()) me.removeEffect(effect.typeId);
}, { seconds: 30 });
