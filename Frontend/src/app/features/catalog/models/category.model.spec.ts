import { flattenCategories } from './category.model';

describe('flattenCategories', () => {
  it("ordonne l'arbre et garde les catégories orphelines à la racine", () => {
    const nodes = flattenCategories([
      { id: '3', name: 'Bijoux', parentId: 'inconnu' },
      { id: '2', name: 'Tables', parentId: '1' },
      { id: '1', name: 'Mobilier', parentId: null },
    ]);
    expect(nodes.map((n) => [n.name, n.depth])).toEqual([
      ['Bijoux', 0],
      ['Mobilier', 0],
      ['Tables', 1],
    ]);
  });
});
