export default function ReserveSuccessModal({
  isOpen,
  onBackToCollections
}) {
  if (!isOpen) return null;

  return (
    <div className="modal-overlay" onClick={onBackToCollections}>
      <section className="modal-panel reserve-success-modal" onClick={(e) => e.stopPropagation()}>
        <div className="reserve-success-content">
          <div className="reserve-success-icon" aria-hidden="true">✓</div>
          <h2>Reservation received</h2>
          <p className="reserve-success-required-chip" role="status" aria-live="polite">
            Your reservation has been submitted. Please wait for the page to respond on Messenger.
          </p>
          <div className="reserve-success-primary-stack">
            <button
              type="button"
              className="btn-primary reserve-success-primary-btn"
              onClick={onBackToCollections}
            >
              Back to collections
            </button>
          </div>
        </div>
      </section>
    </div>
  );
}

