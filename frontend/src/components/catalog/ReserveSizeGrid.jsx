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
              aria-label={`US ${row.displaySize}`}
              aria-pressed={isActive}
              onClick={() => onSelect(row.baseSize, section.key)}
            >
              <span className="size-label">{row.displaySize}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
}
