export default function ReserveMessengerModal({
  isOpen,
  isSubmitting,
  messengerUrl,
  details,
  message,
  hasOpenedMessenger,
  onOpenMessenger,
  onCopy,
  onConfirm,
  onEdit
}) {
  if (!isOpen) return null;

  return (
    <div className="modal-overlay">
      <section className="modal-panel reserve-success-modal" role="dialog" aria-modal="true" aria-labelledby="messenger-reservation-title">
        <div className="reserve-success-content">
          <h2 id="messenger-reservation-title">Send your reservation on Messenger</h2>
          <p>Your reservation is not saved yet. Open Messenger, paste and send the details below, then return here.</p>
          <p>Keep this page open until you submit; leaving or refreshing it will discard your reservation.</p>
          <p>Stock and prices are subject to confirmation when you submit your reservation.</p>
          <textarea aria-label="Reservation details to send" value={details} readOnly rows={8} style={{ width: "100%" }} onFocus={(event) => event.target.select()} />
          {message ? <p role="status" aria-live="polite">{message}</p> : null}
          <div className="reserve-success-primary-stack">
            <button type="button" className="button-secondary" onClick={onCopy} disabled={isSubmitting}>Copy details</button>
            {messengerUrl ? (
              <a className="btn-primary reserve-success-primary-btn reserve-success-facebook-btn" href={messengerUrl} target="_blank" rel="noopener noreferrer" onClick={(event) => { if (isSubmitting) event.preventDefault(); else onOpenMessenger(); }} aria-disabled={isSubmitting}>
                Open Messenger
              </a>
            ) : <p>Messenger is not configured. Please contact the store.</p>}
            <button type="button" className="btn-primary reserve-success-primary-btn" onClick={onConfirm} disabled={!hasOpenedMessenger || isSubmitting}>
              {isSubmitting ? "Submitting..." : "I have sent the message — submit reservation"}
            </button>
            <button type="button" className="button-secondary" onClick={onEdit} disabled={isSubmitting}>Edit reservation</button>
          </div>
          <small>Please confirm only after sending. We cannot automatically verify your Messenger message.</small>
        </div>
      </section>
    </div>
  );
}
