import { useEffect, useState } from 'react';
import { listProducts } from '../api/products';
import { extractErrorMessage } from '../api/client';
import { ProductCard } from '../components/ProductCard';
import { Button } from '../components/ui/Button';
import type { Product } from '../types';

const PAGE_SIZE = 20;

export function ProductsPage(): JSX.Element {
  const [products, setProducts] = useState<Product[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [page, setPage] = useState(0);
  const [totalElements, setTotalElements] = useState(0);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);
    listProducts(page, PAGE_SIZE)
      .then((res) => {
        if (cancelled) return;
        setProducts(res.content);
        setTotalElements(res.totalElements);
      })
      .catch((err) => {
        if (cancelled) return;
        setError(extractErrorMessage(err, 'Could not load products'));
        setProducts([]);
        setTotalElements(0);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [page]);

  const totalPages = Math.max(1, Math.ceil(totalElements / PAGE_SIZE));

  return (
    <div className="space-y-4">
      <div className="flex items-baseline justify-between">
        <h1 className="text-2xl font-bold text-slate-900">Products</h1>
        <p className="text-sm text-slate-500">
          {totalElements > 0 ? `${totalElements} products` : ''}
        </p>
      </div>

      {loading && <p className="text-slate-500">Loading products...</p>}

      {!loading && error && (
        <div className="rounded-md border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          {error}
          <p className="mt-1 text-red-700">
            The product service may not be running yet. Once Phase 3 is deployed this page
            will populate automatically.
          </p>
        </div>
      )}

      {!loading && !error && products.length === 0 && (
        <p className="text-slate-500">No products yet. Check back soon.</p>
      )}

      {!loading && !error && products.length > 0 && (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {products.map((p) => (
            <ProductCard key={p.id} product={p} />
          ))}
        </div>
      )}

      {totalPages > 1 && (
        <div className="flex items-center justify-between pt-4">
          <Button
            variant="secondary"
            disabled={page === 0}
            onClick={() => setPage((p) => Math.max(0, p - 1))}
          >
            Previous
          </Button>
          <span className="text-sm text-slate-600">
            Page {page + 1} of {totalPages}
          </span>
          <Button
            variant="secondary"
            disabled={page + 1 >= totalPages}
            onClick={() => setPage((p) => p + 1)}
          >
            Next
          </Button>
        </div>
      )}
    </div>
  );
}
