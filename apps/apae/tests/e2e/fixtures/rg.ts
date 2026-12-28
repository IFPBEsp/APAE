import { randomInt } from "node:crypto";

let sequence = 0;

export function generateRg(): string {
  return (Date.now() + sequence++ + randomInt(1_000_000))
    .toString()
    .slice(-9)
    .padStart(9, "0");
}
