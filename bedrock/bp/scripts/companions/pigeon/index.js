// Die Brieftaube (CarrierPigeon): in Dörfern zu Hause, mit Körnern leicht zu gewinnen (geduckt, jeder dritte Bissen). Zahm trägt sie Post (post.js):
// mit Papier, einem Buch oder einer Karte in der Hand antippen, wählen, wer es bekommen soll, und dazulegen, was sie noch tragen kann.
import { play } from "../../core/body.js";
import { actionbar, t } from "../../core/text.js";
import { bird, birdOrder, cry, perch, takeOff, wake } from "../birds.js";
import { extraCompanions, owns } from "../bond.js";
import { isYoung, pet, petOf } from "../pets.js";
import { PIGEON, flightsOf, travels } from "./ledger.js";
import { errand, stray } from "./post.js";
import { isBundle, isMail, offer } from "./window.js";

export { PIGEON };
export const SEEDS = ["wheat_seeds", "melon_seeds", "pumpkin_seeds", "beetroot_seeds", "torchflower_seeds", "pitcher_pod"].map(id => `minecraft:${id}`);

bird(PIGEON, {
  cruise: 0.5, radius: 7, height: 8, air: [160, 360], ground: [500, 1200], flee: 3, follow: 4, landing: 1.8, circle: 2.4, rest: "sit",
  flap: ["entity.carrier_pigeon.flap", 0.6], cry: "call", peck: "peck", task: errand,
  spot: (id, block) => (block.isLiquid ? undefined : /fence|wall$|_log$|planks|bricks|stairs|slab/.test(id) ? 0.5 : 0),
});
pet(PIGEON, {
  food: SEEDS, chance: 3, heal: 4, hint: "kaw.begleiter.carrier_pigeon.hint",
  rest: "sit", order: birdOrder, eats: state => play(state.pet, "peck", { quiet: true }),
  load: state => stray(state) || wake(state),
  rules: [{
    name: "mail", when: ({ entity, player, item }) => (isMail(item?.typeId) || isBundle(item?.typeId)) && owns(player, entity) && !isYoung(entity) && !travels(entity),
    run({ entity, player, item }) {
      if (isBundle(item?.typeId)) actionbar(player, "§7", t("kaw.begleiter.post.no_bundle"));
      else if (isMail(item?.typeId)) offer(player, entity);
    },
  }],
  shy(state, player) {
    if (!takeOff(state)) return;
    cry(state);
    actionbar(player, "§7", t("message.kingdomsatwar.carrier_pigeon.shy"));
  },
  tick: (state, owner) => state.errand || perch(state, owner),
});
export const isTravelling = entity => !!petOf(entity)?.errand;
// Im Buch der Gefährten steht auch, wer gerade mit Post unterwegs ist
extraCompanions(player => flightsOf(player).map(flight => ({ text: { translate: `entity.${PIGEON}.name` }, info: t("kaw.begleiter.post.underway", flight.rn) })));
