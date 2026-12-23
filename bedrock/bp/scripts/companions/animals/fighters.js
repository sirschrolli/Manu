// Gans und Wildschwein (GooseEntity, WildBoarEntity): friedlich, bis man eines angreift – dann kommt die ganze Schar. Junge fliehen nur.
import { creature } from "../creatures.js";
import { isYoung } from "../pets.js";
import { angered, fighter, stillAngry } from "./temper.js";

const GOOSE = "kingdomsatwar:goose", BOAR = "kingdomsatwar:wild_boar";
fighter(GOOSE, { rage: "rage", hit: "attack", cry: ["entity.goose.hiss", 1, 1], calm: 3 });          // nach einem Zwicken gibt sie sich meist zufrieden
fighter(BOAR, { rage: "rage", hit: "attack", cry: ["entity.wild_boar.angry", 1, 1], lift: 0.25 });      // die Hauer schleudern hoch
creature([GOOSE, BOAR], {
  every: 20,
  hurt: angered,
  tick(state) {
    if (!isYoung(state.pet)) stillAngry(state);
  },
});
