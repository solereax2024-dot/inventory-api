import { useEffect, useState } from "react";
import { formatEnumLabel } from "../../../utils/format";

export default function ProductClassificationModal({
  isOpen,
  categories,
  initialCategoryId,
  onClose,
  onAddCategory,
  onAddProductType,
}) {
  const [categoryName, setCategoryName] = useState("");
  const [productTypeName, setProductTypeName] = useState("");
  const [selectedCategoryId, setSelectedCategoryId] = useState("");
  const [isAddingCategory, setIsAddingCategory] = useState(false);
  const [isAddingType, setIsAddingType] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    if (!isOpen) {
      setCategoryName("");
      setProductTypeName("");
      setError("");
      return;
    }
    const preferredId = String(initialCategoryId || "");
    const exists = categories.some((category) => String(category.id) === preferredId);
    setSelectedCategoryId(exists ? preferredId : String(categories[0]?.id || ""));
  }, [isOpen, initialCategoryId]);

  if (!isOpen) return null;

  const addCategory = async () => {
    setError("");
    setIsAddingCategory(true);
    try {
      const created = await onAddCategory(categoryName);
      setCategoryName("");
      if (created?.id) setSelectedCategoryId(String(created.id));
    } catch (err) {
      setError(err.message || "Unable to add category.");
    } finally {
      setIsAddingCategory(false);
    }
  };

  const addProductType = async () => {
    if (!selectedCategoryId) return;
    setError("");
    setIsAddingType(true);
    try {
      await onAddProductType(selectedCategoryId, productTypeName);
      setProductTypeName("");
    } catch (err) {
      setError(err.message || "Unable to add product type.");
    } finally {
      setIsAddingType(false);
    }
  };

  return (
    <div className="modal-overlay" onClick={onClose}>
      <section className="modal-panel modal-panel-compact product-classification-modal" onClick={(event) => event.stopPropagation()}>
        <div className="breakdown-header">
          <h2>Manage Categories &amp; Types</h2>
          <button type="button" className="modal-close-btn" aria-label="Close classification manager" onClick={onClose}>✕</button>
        </div>
        <p className="field-hint">Add product categories and the types that belong to them. For example, add a Sports Gear category, then add Paddle as a type.</p>

        <section className="classification-manager-block">
          <h3>Categories</h3>
          <div className="classification-manager-form">
            <input
              value={categoryName}
              maxLength={30}
              placeholder="e.g. Sports Gear"
              onChange={(event) => setCategoryName(event.target.value)}
              onKeyDown={(event) => { if (event.key === "Enter") { event.preventDefault(); addCategory(); } }}
            />
            <button type="button" className="btn-primary" disabled={isAddingCategory || !categoryName.trim()} onClick={addCategory}>
              {isAddingCategory ? "Adding…" : "Add Category"}
            </button>
          </div>
          <div className="classification-manager-list">
            {categories.map((category) => (
              <div className="classification-manager-item" key={category.id}>
                <strong>{formatEnumLabel(category.name)}</strong>
                <span>{category.productTypes?.length || 0} types</span>
              </div>
            ))}
          </div>
        </section>

        <section className="classification-manager-block">
          <h3>Product types</h3>
          <label className="classification-manager-select-label">
            <span>Category</span>
            <select value={selectedCategoryId} onChange={(event) => setSelectedCategoryId(event.target.value)} disabled={!categories.length}>
              {categories.map((category) => <option key={category.id} value={category.id}>{formatEnumLabel(category.name)}</option>)}
            </select>
          </label>
          <div className="classification-manager-form">
            <input
              value={productTypeName}
              maxLength={50}
              placeholder="e.g. Paddle"
              onChange={(event) => setProductTypeName(event.target.value)}
              onKeyDown={(event) => { if (event.key === "Enter") { event.preventDefault(); addProductType(); } }}
            />
            <button type="button" className="btn-primary" disabled={isAddingType || !selectedCategoryId || !productTypeName.trim()} onClick={addProductType}>
              {isAddingType ? "Adding…" : "Add Type"}
            </button>
          </div>
          <div className="classification-manager-list">
            {(categories.find((category) => String(category.id) === selectedCategoryId)?.productTypes || []).map((type) => (
              <div className="classification-manager-item" key={type}><strong>{formatEnumLabel(type)}</strong></div>
            ))}
          </div>
        </section>
        {error ? <p className="message" role="alert">{error}</p> : null}
      </section>
    </div>
  );
}

