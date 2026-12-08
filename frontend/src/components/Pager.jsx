/** Previous / next controls for a server-side page of results. */
export default function Pager({ data, page, onPage }) {
  if (!data || data.totalPages <= 1) return null;
  return (
    <nav className="pager" aria-label="Pagination">
      <button className="btn ghost small" disabled={page === 0} onClick={() => onPage(page - 1)}>Previous</button>
      <span>Page {page + 1} of {data.totalPages}, {data.totalElements} in total</span>
      <button className="btn ghost small" disabled={page + 1 >= data.totalPages} onClick={() => onPage(page + 1)}>Next</button>
    </nav>
  );
}
