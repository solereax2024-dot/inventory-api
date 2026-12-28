import { useEffect, useMemo, useState } from "react";
import { ChevronDown, ChevronUp, ImagePlus, Save } from "lucide-react";
import { apiRequest, uploadImage } from "../../../utils/api";
import { normalizeColorwayValue, sortColorways } from "../../../utils/colorway";

const DEFAULT_SETTINGS = {
  heroTitle: "",
  heroSubtitle: "",
  heroImageUrl: "",
  heroImageUrls: [],
  mobileHeroImageUrls: [],
  heroButtonLabel: "Shop now",
  heroButtonUrl: "/collections",
  heroVisible: false,
  newArrivalsTitle: "New Arrivals",
  newArrivalProductIds: [],
  newArrivalSelections: [],
  newArrivalsVisible: true,
  featuredTitle: "Featured Picks",
  featuredProductIds: [],
  featuredVisible: true,
};

function productColorways(product) {
  const colorways = new Set([
    ...(product?.stocks || []).map((stock) => stock.colorway),
    ...Object.keys(product?.colorwayImages || {}),
    ...Object.keys(product?.colorwayDetails || {}),
    product?.mainColor,
  ].filter(Boolean).map(normalizeColorwayValue));
  if (colorways.size > 1) colorways.delete("DEFAULT");
  return sortColorways(colorways.size ? [...colorways] : ["DEFAULT"]);
}

const normalizeSettings = (value, products = []) => ({
  ...DEFAULT_SETTINGS,
  ...(value || {}),
  heroImageUrls: Array.isArray(value?.heroImageUrls) ? value.heroImageUrls.filter(Boolean) : (value?.heroImageUrl ? [value.heroImageUrl] : []),
  mobileHeroImageUrls: Array.isArray(value?.mobileHeroImageUrls) ? value.mobileHeroImageUrls.filter(Boolean) : [],
  newArrivalSelections: Array.isArray(value?.newArrivalSelections)
    ? value.newArrivalSelections.map((selection) => ({ productId: Number(selection.productId), colorway: normalizeColorwayValue(selection.colorway) }))
    : (Array.isArray(value?.newArrivalProductIds) ? value.newArrivalProductIds.map(Number).filter((productId) => products.some((candidate) => Number(candidate.id) === productId)).map((productId) => {
      const product = products.find((candidate) => Number(candidate.id) === productId);
      return { productId, colorway: normalizeColorwayValue(product?.mainColor || productColorways(product)[0]) };
    }) : []),
  newArrivalProductIds: Array.isArray(value?.newArrivalProductIds) ? value.newArrivalProductIds.map(Number) : [],
  featuredProductIds: Array.isArray(value?.featuredProductIds) ? value.featuredProductIds.map(Number) : [],
});

function HeroImageGallery({ label, images, isBusy, onUpload, onChange }) {
  const move = (index, direction) => {
    const next = index + direction;
    if (next < 0 || next >= images.length) return;
    const reordered = [...images];
    [reordered[index], reordered[next]] = [reordered[next], reordered[index]];
    onChange(reordered);
  };
  return (
    <div className={`homepage-hero-gallery homepage-hero-gallery--${label.toLowerCase()}`}>
      <h4>{label} images</h4>
      {images.length ? images.map((url, index) => (
        <div className="homepage-hero-gallery-item" key={`${url}-${index}`}>
          <img src={url} alt={`${label} homepage banner ${index + 1}`} />
          <div className="homepage-hero-gallery-actions">
            <span>Image {index + 1}</span>
            <button type="button" aria-label={`Move ${label} image ${index + 1} earlier`} disabled={isBusy || index === 0} onClick={() => move(index, -1)}>↑</button>
            <button type="button" aria-label={`Move ${label} image ${index + 1} later`} disabled={isBusy || index === images.length - 1} onClick={() => move(index, 1)}>↓</button>
            <button type="button" disabled={isBusy} onClick={() => onChange(images.filter((_, i) => i !== index))} aria-label={`Remove ${label} image ${index + 1}`}>Remove</button>
          </div>
        </div>
      )) : <div className="homepage-hero-empty"><ImagePlus size={28} /><span>No {label.toLowerCase()} images</span></div>}
      <label className="button-secondary homepage-upload-button">
        {isBusy ? "Please wait…" : `Add ${label.toLowerCase()} images (${images.length}/10)`}
        <input type="file" multiple accept="image/jpeg,image/png,image/webp,image/gif,image/avif" onChange={onUpload} disabled={isBusy || images.length >= 10} />
      </label>
    </div>
  );
}

