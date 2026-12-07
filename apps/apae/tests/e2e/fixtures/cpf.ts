import { randomInt } from "node:crypto";

let sequence = 0;

function calculateDigit(digits: string, factor: number): number {
  const sum = [...digits].reduce(
    (total, digit, index) => total + Number(digit) * (factor - index),
    0,
  );
  const remainder = (sum * 10) % 11;
  return remainder === 10 ? 0 : remainder;
}

/** Gera um CPF numérico válido e distinto para cada chamada nesta execução. */
export function generateCpf(): string {
  const uniqueSeed = (Date.now() + sequence++ + randomInt(1_000_000))
    .toString()
    .slice(-9)
    .padStart(9, "0");
  const firstDigit = calculateDigit(uniqueSeed, 10);
  const secondDigit = calculateDigit(`${uniqueSeed}${firstDigit}`, 11);

  return `${uniqueSeed}${firstDigit}${secondDigit}`;
}

export function isValidCpf(cpf: string): boolean {
  const digits = cpf.replace(/\D/g, "");

  if (!/^\d{11}$/.test(digits) || /^(\d)\1{10}$/.test(digits)) {
    return false;
  }

  return (
    calculateDigit(digits.slice(0, 9), 10) === Number(digits[9]) &&
    calculateDigit(digits.slice(0, 10), 11) === Number(digits[10])
  );
}
