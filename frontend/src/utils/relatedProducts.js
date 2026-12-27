import { getColorwayDetails } from "./colorway.js";

export function relatedCatalogPaths(product, colorway) {
  if (!product) return [];
  const details = getColorwayDetails(product, colorway);
  return [
    ["brand", product.brand],
    ["category", details.category],
    ["department", details.department],
    ["productType", details.productType],
  ].filter(([, value]) => String(value || "").trim())
    .map(([key, value]) => {
      const params = new URLSearchParams({ [key]: value.trim(), page: "1", pageSize: "24" });
      return `/api/public/catalog?${params}`;
    });
}

export function rankRelatedProducts(product, colorway, candidates) {
  if (!product) return [];
  const base = getColorwayDetails(product, colorway);
  const normalize = (value) => String(value || "").trim().toLowerCase();
  const seen = new Set([String(product.id)]);

  return candidates.filter((candidate) => {
    if (candidate?.id == null || seen.has(String(candidate.id))) return false;
    seen.add(String(candidate.id));
    return true;
  }).map((candidate) => {
    const details = getColorwayDetails(candidate, candidate.primaryColorway || candidate.stocks?.[0]?.colorway || "DEFAULT");
    let score = 0;
    const reasons = [];
    if (normalize(product.brand) && normalize(product.brand) === normalize(candidate.brand)) {
      score += 5;
      reasons.push("Same brand");
    }
    if (normalize(base.category) && normalize(base.category) === normalize(details.category)) {
      score += 3;
      reasons.push("Same category");
    }
    if (normalize(base.department) && normalize(base.department) === normalize(details.department)) {
      score += 2;
      reasons.push("Same sizing");
    }
    if (normalize(base.productType) && normalize(base.productType) === normalize(details.productType)) score += 1;
    return { product: candidate, score, reasons: reasons.slice(0, 2) };
  }).filter((entry) => entry.score > 0)
    .sort((a, b) => b.score - a.score || (a.product.name || "").localeCompare(b.product.name || ""))
    .slice(0, 8);
}
