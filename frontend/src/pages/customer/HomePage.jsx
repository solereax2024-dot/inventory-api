import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { ProductCard } from "../../components/catalog";
import { apiRequest } from "../../utils/api";
import { selectNewArrivalColorways } from "../../utils/homeNewArrivals";
import { getPaginationItems } from "../../utils/pagination";
import { getHomeHeroImages } from "../../utils/homeHeroImages";
import { trackMetaEvent } from "../../utils/tracking";
import "../../styles/home-page.css";

const EMPTY_SETTINGS = {
  heroVisible: false,
  heroTitle: "",
  heroSubtitle: "",
  heroImageUrl: "",
  heroImageUrls: [],
  mobileHeroImageUrls: [],
  heroButtonLabel: "Shop now",
  heroButtonUrl: "/collections",
  newArrivalsVisible: true,
  newArrivalsTitle: "New Arrivals",
  newArrivalProductIds: [],
  featuredVisible: true,
  featuredTitle: "Featured Picks",
  featuredProductIds: [],
};

function loadProducts(ids, compact = false) {
  if (!Array.isArray(ids) || !ids.length) return Promise.resolve([]);
  const params = new URLSearchParams();
  ids.forEach((id) => params.append("ids", String(id)));
  return apiRequest(`/api/public/products/${compact ? "catalog-by-ids" : "by-ids"}?${params.toString()}`)
    .then((data) => Array.isArray(data) ? data : []);
}

function HomeProductSection({ title, products, onReserveClick, sectionClassName, perColorway = false }) {
  const [page, setPage] = useState(1);
  const pageSize = 8;
  const totalPages = Math.max(1, Math.ceil(products.length / pageSize));
  const currentPage = Math.min(page, totalPages);
  const paginationItems = getPaginationItems(currentPage, totalPages);
  const visibleProducts = perColorway ? products.slice((currentPage - 1) * pageSize, currentPage * pageSize) : products;
  if (!products.length) return null;
  return (
    <section className={`home-product-section ${sectionClassName || ""}`}>
      <div className="home-section-heading">
        <div><span className="home-section-eyebrow">SOLE REAX PH</span><h2>{title}</h2></div>
        <Link to="/collections" className="home-section-link">View all <span aria-hidden="true">→</span></Link>
      </div>
      <div className="home-product-grid">
        {visibleProducts.map((product) => (
          <ProductCard
            key={`home-${sectionClassName}-${product.id}-${product.primaryColorway || product.mainColor || "DEFAULT"}`}
            product={product}
            onReserveClick={onReserveClick}
            metaLayout="legacy"
            initialColorway={perColorway ? product.primaryColorway : undefined}
            showColorwayName={perColorway}
          />
        ))}
      </div>
      {perColorway && totalPages > 1 ? (
        <nav className="pagination-inline home-pagination" aria-label={`${title} pages`}>
          <ul className="pagination-numbers pages-items">
            {currentPage > 1 ? (
              <>
                <li className="pages-item pages-item-first"><button type="button" className="page-number-btn page-nav-btn" onClick={() => setPage(1)} aria-label="First page">«</button></li>
                <li className="pages-item pages-item-prev"><button type="button" className="page-number-btn page-nav-btn" onClick={() => setPage(currentPage - 1)} aria-label="Previous page">‹</button></li>
              </>
            ) : null}
            {paginationItems.map((item) => item.type === "ellipsis" ? (
              <li key={item.value} className="pages-item page-ellipsis" aria-hidden="true">…</li>
            ) : (
              <li key={item.value} className={`pages-item ${currentPage === item.value ? "current" : ""}`}>
                <button type="button" className={`page-number-btn ${currentPage === item.value ? "active" : ""}`} onClick={() => setPage(item.value)} aria-current={currentPage === item.value ? "page" : undefined}>{item.value}</button>
              </li>
            ))}
            {currentPage < totalPages ? (
              <>
                <li className="pages-item pages-item-next"><button type="button" className="page-number-btn page-nav-btn" onClick={() => setPage(currentPage + 1)} aria-label="Next page">›</button></li>
                <li className="pages-item pages-item-last"><button type="button" className="page-number-btn page-nav-btn" onClick={() => setPage(totalPages)} aria-label="Last page">»</button></li>
              </>
            ) : null}
          </ul>
        </nav>
      ) : null}
    </section>
  );
}

