// Die 16 Farben: Farbstoffe, Farbwerte, Namen (kaw.color.<name>).
import { t } from "../core/text.js";

export const DYES = {
  white: 0xf9fffe, orange: 0xf9801d, magenta: 0xc74ebd, light_blue: 0x3ab3da, yellow: 0xfed83d, lime: 0x80c71f, pink: 0xf38baa, gray: 0x474f52,
  light_gray: 0x9d9d97, cyan: 0x169c9c, purple: 0x8932b8, blue: 0x3c44aa, brown: 0x835432, green: 0x5e7c16, red: 0xb02e26, black: 0x1d1d21,
};
export const dyeItem = color => `minecraft:${color}_dye`;
export const colorName = color => t(`kaw.color.${color}`);
export const rgb = color => ({ red: (DYES[color] >> 16) / 255, green: (DYES[color] >> 8 & 255) / 255, blue: (DYES[color] & 255) / 255 });
/** Banner haben in Bedrock nur einen Datenwert, und den sieht ein Script nicht – der Befehl schon (0 schwarz … 15 weiß). */
export const BANNERS = ["black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray", "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange", "white"];
