// Klingen gegen Spinnweben (Java: item/Blades): Alles mit Klinge zerschneidet Spinnweben und Sternenspinnweben – auch dort, wo man sonst nichts
// abbauen darf (Dungeons, Kampfwelten, Spiegelreich). Hämmer, Keulen, Speere und Stäbe sind keine Klingen, auch wenn sie für das Spiel als Schwert
// gelten (`minecraft:is_sword`). Wer ein Verbot ausspricht, fragt vorher:
//
//   world.beforeEvents.playerBreakBlock.subscribe(event => { if (cutsWeb(event)) return; … event.cancel = true; });
const WEBS = new Set(["minecraft:web", "kingdomsatwar:star_web"]);
export const isBlade = stack => !!stack && (stack.hasTag("kingdomsatwar:blades") || /^minecraft:\w+_sword$/.test(stack.typeId));
/** Zerschneidet er mit dem, was er in der Hand hält, gerade eine Spinnwebe? */
export const cutsWeb = ({ block, itemStack }) => WEBS.has(block.typeId) && isBlade(itemStack);
