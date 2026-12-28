import { useEffect, useMemo, useState } from "react";
import { ChevronDown, ChevronUp, ImagePlus, Save } from "lucide-react";
import { apiRequest, uploadImage } from "../../../utils/api";

const DEFAULT_SETTINGS = {
  heroTitle: "",
  heroSubtitle: "",
  heroImageUrl: "",
  heroButtonLabel: "Shop now",
  heroButtonUrl: "/collections",
  heroVisible: false,
  newArrivalsTitle: "New Arrivals",
  newArrivalProductIds: [],
  newArrivalsVisible: true,
  featuredTitle: "Featured Picks",
  featuredProductIds: [],
  featuredVisible: true,
};

const normalizeSettings = (value) => ({
  ...DEFAULT_SETTINGS,
  ...(value || {}),
  newArrivalProductIds: Array.isArray(value?.newArrivalProductIds) ? value.newArrivalProductIds.map(Number) : [],
  featuredProductIds: Array.isArray(value?.featuredProductIds) ? value.featuredProductIds.map(Number) : [],
});

function ProductPicker({ title, products, selectedIds, onChange }) {
  const selected = new Set(selectedIds);
  const selectedProducts = selectedIds
    .map((id) => products.find((product) => Number(product.id) === id))
    .filter(Boolean);
  const toggleProduct = (productId, checked) => {
    if (checked && selectedIds.length >= 12) return;
    onChange(checked
      ? [...selectedIds, productId]
      : selectedIds.filter((id) => id !== productId));
  };
  const moveProduct = (index, direction) => {
    const nextIndex = index + direction;
    if (nextIndex < 0 || nextIndex >= selectedIds.length) return;
    const reorderedIds = [...selectedIds];
    [reorderedIds[index], reorderedIds[nextIndex]] = [reorderedIds[nextIndex], reorderedIds[index]];
    onChange(reorderedIds);
  };

  return (
    <fieldset className="homepage-product-picker">
      <legend>{title} <small>({selectedIds.length}/12 selected)</small></legend>
      {selectedProducts.length ? (
        <ol className="homepage-selected-order">
          {selectedProducts.map((product, index) => (
            <li key={`selected-${product.id}`}>
              <span>{product.brand ? `${product.brand} · ` : ""}{product.name}</span>
              <div>
                <button type="button" aria-label={`Move ${product.name} up`} disabled={index === 0} onClick={() => moveProduct(index, -1)}><ChevronUp size={15} /></button>
                <button type="button" aria-label={`Move ${product.name} down`} disabled={index === selectedProducts.length - 1} onClick={() => moveProduct(index, 1)}><ChevronDown size={15} /></button>
              </div>
            </li>
          ))}
        </ol>
      ) : null}
      {products.length ? products.map((product) => (
        <label key={product.id} className="homepage-product-option">
          <input
            type="checkbox"
            checked={selected.has(Number(product.id))}
            onChange={(event) => toggleProduct(Number(product.id), event.target.checked)}
            disabled={!selected.has(Number(product.id)) && selectedIds.length >= 12}
          />
          <span>{product.brand ? `${product.brand} · ` : ""}{product.name}</span>
        </label>
      )) : <p className="field-hint">Add active products first to choose homepage picks.</p>}
    </fieldset>
  );
}

