export function Stars({ value, count }) {
  const rounded = Math.round(Number(value));
  return (
    <span className="stars" role="img" aria-label={`Rated ${Number(value).toFixed(1)} out of 5`}>
      {'★'.repeat(rounded)}
      <i>{'★'.repeat(5 - rounded)}</i>
      {count !== undefined && <small> {Number(value).toFixed(1)} ({count})</small>}
    </span>
  );
}

export function StarInput({ value, onChange }) {
  return (
    <div className="star-input" role="radiogroup" aria-label="Your rating">
      {[1, 2, 3, 4, 5].map((n) => (
        <button
          type="button"
          key={n}
          role="radio"
          aria-checked={value === n}
          aria-label={`${n} star${n > 1 ? 's' : ''}`}
          className={n <= value ? 'on' : ''}
          onClick={() => onChange(n)}
        >
          ★
        </button>
      ))}
    </div>
  );
}
