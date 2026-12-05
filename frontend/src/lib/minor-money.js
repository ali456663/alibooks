export function formatMinorAmount(amount, language = "sv") {
  if (!Number.isSafeInteger(amount)) throw new Error("Invalid minor-unit amount.");
  const minor = BigInt(amount);
  const absolute = minor < 0n ? -minor : minor;
  const whole = new Intl.NumberFormat(language === "sv" ? "sv-SE" : "en-US").format(absolute / 100n);
  const fraction = String(absolute % 100n).padStart(2, "0");
  return `${minor < 0n ? "-" : ""}${whole}${language === "sv" ? "," : "."}${fraction} SEK`;
}

export function parseSekInputToMinor(raw) {
  const normalized = String(raw ?? "").trim().replace(/\s+/g, "").replace(",", ".");
  if (!/^\d+(?:\.\d{1,2})?$/.test(normalized)) return null;
  const [whole, frac = ""] = normalized.split(".");
  const minor = BigInt(whole) * 100n + BigInt(frac.padEnd(2, "0"));
  if (minor > BigInt(Number.MAX_SAFE_INTEGER)) return null;
  return Number(minor);
}
