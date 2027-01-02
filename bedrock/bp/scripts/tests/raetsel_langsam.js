// Auf einem langsamen Realm kommt das Land eines Wahrzeichens beim ersten Mal nicht: Es entsteht dann beim nächsten. (Bis 1.0.10 war es damit abgehakt und fehlte für immer.)
import { shelves } from "../core/store.js";
import { construct, MARKS, STONE } from "../story/riddle.js";
import { beforeLoading, NotNow } from "../world/load.js";
import { probe } from "./lib/probe.js";

probe("raetsel_langsam", async ({ ok, equal, dimension, at, wait }) => {
  const sites = shelves.books.find(one => one.key === "kaw:riddles"), spot = { x: at.x + 6, y: at.y, z: at.z + 6 };
  const stones = () => dimension.getEntities ? [...Array(13 * 13 * 6).keys()].filter(i => dimension.getBlock({ x: spot.x - 6 + i % 13, y: spot.y - 2 + Math.floor(i / 169), z: spot.z - 6 + Math.floor(i / 13) % 13 })?.typeId === STONE).length : 0;
  let calls = 0;
  beforeLoading(id => {
    if (id.includes("raetsel") && ++calls === 1) throw new NotNow("Probe");
  });
  try {
    const before = sites.data.open.length;
    sites.data.open.push({ mark: [...MARKS][0], ...spot });
    sites.touch();
    await construct();
    equal([calls, sites.data.open.length - before, stones()], [1, 1, 0], "das Land kam nicht (Versuche, noch offen, Steine)");
    for (let i = 0; i < 80 && sites.data.open.length > before; i++) await wait(5);      // (alle zehn Sekunden sieht er von selbst nach)
    await construct();
    await wait(5);
    ok(calls >= 2 && sites.data.open.length === before, `beim nächsten Mal ist es abgearbeitet (${calls} Versuche, offen ${sites.data.open.length - before})`);
    equal(stones(), 1, "und der Rätselstein steht");
  } finally {
    beforeLoading(undefined);
  }
}, { seconds: 60 });
