import { useEffect, useMemo, useState } from "react";
import { ChevronDown, ChevronUp, ImagePlus, Save } from "lucide-react";
import { apiRequest, uploadImage } from "../../../utils/api";

const DEFAULT_SETTINGS = {
  heroTitle: "",
  heroSubtitle: "",
  heroImageUrl: "",
  heroImageUrls: [],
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
  heroImageUrls: Array.isArray(value?.heroImageUrls) ? value.heroImageUrls.filter(Boolean) : (value?.heroImageUrl ? [value.heroImageUrl] : []),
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
    const files = Array.from(event.target.files || []);
    event.target.value = "";
    if (!files.length) return;
    if (files.length + settings.heroImageUrls.length > 10) {
      onError("You can add up to 10 homepage images.");
      return;
    }
    setIsUploading(true);
    try {
      for (const file of files) {
        try {
          const data = await uploadImage("/api/admin/media/homepage-hero", file, token);
          if (!data.url) throw new Error("Upload returned no image URL.");
          setSettings((current) => {
            const heroImageUrls = [...current.heroImageUrls, data.url];
            return { ...current, heroImageUrls, heroImageUrl: heroImageUrls[0] };
          });
          setIsDirty(true);
        } catch (error) {
          onError(`${file.name}: ${error.message || "Unable to upload image."}`);
        }
      }
    } finally {
      setIsUploading(false);
    }
  };

  const updateImages = (images) => {
    setSettings((current) => ({ ...current, heroImageUrls: images, heroImageUrl: images[0] || "" }));
    setIsDirty(true);
  };

  const moveImage = (index, direction) => {
    const next = index + direction;
    if (next < 0 || next >= settings.heroImageUrls.length) return;
    const images = [...settings.heroImageUrls];
    [images[index], images[next]] = [images[next], images[index]];
    updateImages(images);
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
          <div className="homepage-hero-gallery">
            {settings.heroImageUrls.length ? settings.heroImageUrls.map((url, index) => (
              <div className="homepage-hero-gallery-item" key={`${url}-${index}`}>
                <img src={url} alt={`Homepage banner ${index + 1}`} />
                <div className="homepage-hero-gallery-actions">
                  <span>Image {index + 1}</span>
                  <button type="button" aria-label={`Move image ${index + 1} earlier`} disabled={isUploading || isSaving || index === 0} onClick={() => moveImage(index, -1)}>↑</button>
                  <button type="button" aria-label={`Move image ${index + 1} later`} disabled={isUploading || isSaving || index === settings.heroImageUrls.length - 1} onClick={() => moveImage(index, 1)}>↓</button>
                  <button type="button" disabled={isUploading || isSaving} onClick={() => updateImages(settings.heroImageUrls.filter((_, i) => i !== index))} aria-label={`Remove image ${index + 1}`}>Remove</button>
                </div>
              </div>
            )) : <div className="homepage-hero-empty"><ImagePlus size={28} /><span>Upload hero images</span></div>}
            <label className="button-secondary homepage-upload-button">
              {isUploading ? "Uploading…" : `Add images (${settings.heroImageUrls.length}/10)`}
              <input type="file" multiple accept="image/jpeg,image/png,image/webp,image/gif,image/avif" onChange={handleHeroImage} disabled={isUploading || isSaving || settings.heroImageUrls.length >= 10} />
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
        <p className="field-hint">Add up to 10 wide landscape images; max 25 MB each before optimization. Use the arrows to change their order, then save. Headline and button apply to every image.</p>
      </section>

      <section className="homepage-editor-card">
        <div className="homepage-editor-heading">
          <div><h3>New Arrivals</h3><p>Manually select and order up to 12 active products. Each colorway appears as a separate card.</p></div>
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

