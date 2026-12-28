import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { ProductCard } from "../../components/catalog";
import { apiRequest } from "../../utils/api";
import { trackMetaEvent } from "../../utils/tracking";
import "../../styles/home-page.css";

const EMPTY_SETTINGS = {
  heroVisible: false,
  heroTitle: "",
  heroSubtitle: "",
  heroImageUrl: "",
  heroButtonLabel: "Shop now",
  heroButtonUrl: "/collections",
  newArrivalsVisible: true,
  newArrivalsTitle: "New Arrivals",
  newArrivalProductIds: [],
  featuredVisible: true,
  featuredTitle: "Featured Picks",
  featuredProductIds: [],
};

function loadProducts(ids) {
  if (!Array.isArray(ids) || !ids.length) return Promise.resolve([]);
  const params = new URLSearchParams();
  ids.forEach((id) => params.append("ids", String(id)));
  return apiRequest(`/api/public/products/by-ids?${params.toString()}`)
    .then((data) => Array.isArray(data) ? data : []);
}

function HomeProductSection({ title, products, onReserveClick, sectionClassName }) {
  if (!products.length) return null;
  return (
    <section className={`home-product-section ${sectionClassName || ""}`}>
      <div className="home-section-heading">
        <div><span className="home-section-eyebrow">SOLE REAX PH</span><h2>{title}</h2></div>
        <Link to="/collections" className="home-section-link">View all <span aria-hidden="true">→</span></Link>
      </div>
      <div className="home-product-grid">
        {products.map((product) => (
          <ProductCard
            key={`home-${sectionClassName}-${product.id}-${product.primaryColorway || product.mainColor || "DEFAULT"}`}
            product={product}
            onReserveClick={onReserveClick}
            metaLayout="legacy"
          />
        ))}
      </div>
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
          loadedSettings.newArrivalsVisible ? loadProducts(loadedSettings.newArrivalProductIds).catch(() => []) : Promise.resolve([]),
          loadedSettings.featuredVisible ? loadProducts(loadedSettings.featuredProductIds).catch(() => []) : Promise.resolve([]),
        ]);
        if (cancelled) return;
        setSettings(loadedSettings);
        setNewArrivals(arrivals);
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
        <section className={`home-hero${settings.heroImageUrl ? " has-image" : ""}`}>
          {settings.heroImageUrl ? <img className="home-hero-image" src={settings.heroImageUrl} alt="" /> : null}
          <div className="home-hero-shade" />
          <div className="home-hero-copy">
            <span className="home-hero-eyebrow">SOLE REAX PH · CURATED FOR YOU</span>
            <h1>{settings.heroTitle || "Find your next favorite pair"}</h1>
            {settings.heroSubtitle ? <p>{settings.heroSubtitle}</p> : null}
            {settings.heroButtonLabel ? (heroLinkIsExternal
              ? <a className="home-hero-button" href={settings.heroButtonUrl} target="_blank" rel="noreferrer">{settings.heroButtonLabel}<span aria-hidden="true">→</span></a>
              : <Link className="home-hero-button" to={settings.heroButtonUrl || "/collections"}>{settings.heroButtonLabel}<span aria-hidden="true">→</span></Link>) : null}
          </div>
        </section>
      ) : null}

      {isLoading ? (
        <div className="home-loading" role="status">Loading the latest from Sole Reax…</div>
      ) : (
        <>
          <HomeProductSection title={settings.newArrivalsTitle || "New Arrivals"} products={newArrivals} onReserveClick={openReservePage} sectionClassName="new-arrivals" />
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

