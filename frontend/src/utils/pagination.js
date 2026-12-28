export function getPaginationItems(activePage, totalPages) {
  if (totalPages <= 5) {
    return Array.from({ length: totalPages }, (_, index) => ({ type: "page", value: index + 1 }));
  }
  const items = [{ type: "page", value: 1 }];
  const start = Math.max(2, Math.min(activePage - 1, totalPages - 3));
  const end = Math.min(totalPages - 1, Math.max(activePage + 1, 4));
  if (start > 2) items.push({ type: "ellipsis", value: "left" });
  for (let page = start; page <= end; page += 1) {
    items.push({ type: "page", value: page });
  }
  if (end < totalPages - 1) items.push({ type: "ellipsis", value: "right" });
  items.push({ type: "page", value: totalPages });
  return items;
}
