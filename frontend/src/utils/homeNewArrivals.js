import { normalizeColorwayValue } from "./colorway.js";

export function selectNewArrivalColorways(products, selections) {
  const productsById = new Map((products || []).map((product) => [Number(product.id), product]));
  if (Array.isArray(selections) && selections.length) {
    return selections.flatMap((selection) => {
      const product = productsById.get(Number(selection.productId));
      if (!product) return [];
      const colorway = normalizeColorwayValue(selection.colorway || product.primaryColorway || product.mainColor);
      return [{ ...product, primaryColorway: colorway }];
    });
  }
  return (products || []).map((product) => ({
    ...product,
    primaryColorway: normalizeColorwayValue(product.primaryColorway || product.mainColor),
  }));
}

