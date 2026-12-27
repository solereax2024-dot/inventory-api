export default function ReserveMessengerModal({
  isSubmitting,
  messengerUrl,
  details,
  message,
  hasOpenedMessenger,
  onOpenMessenger,
  onCopy
}) {
  return (
    <div className="reserve-messenger-inline">
      <p className="reserve-success-required-chip">
        {hasOpenedMessenger
          ? "Not saved yet. Paste and send your details in Messenger, then return here and select ‘I sent it — submit reservation’."
          : "Not saved yet. Open Messenger, paste and send your details, then return here to submit your reservation."}
      </p>
      {message ? <p className="reserve-messenger-status" role="status" aria-live="polite">{message}</p> : null}
      <details className="reserve-messenger-details">
        <summary>View / copy message</summary>
        <textarea aria-label="Reservation details to send" value={details} readOnly rows={7} onFocus={(event) => event.target.select()} />
        <button type="button" className="button-secondary" onClick={onCopy} disabled={isSubmitting}>Copy details</button>
      </details>
      {hasOpenedMessenger && messengerUrl ? (
        <a className="reserve-messenger-link" href={messengerUrl} target="_blank" rel="noopener noreferrer" onClick={onOpenMessenger} aria-disabled={isSubmitting}>
          Open Messenger again
        </a>
      ) : null}
    </div>
  );
}
