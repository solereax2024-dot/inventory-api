import { useEffect, useId, useRef } from "react";
import { Check, Clock3, X } from "lucide-react";

export default function ReserveSizeAvailabilityModal({ sizeLabel, available, onConfirm, onCancel }) {
  const dialogRef = useRef(null);
  const titleId = useId();
  const descriptionId = useId();

  useEffect(() => {
    const dialog = dialogRef.current;
    dialog.showModal();
    return () => {
      if (dialog.open) dialog.close();
    };
  }, []);

  return (
    <dialog
      ref={dialogRef}
      className="reserve-size-availability-modal"
      aria-modal="true"
      aria-labelledby={titleId}
      aria-describedby={descriptionId}
      onCancel={(event) => {
        event.preventDefault();
        onCancel();
      }}
    >
      <button type="button" className="reserve-size-availability-close" onClick={onCancel} aria-label="Close and choose another size">
        <X size={18} aria-hidden="true" />
      </button>
      <div className={`reserve-size-availability-icon ${available ? "is-available" : "is-preorder"}`} aria-hidden="true">
        {available ? <Check size={26} strokeWidth={2.5} /> : <Clock3 size={26} strokeWidth={2.2} />}
      </div>
      <h2 id={titleId}>{available ? "Great news!" : "Available for pre-order"}</h2>
      <p id={descriptionId}>
        {available
          ? <><strong>{sizeLabel}</strong> is available and ready to reserve.</>
          : <><strong>{sizeLabel}</strong> is currently out of stock. Would you like to pre-order it? The estimated arrival is around <strong>2 weeks</strong>, subject to supplier availability.</>}
      </p>
      <div className="reserve-size-availability-actions">
        <button type="button" className="reserve-size-availability-secondary" onClick={onCancel} autoFocus={!available}>
          Choose another size
        </button>
        <button type="button" className="reserve-size-availability-primary" onClick={onConfirm} autoFocus={available}>
          {available ? "Continue" : "Yes, pre-order"}
        </button>
      </div>
    </dialog>
  );
}
