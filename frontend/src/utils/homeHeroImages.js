export function getHomeHeroImages(settings, isMobile) {
  const desktop = Array.isArray(settings?.heroImageUrls) ? settings.heroImageUrls.filter(Boolean) : [];
  if (!desktop.length && settings?.heroImageUrl) desktop.push(settings.heroImageUrl);
  const mobile = Array.isArray(settings?.mobileHeroImageUrls) ? settings.mobileHeroImageUrls.filter(Boolean) : [];
  return isMobile && mobile.length ? mobile : desktop;
}
