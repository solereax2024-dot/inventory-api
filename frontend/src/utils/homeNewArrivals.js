import { normalizeColorwayValue } from "./colorway.js";

export function expandNewArrivalColorways(products) {
  return (products || []).flatMap((product) => {
    const colors = new Set((product.colorways || []).filter(Boolean).map(normalizeColorwayValue));
    colors.add(normalizeColorwayValue(product.primaryColorway || product.mainColor));
    if (colors.size > 1) colors.delete("DEFAULT");
    return [...colors].map((colorway) => ({ ...product, primaryColorway: colorway }));
  });
}

