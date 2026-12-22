import { getColorwayImageUrl, normalizeColorwayValue, sanitizeColorways, sortColorways } from "./colorway.js";

export function toAvailablePopularProduct(product, topItem) {
  if (!product || !Array.isArray(product.stocks)) return null;

  const colorways = sortColorways(sanitizeColorways(product.stocks
    .filter((stock) => Number(stock?.quantity) > 0)
    .map((stock) => normalizeColorwayValue(stock?.colorway))));
  const preferred = topItem?.hasColorwayKey ? normalizeColorwayValue(topItem.colorwayKey) : "DEFAULT";
  const initialColorway = [preferred, ...colorways].find((colorway) =>
    colorways.includes(colorway) && getColorwayImageUrl(product, colorway)
  );
  if (!initialColorway) return null;

  return {
    ...product,
    colorways,
    _popularColorway: initialColorway,
    _popularUsesExactColorway: Boolean(topItem?.hasColorwayKey && initialColorway === preferred),
    _popularUniqueViews: topItem?.uniqueViews || 0
  };
}