function ProductPicker({ title, products, selectedSelections, selectedIds, onChange, colorwayMode = true }) {
  const selectionKey = (selection) => `${Number(selection.productId)}|${normalizeColorwayValue(selection.colorway)}`;
  const selections = colorwayMode ? selectedSelections : selectedIds.map((productId) => ({ productId, colorway: "DEFAULT" }));
  const selected = new Set(selections.map(selectionKey));
  const selectedOptions = selections
    .map((selection) => ({
      selection,
      product: products.find((candidate) => Number(candidate.id) === Number(selection.productId)),
    }))
    .filter(({ product }) => Boolean(product));
  const toggleColorway = (selection, checked) => {
    const key = selectionKey(selection);
    if (checked && selections.length >= 12) return;
    const updated = checked
      ? [...selections, selection]
      : selections.filter((item) => selectionKey(item) !== key);
    onChange(colorwayMode ? updated : updated.map((item) => Number(item.productId)));
  };
  const moveSelection = (index, direction) => {
    const nextIndex = index + direction;
    if (nextIndex < 0 || nextIndex >= selections.length) return;
    const reordered = [...selections];
    [reordered[index], reordered[nextIndex]] = [reordered[nextIndex], reordered[index]];
    onChange(colorwayMode ? reordered : reordered.map((item) => Number(item.productId)));
  };

  return (
    <fieldset className="homepage-product-picker">
      <legend>{title} <small>({selections.length}/12 selected)</small></legend>
      {selectedOptions.length ? (
        <ol className="homepage-selected-order">
          {selectedOptions.map(({ product, selection }, index) => (
            <li key={`selected-${selectionKey(selection)}`}>
              <span>{product.brand ? `${product.brand} · ` : ""}{product.name}{colorwayMode ? ` · ${selection.colorway}` : ""}</span>
              <div>
                <button type="button" aria-label={`Move ${product.name} up`} disabled={index === 0} onClick={() => moveSelection(index, -1)}><ChevronUp size={15} /></button>
                <button type="button" aria-label={`Move ${product.name} down`} disabled={index === selectedOptions.length - 1} onClick={() => moveSelection(index, 1)}><ChevronDown size={15} /></button>
              </div>
            </li>
          ))}
        </ol>
      ) : null}
      {products.length ? products.map((product) => (colorwayMode ? productColorways(product) : ["DEFAULT"]).map((colorway) => {
        const selection = { productId: Number(product.id), colorway };
        const key = selectionKey(selection);
        return (
          <label key={key} className="homepage-product-option">
            <input type="checkbox" checked={selected.has(key)} onChange={(event) => toggleColorway(selection, event.target.checked)} disabled={!selected.has(key) && selections.length >= 12} />
            <span>{product.brand ? `${product.brand} · ` : ""}{product.name}{colorwayMode ? ` · ${colorway}` : ""}</span>
          </label>
        );
      })) : <p className="field-hint">Add active products first to choose homepage colorways.</p>}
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
        setSettings(normalizeSettings(data, activeProducts));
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

  const handleHeroImage = async (event, field) => {
    const files = Array.from(event.target.files || []);
    event.target.value = "";
    if (!files.length) return;
    if (files.length + settings[field].length > 10) {
      onError("You can add up to 10 images per device.");
      return;
    }
    setIsUploading(true);
    try {
      for (const file of files) {
        try {
          const data = await uploadImage("/api/admin/media/homepage-hero", file, token);
          if (!data.url) throw new Error("Upload returned no image URL.");
          setSettings((current) => {
            const images = [...current[field], data.url];
            return { ...current, [field]: images, ...(field === "heroImageUrls" ? { heroImageUrl: images[0] } : {}) };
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

  const updateImages = (field, images) => {
    setSettings((current) => ({ ...current, [field]: images, ...(field === "heroImageUrls" ? { heroImageUrl: images[0] || "" } : {}) }));
    setIsDirty(true);
  };

  const save = async () => {
    setIsSaving(true);
    try {
      const newArrivalProductIds = [...new Set(settings.newArrivalSelections.map((selection) => Number(selection.productId)))];
      const updated = await apiRequest("/api/admin/homepage", "PUT", { ...settings, newArrivalProductIds }, token);
      setSettings(normalizeSettings(updated, activeProducts));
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
          <div><h3>Hero banner</h3><p>Choose separate images for desktop and mobile, with a shared title and button.</p></div>
          <label className="homepage-toggle"><input type="checkbox" checked={settings.heroVisible} onChange={(event) => change("heroVisible", event.target.checked)} /> Show on homepage</label>
        </div>
        <div className="homepage-hero-editor-grid">
          <div className="homepage-hero-galleries">
            <HeroImageGallery label="Desktop" images={settings.heroImageUrls} isBusy={isUploading || isSaving} onUpload={(event) => handleHeroImage(event, "heroImageUrls")} onChange={(images) => updateImages("heroImageUrls", images)} />
            <HeroImageGallery label="Mobile" images={settings.mobileHeroImageUrls} isBusy={isUploading || isSaving} onUpload={(event) => handleHeroImage(event, "mobileHeroImageUrls")} onChange={(images) => updateImages("mobileHeroImageUrls", images)} />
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
        <p className="field-hint">Add up to 10 images per device, max 25 MB each before optimization. Desktop images are used on mobile if no mobile images are set. Use the arrows to reorder, then save. Headline and button apply to every image.</p>
      </section>

      <section className="homepage-editor-card">
        <div className="homepage-editor-heading">
          <div><h3>New Arrivals</h3><p>Select and order up to 12 individual colorways from active products.</p></div>
          <label className="homepage-toggle"><input type="checkbox" checked={settings.newArrivalsVisible} onChange={(event) => change("newArrivalsVisible", event.target.checked)} /> Show section</label>
        </div>
        <label className="homepage-section-title-field">Section heading<input maxLength={120} value={settings.newArrivalsTitle} onChange={(event) => change("newArrivalsTitle", event.target.value)} /></label>
        <ProductPicker title="Product colorways" products={activeProducts} selectedSelections={settings.newArrivalSelections} onChange={(value) => change("newArrivalSelections", value)} />
      </section>

      <section className="homepage-editor-card">
        <div className="homepage-editor-heading">
          <div><h3>Featured Picks</h3><p>Curated independently from automatic popularity rankings.</p></div>
          <label className="homepage-toggle"><input type="checkbox" checked={settings.featuredVisible} onChange={(event) => change("featuredVisible", event.target.checked)} /> Show section</label>
        </div>
        <label className="homepage-section-title-field">Section heading<input maxLength={120} value={settings.featuredTitle} onChange={(event) => change("featuredTitle", event.target.value)} /></label>
        <ProductPicker title="Products" products={activeProducts} selectedIds={settings.featuredProductIds} onChange={(value) => change("featuredProductIds", value)} colorwayMode={false} />
      </section>
    </section>
  );
}

