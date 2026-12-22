export default function ReserveSizeGrid({ section, selectedSize, activeSizeGroup, onSelect }) {
  return (
    <div className="size-section-card">
      <p className="size-section-heading">{section.label}</p>
      <div className="size-grid">
        {section.rows.map((row) => {
          const isActive = selectedSize === row.baseSize && activeSizeGroup === section.key;
          return (
            <button
              key={`${section.key}-${row.baseSize}`}
              type="button"
              className={`size-btn ${isActive ? "active" : ""}`}
              aria-pressed={isActive}
              onClick={() => onSelect(row.baseSize, section.key)}
            >
              <span className="size-label">US {row.displaySize}</span>
              <span className="size-stock">
                {row.total > 0 ? `${row.total} available` : "Pre-order"}
                {Number(row.soldRecently || 0) > 0 ? ` - ${row.soldRecently} sold recently` : ""}
              </span>
            </button>
          );
        })}
      </div>
    </div>
  );
}
