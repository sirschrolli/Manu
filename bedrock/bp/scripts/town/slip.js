// Der Klick nach dem Klick. In unseren Fenstern klickt man mit derselben Maustaste, mit der man zuschlägt. Bedrock schließt ein Fenster bei jedem Knopfdruck, und das nächste ist über einen Realm
// erst nach einer Viertelsekunde da: Der zweite eines Doppelklicks trifft dann den Händler, mit dem man gerade spricht. Der schreit, die Wachen kommen, der Gesandte erklärt den Krieg, und mit einem
// guten Schwert liegt der Mann tot da. In Java bleibt das Fenster stehen. Darum gilt ein Hieb nicht, der noch dem Fenster gegolten haben kann – außer gegen Feinde.
import { GameMode, world } from "@minecraft/server";
import { onDamage } from "../core/damage.js";
import { slipped } from "../core/menu.js";
import { guard } from "../core/time.js";
import { isPlayer, owner, traits } from "../hero/foes.js";

/** Feind, Boss, Mini-Boss, Drache – und niemandes Gefährte */
const foe = target => /[EBMD]/.test(traits(target)) && !owner(target);
onDamage("Klick nach dem Klick", 0.1, hit => {
  if (hit.melee && !hit.scripted && isPlayer(hit.attacker) && !isPlayer(hit.target) && slipped(hit.attacker) && !foe(hit.target)) hit.cancel = true;
});
// Im Kreativmodus ist der Block vor ihm mit einem Schlag fort – gern das Banner, dessen Fenster er eben offen hatte
world.beforeEvents.playerBreakBlock.subscribe(guard("Klick nach dem Klick", event => {
  if (event.player.getGameMode() === GameMode.Creative && slipped(event.player)) event.cancel = true;
}));
