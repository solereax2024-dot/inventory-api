export function isPaddleProductType(productType) {
  const normalized = String(productType || "").trim().toUpperCase().replace(/[\s-]+/g, "_");
  return /^(?:PICKLEBALL_)?PADDLES?$/.test(normalized);
}
