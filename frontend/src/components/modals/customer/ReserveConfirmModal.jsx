import { PHP_CURRENCY } from "../../../utils/price";
import { getColorwayImageUrl } from "../../../utils/colorway";
import { formatColorwayLabel } from "../../../utils/format";
import ReserveMessengerModal from "./ReserveMessengerModal";

export default function ReserveConfirmModal({
  isOpen,
  isSubmitting,
  onClose,
  onSubmit,
  messengerUrl,
  messengerDetails,
  messengerMessage,
  hasOpenedMessenger,
  onOpenMessenger,
  onCopyMessengerDetails,
  product,
  reserve,
  isSelectedSizePreOrder,
  selectedColorwayPriceLabel,
  selectedSizeLabel,
  selectedSizePrice,
  selectedSizePriceLabel,
  CUSTOMER_MOP_OPTIONS,
  promoCode,
  onPromoCodeChange,
  appliedPromotion,
  autoSalePromotion,
  onApplyPromo,
  isApplyingPromo,
  promoMessage,
  estimatedReservationValue,
  promoAppliedDiscount,
  promoAppliedTotal
}) {
  if (!isOpen) return null;
  const hasAutoSale = !appliedPromotion && Boolean(autoSalePromotion?.valid);

  return (
    <div className="modal-overlay" onClick={() => !isSubmitting && onClose()}>
      <section className="modal-panel reserve-confirm-modal" role="dialog" aria-modal="true" aria-labelledby="reserve-confirm-title" onClick={(e) => e.stopPropagation()}>
        <div className="breakdown-header reserve-confirm-header">
          <h2 id="reserve-confirm-title">Review reservation</h2>
          <button
            type="button"
            className="modal-close-btn"
            aria-label="Close reservation confirmation"
            onClick={onClose}
            disabled={isSubmitting}
          >
            ✕
          </button>
        </div>

        <div className="reserve-confirm-summary">
          <div className="reserve-confirm-product-visual">
            {(() => {
              const imgUrl = getColorwayImageUrl(product, reserve.colorway);
              return imgUrl
                ? <img src={imgUrl} alt={reserve.colorway} className="reserve-confirm-thumb" />
                : <div className="reserve-confirm-thumb-fallback">👟</div>;
            })()}
            <div className="reserve-confirm-product-info">
              <div className="reserve-confirm-product-name">{product.name}</div>
              {product.brand ? <div className="reserve-confirm-product-brand">{product.brand}</div> : null}
              {isSelectedSizePreOrder ? <span className="reserve-confirm-preorder-badge">Pre-Order Item</span> : null}
              {selectedColorwayPriceLabel ? (
                <div className="reserve-confirm-price-hint">{selectedColorwayPriceLabel}</div>
              ) : null}
            </div>
          </div>

          <div className="reserve-review-block" aria-label="Item details">
            <div><span>Color</span><strong>{formatColorwayLabel(reserve.colorway)}</strong></div>
            <div><span>Size</span><strong>{selectedSizeLabel || `US ${reserve.size}`}</strong></div>
            <div><span>Quantity</span><strong>{reserve.quantity}</strong></div>
            {selectedSizePrice !== null ? <div><span>Unit price</span><strong>{selectedSizePriceLabel}</strong></div> : null}
          </div>

          <p className={`reserve-size-review-status ${isSelectedSizePreOrder ? "is-preorder" : "is-available"}`} role="status" aria-live="polite">
            {isSelectedSizePreOrder
              ? "This size is currently out of stock and available for pre-order. Estimated arrival is around 2 weeks, subject to supplier availability."
              : "Great news! This size is available and ready to reserve."}
          </p>

          <div className="reserve-review-block" aria-label="Customer details">
            <div><span>Name</span><strong>{reserve.customerName.trim()}</strong></div>
            <div><span>Contact</span><strong>{reserve.customerContact.trim()}</strong></div>
            <div><span>Payment method</span><strong>{reserve.mop === "OTHER"
              ? (reserve.mopOther.trim() || "Other")
              : (CUSTOMER_MOP_OPTIONS.find((option) => option.value === reserve.mop)?.label || reserve.mop || "-")}</strong></div>
            {reserve.notes.trim() ? <div><span>Notes</span><strong>{reserve.notes.trim()}</strong></div> : null}
          </div>

          <details className="reserve-review-promo modal-card-soft">
            <summary>{appliedPromotion ? `Promo code: ${appliedPromotion.code}` : "Have a promo code?"}</summary>
            <div className="modal-flex-gap-8-wrap">
              <input
                value={promoCode}
                onChange={(e) => onPromoCodeChange(e.target.value.toUpperCase())}
                placeholder="Enter promo code"
                aria-label="Promo code"
                maxLength={40}
                className="modal-input-grow-220 modal-uppercase"
                disabled={hasOpenedMessenger || isSubmitting}
              />
              <button
                type="button"
                className="button-secondary"
                onClick={onApplyPromo}
                disabled={hasOpenedMessenger || isSubmitting || isApplyingPromo}
              >
                {isApplyingPromo ? "Checking..." : "Apply"}
              </button>
            </div>
            {promoMessage ? (
              <p className="field-hint modal-hint-top-8-bottom-0" role="status">{promoMessage}</p>
            ) : null}
            {hasOpenedMessenger ? <p className="field-hint modal-hint-top-8-bottom-0">Edit the reservation to change the promo code.</p> : null}
          </details>

          <div className="reserve-confirm-total-panel modal-card-gradient">
            <div className="modal-grid-gap-8">
              <div className="modal-flex-between-gap-12">
                <span className="field-hint">Subtotal</span>
                <strong>{estimatedReservationValue === null ? "To be confirmed" : PHP_CURRENCY.format(estimatedReservationValue)}</strong>
              </div>
              {appliedPromotion ? (
                <div className="modal-flex-between-gap-12">
                  <span className="field-hint">Promo Discount</span>
                  <strong className="modal-text-teal">- {PHP_CURRENCY.format(promoAppliedDiscount)}</strong>
                </div>
              ) : hasAutoSale ? (
                <div className="modal-flex-between-gap-12">
                  <span className="field-hint">Sale Discount</span>
                  <strong className="modal-text-teal">- {PHP_CURRENCY.format(promoAppliedDiscount)}</strong>
                </div>
              ) : null}
              <div className="modal-flex-between-gap-12 modal-top-divider-dashed">
                <span className="field-hint"><strong>Estimated total</strong></span>
                <strong>{promoAppliedTotal === null ? "To be confirmed" : PHP_CURRENCY.format(promoAppliedTotal)}</strong>
              </div>
            </div>
          </div>
          <ReserveMessengerModal
            isSubmitting={isSubmitting}
            messengerUrl={messengerUrl}
            details={messengerDetails}
            message={messengerMessage}
            hasOpenedMessenger={hasOpenedMessenger}
            onOpenMessenger={onOpenMessenger}
            onCopy={onCopyMessengerDetails}
          />
        </div>

        <div className="reserve-confirm-actions modal-sticky-footer">
          <button
            type="button"
            className="btn-cancel reserve-confirm-cancel-btn"
            onClick={onClose}
            disabled={isSubmitting}
          >
            Edit Details
          </button>
          {hasOpenedMessenger ? (
            <button type="button" className="btn-primary reserve-confirm-submit-btn" onClick={onSubmit} disabled={isSubmitting}>
              {isSubmitting ? "Submitting..." : "I sent it — submit reservation"}
            </button>
          ) : messengerUrl ? (
            <a className="btn-primary reserve-confirm-submit-btn" href={messengerUrl} target="_blank" rel="noopener noreferrer" onClick={onOpenMessenger} aria-disabled={isSubmitting || isApplyingPromo}>
              Send to Messenger
            </a>
          ) : (
            <button type="button" className="btn-primary reserve-confirm-submit-btn" disabled>Messenger unavailable</button>
          )}
        </div>
      </section>
    </div>
  );
}

