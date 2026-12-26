// Das Namensbuch der Soldaten – mittelalterliche Namen, die auf Deutsch und Englisch passen (SoldierNames).
import { pick } from "../../core/vec.js";

const MEN = ("Albrecht Konrad Heinrich Gunther Lothar Wolfram Dietrich Friedrich Ulrich Bernhard Gottfried Rupert Siegfried Walther Eberhard Leopold Arnold Roland Tristan Parzival Gawain"
  + " Edmund Aldric Cedric Godric Oswin Berthold Hartmut Ludwig Otto Reinhard Volker Hagen Kuno Ortwin Benno Anselm Egon Theobald Wilhelm").split(" ");
const WOMEN = "Hildegard Mathilda Adelheid Gisela Brunhild Kunigunde Irmgard Ida Gertrud Elsbeth Richardis Hedwig Isolde Walburga Gunda Rosamund".split(" ");

export const randomName = woman => pick(woman ? WOMEN : MEN);
export const isWomanName = name => WOMEN.includes(name);
