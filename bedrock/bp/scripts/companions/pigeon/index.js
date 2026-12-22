// Die Brieftaube (CarrierPigeon): in Dörfern zu Hause, mit Körnern leicht zu gewinnen (geduckt, jeder dritte Bissen). Zahm trägt sie Post.
import { play } from "../../core/body.js";
import { actionbar, t } from "../../core/text.js";

import { bird, birdOrder, cry, perch, takeOff, wake } from "../birds.js";
import { pet } from "../pets.js";

export const PIGEON = "kingdomsatwar:carrier_pigeon";
export const SEEDS = ["wheat_seeds", "melon_seeds", "pumpkin_seeds", "beetroot_seeds", "torchflower_seeds", "pitcher_pod"].map(id => `minecraft:${id}`);

bird(PIGEON, {
  cruise: 0.5, radius: 7, height: 8, air: [160, 360], ground: [500, 1200], flee: 3, follow: 4, landing: 1.8, circle: 2.4, rest: "sit",
  flap: ["entity.carrier_pigeon.flap", 0.6], cry: "call", peck: "peck",
  spot: (id, block) => (block.isLiquid ? undefined : /fence|wall$|_log$|planks|bricks|stairs|slab/.test(id) ? 0.5 : 0),
});
pet(PIGEON, {
  food: SEEDS, chance: 3, heal: 4, hint: "kaw.begleiter.carrier_pigeon.hint",
  rest: "sit", order: birdOrder, load: wake, eats: state => play(state.pet, "peck", { quiet: true }),
  shy(state, player) {
    if (!takeOff(state)) return;
    cry(state);
    actionbar(player, "§7", t("message.kingdomsatwar.carrier_pigeon.shy"));
  },
  tick: perch,
});

