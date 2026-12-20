function pathWithParams(path, params, hash = "") {
  const search = params.toString();
  return `${path}${search ? `?${search}` : ""}${hash}`;
}

export function getLandingPath(hasActiveSale, search = "", hash = "") {
  const params = new URLSearchParams(search);
  params.delete("sale");
  return pathWithParams(hasActiveSale ? "/sale" : "/collections", params, hash);
}

export function getLegacySalePath(search = "", hash = "") {
  const params = new URLSearchParams(search);
  if ((params.get("sale") || "").trim().toLowerCase() !== "true") return null;
  params.delete("sale");
  return pathWithParams("/sale", params, hash);
}