export default function HomePageSettingsSection({ token, products, onError = () => {}, onSuccess = () => {} }) {
  const [settings, setSettings] = useState(DEFAULT_SETTINGS);
  const [isLoading, setIsLoading] = useState(true);
  const [isSaving, setIsSaving] = useState(false);
  const [isUploading, setIsUploading] = useState(false);
  const [isDirty, setIsDirty] = useState(false);
  const activeProducts = useMemo(() => (products || []).filter((product) => product?.active !== false), [products]);

  useEffect(() => {
    let cancelled = false;
    setIsLoading(true);
    apiRequest("/api/admin/homepage", "GET", undefined, token)
      .then((data) => {
        if (cancelled) return;
        setSettings(normalizeSettings(data));
        setIsDirty(false);
      })
      .catch((error) => {
        if (!cancelled) onError(error.message || "Unable to load homepage settings.");
      })
      .finally(() => {
        if (!cancelled) setIsLoading(false);
      });
    return () => { cancelled = true; };
  }, [token, onError]);

  const change = (field, value) => {
    setSettings((current) => ({ ...current, [field]: value }));
    setIsDirty(true);
  };

  const handleHeroImage = async (event) => {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) return;
    setIsUploading(true);
    try {
      const data = await uploadImage("/api/admin/media/homepage-hero", file, token);
      change("heroImageUrl", data.url || "");
    } catch (error) {
      onError(error.message || "Unable to upload the homepage image.");
    } finally {
      setIsUploading(false);
    }
  };

  const save = async () => {
    setIsSaving(true);
    try {
      const updated = await apiRequest("/api/admin/homepage", "PUT", settings, token);
      setSettings(normalizeSettings(updated));
      setIsDirty(false);
      onSuccess("Homepage content saved.");
    } catch (error) {
      onError(error.message || "Unable to save homepage settings.");
    } finally {
      setIsSaving(false);
    }
  };

  if (isLoading) {
    return <section className="card products-card admin-section"><p className="field-hint">Loading homepage settings…</p></section>;
  }

  return (
    <section className="card products-card admin-section admin-homepage-settings">
      <div className="section-head">
        <div className="admin-section-heading-copy">
          <h2>Homepage Editor</h2>
          <p className="field-hint" style={{ margin: 0 }}>Choose the banner and products visitors see on the storefront.</p>
        </div>
        <button type="button" className="btn-primary" onClick={save} disabled={isSaving || isUploading || !isDirty}>
          <Save size={16} />
          <span>{isSaving ? "Saving…" : "Save Homepage"}</span>
        </button>
      </div>

      <section className="homepage-editor-card">
        <div className="homepage-editor-heading">
          <div><h3>Hero banner</h3><p>Wide campaign image with a title and optional call-to-action.</p></div>
          <label className="homepage-toggle"><input type="checkbox" checked={settings.heroVisible} onChange={(event) => change("heroVisible", event.target.checked)} /> Show on homepage</label>
        </div>
        <div className="homepage-hero-editor-grid">
          <div className="homepage-hero-preview">
            {settings.heroImageUrl ? <img src={settings.heroImageUrl} alt="Homepage hero preview" /> : <div><ImagePlus size={28} /><span>Upload a hero image</span></div>}
            <label className="button-secondary homepage-upload-button">
              {isUploading ? "Uploading…" : "Choose image"}
              <input type="file" accept="image/jpeg,image/png,image/webp,image/gif,image/avif" onChange={handleHeroImage} disabled={isUploading} />
            </label>
          </div>
          <div className="homepage-editor-fields">
            <label>Headline<input maxLength={180} value={settings.heroTitle} onChange={(event) => change("heroTitle", event.target.value)} placeholder="Find your next favorite pair" /></label>
            <label>Short description<textarea maxLength={500} rows={3} value={settings.heroSubtitle} onChange={(event) => change("heroSubtitle", event.target.value)} placeholder="A short campaign message" /></label>
            <div className="homepage-editor-fields-row">
              <label>Button label<input maxLength={80} value={settings.heroButtonLabel} onChange={(event) => change("heroButtonLabel", event.target.value)} placeholder="Shop now" /></label>
              <label>Button link<input maxLength={300} value={settings.heroButtonUrl} onChange={(event) => change("heroButtonUrl", event.target.value)} placeholder="/collections" /></label>
            </div>
          </div>
        </div>
        <p className="field-hint">Images only for now. Recommended wide landscape image; max 25 MB before optimization.</p>
      </section>

      <section className="homepage-editor-card">
        <div className="homepage-editor-heading">
          <div><h3>New Arrivals</h3><p>Manually select and order up to 12 active products.</p></div>
          <label className="homepage-toggle"><input type="checkbox" checked={settings.newArrivalsVisible} onChange={(event) => change("newArrivalsVisible", event.target.checked)} /> Show section</label>
        </div>
        <label className="homepage-section-title-field">Section heading<input maxLength={120} value={settings.newArrivalsTitle} onChange={(event) => change("newArrivalsTitle", event.target.value)} /></label>
        <ProductPicker title="Products" products={activeProducts} selectedIds={settings.newArrivalProductIds} onChange={(value) => change("newArrivalProductIds", value)} />
      </section>

      <section className="homepage-editor-card">
        <div className="homepage-editor-heading">
          <div><h3>Featured Picks</h3><p>Curated independently from automatic popularity rankings.</p></div>
          <label className="homepage-toggle"><input type="checkbox" checked={settings.featuredVisible} onChange={(event) => change("featuredVisible", event.target.checked)} /> Show section</label>
        </div>
        <label className="homepage-section-title-field">Section heading<input maxLength={120} value={settings.featuredTitle} onChange={(event) => change("featuredTitle", event.target.value)} /></label>
        <ProductPicker title="Products" products={activeProducts} selectedIds={settings.featuredProductIds} onChange={(value) => change("featuredProductIds", value)} />
      </section>
    </section>
  );
}

