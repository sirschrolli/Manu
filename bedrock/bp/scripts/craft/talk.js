// Jemanden ansprechen (Händler, Priester): `talk("kingdomsatwar:priest", (wesen, player) => …)`. Damit am Handy ein Knopf „Sprechen“ erscheint, hat das Wesen
// den Baustein minecraft:interact (bp/entities/handwerk.patch.json) mit dem Ereignis „kaw:talk“. Wer gemeint ist, wenn mehrere danebenstehen, weiß
// core/tap.js: der, der getippt hat – nicht der, der am nächsten steht.
export { tappable as talk } from "../core/tap.js";