export default function HomePage({ onCatalogNavChange = () => {} }) {
  const navigate = useNavigate();
  const [settings, setSettings] = useState(EMPTY_SETTINGS);
  const [newArrivals, setNewArrivals] = useState([]);
  const [featuredProducts, setFeaturedProducts] = useState([]);
  const [isLoading, setIsLoading] = useState(true);
  const [loadError, setLoadError] = useState(false);
  const [heroIndex, setHeroIndex] = useState(0);
  const [carouselPaused, setCarouselPaused] = useState(false);
  const [reducedMotion, setReducedMotion] = useState(() => typeof window.matchMedia === "function" && window.matchMedia("(prefers-reduced-motion: reduce)").matches);
  const [isMobile, setIsMobile] = useState(() => typeof window.matchMedia === "function" && window.matchMedia("(max-width: 680px)").matches);

  const heroImages = getHomeHeroImages(settings, isMobile);
  const currentHeroIndex = heroImages.length ? heroIndex % heroImages.length : 0;

  useEffect(() => {
    if (typeof window.matchMedia !== "function") return undefined;
    const media = window.matchMedia("(max-width: 680px)");
    const update = () => setIsMobile(media.matches);
    media.addEventListener("change", update);
    update();
    return () => media.removeEventListener("change", update);
  }, []);

  useEffect(() => {
    if (typeof window.matchMedia !== "function") return undefined;
    const media = window.matchMedia("(prefers-reduced-motion: reduce)");
    const update = () => setReducedMotion(media.matches);
    media.addEventListener("change", update);
    return () => media.removeEventListener("change", update);
  }, []);

  useEffect(() => {
    if (!settings.heroVisible || heroImages.length < 2 || carouselPaused || reducedMotion) return undefined;
    const timer = window.setInterval(() => setHeroIndex((index) => (index + 1) % heroImages.length), 5000);
    return () => window.clearInterval(timer);
  }, [settings.heroVisible, heroImages.length, carouselPaused, reducedMotion]);

  useEffect(() => {
    let cancelled = false;
    apiRequest("/api/public/catalog/facets")
      .then((data) => {
        if (cancelled) return;
        const brands = Array.isArray(data?.brands) ? data.brands.filter(Boolean) : [];
        onCatalogNavChange({
          brandOptions: ["ALL", ...brands],
          brandFilter: "ALL",
          onBrandChange: (brand) => navigate(`/collections${brand && brand !== "ALL" ? `?brand=${encodeURIComponent(brand)}` : ""}`),
        });
      })
      .catch(() => {
        if (!cancelled) onCatalogNavChange({ brandOptions: ["ALL"], brandFilter: "ALL", onBrandChange: () => navigate("/collections") });
      });
    return () => { cancelled = true; };
  }, [navigate, onCatalogNavChange]);

  useEffect(() => {
    let cancelled = false;
    setIsLoading(true);
    apiRequest("/api/public/homepage")
      .then(async (data) => {
        const loadedSettings = { ...EMPTY_SETTINGS, ...(data || {}) };
        const [arrivals, featured] = await Promise.all([
          loadedSettings.newArrivalsVisible ? loadProducts(loadedSettings.newArrivalProductIds, true).catch(() => []) : Promise.resolve([]),
          loadedSettings.featuredVisible ? loadProducts(loadedSettings.featuredProductIds).catch(() => []) : Promise.resolve([]),
        ]);
        if (cancelled) return;
        setSettings(loadedSettings);
        setNewArrivals(selectNewArrivalColorways(arrivals, loadedSettings.newArrivalSelections));
        setFeaturedProducts(featured);
      })
      .catch(() => {
        if (!cancelled) setLoadError(true);
      })
      .finally(() => {
        if (!cancelled) setIsLoading(false);
      });
    return () => { cancelled = true; };
  }, []);

  useEffect(() => {
    trackMetaEvent("ViewContent", { content_type: "editorial_homepage", page_path: "/" });
  }, []);

  const openReservePage = (productId, initialColorway, preferredSize = "") => {
    const params = new URLSearchParams();
    if (initialColorway) params.set("colorway", initialColorway);
    if (preferredSize) params.set("size", preferredSize);
    navigate(`/reserve/${productId}?${params.toString()}`, {
      state: { fromCollectionsQuery: "", fromCollectionsPath: "/" },
    });
  };

  const hasEditorialContent = settings.heroVisible || newArrivals.length > 0 || featuredProducts.length > 0;
  const heroLinkIsExternal = /^https?:\/\//i.test(settings.heroButtonUrl || "");

  return (
    <main className="editorial-home">
      {settings.heroVisible ? (
        <section className={`home-hero${heroImages.length ? " has-image" : ""}`} aria-label="Homepage banner">
          {heroImages.length ? <img className="home-hero-image" src={heroImages[currentHeroIndex]} alt="" /> : null}
          <div className="home-hero-shade" />
          <div className="home-hero-copy">
            <span className="home-hero-eyebrow">SOLE REAX PH · CURATED FOR YOU</span>
            <h1>{settings.heroTitle || "Find your next favorite pair"}</h1>
            {settings.heroSubtitle ? <p>{settings.heroSubtitle}</p> : null}
            {settings.heroButtonLabel ? (heroLinkIsExternal
              ? <a className="home-hero-button" href={settings.heroButtonUrl} target="_blank" rel="noreferrer">{settings.heroButtonLabel}<span aria-hidden="true">→</span></a>
              : <Link className="home-hero-button" to={settings.heroButtonUrl || "/collections"}>{settings.heroButtonLabel}<span aria-hidden="true">→</span></Link>) : null}
          </div>
          {heroImages.length > 1 ? (
            <div className="home-hero-controls" aria-label="Banner controls">
              <button type="button" onClick={() => { setHeroIndex((currentHeroIndex - 1 + heroImages.length) % heroImages.length); setCarouselPaused(true); }} aria-label="Previous banner">‹</button>
              <span aria-live={carouselPaused || reducedMotion ? "polite" : "off"}>{currentHeroIndex + 1} / {heroImages.length}</span>
              <button type="button" onClick={() => { setHeroIndex((currentHeroIndex + 1) % heroImages.length); setCarouselPaused(true); }} aria-label="Next banner">›</button>
              {!reducedMotion ? <button type="button" onClick={() => setCarouselPaused((paused) => !paused)} aria-label={carouselPaused ? "Play banner rotation" : "Pause banner rotation"}>{carouselPaused ? "Play" : "Pause"}</button> : null}
            </div>
          ) : null}
        </section>
      ) : null}

      {isLoading ? (
        <div className="home-loading" role="status">Loading the latest from Sole Reax…</div>
      ) : (
        <>
          <HomeProductSection title={settings.newArrivalsTitle || "New Arrivals"} products={newArrivals} onReserveClick={openReservePage} sectionClassName="new-arrivals" perColorway />
          <HomeProductSection title={settings.featuredTitle || "Featured Picks"} products={featuredProducts} onReserveClick={openReservePage} sectionClassName="featured-picks" />
          {!hasEditorialContent ? (
            <section className="home-empty-state">
              <span className="home-section-eyebrow">WELCOME TO SOLE REAX PH</span>
              <h1>{loadError ? "Explore the collection" : "Discover your next favorite"}</h1>
              <p>{loadError ? "Browse the shop while we refresh the homepage." : "Fresh finds and curated picks are on the way. Explore the full collection in the meantime."}</p>
              <Link className="home-hero-button" to="/collections">Shop all products <span aria-hidden="true">→</span></Link>
            </section>
          ) : null}
        </>
      )}
    </main>
  );
}

