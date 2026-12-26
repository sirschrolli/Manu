// Was klingt zugleich? Die zweite Hälfte der Bosse, siehe klangbild.js.   BETA=1 TESTS=klangbild2 … 1300
import { BOSSES } from "../../data/music.js";
import { fights, ring } from "../lib/klangbild.js";
import { probe } from "../lib/probe.js";

const names = Object.keys(BOSSES).filter(name => name !== "realm_lord");
probe("Klangbild 2", async ({ player, dimension, wait }) => {
  const { me } = await player({ name: "Ohr", mode: "Creative" });
  const place = await ring(me, dimension, wait);
  await fights(names.slice(names.length / 2), me, dimension, wait, place);
  place.clean();
}, { seconds: 1300 });
