export interface Category {
  id: string;
  name: string;
  parentId: string | null;
}

export interface CategoryRequest {
  name: string;
  parentId: string | null;
}

export interface CategoryNode extends Category {
  depth: number;
}

/** Aplatit l'arbre parentId dans l'ordre d'affichage. Une catégorie dont le parent manque devient racine. */
export function flattenCategories(categories: Category[]): CategoryNode[] {
  const ids = new Set(categories.map((c) => c.id));
  const byName = [...categories].sort((a, b) => a.name.localeCompare(b.name, 'fr'));
  const visit = (parentId: string | null, depth: number): CategoryNode[] =>
    byName
      .filter((c) => (c.parentId && ids.has(c.parentId) ? c.parentId : null) === parentId)
      .flatMap((c) => [{ ...c, depth }, ...visit(c.id, depth + 1)]);
  return visit(null, 0);
}
