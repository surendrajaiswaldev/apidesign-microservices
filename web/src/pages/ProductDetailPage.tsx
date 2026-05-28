import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getProduct } from '../api/products';
import { extractErrorMessage } from '../api/client';
import { useCart } from '../cart/CartContext';
import { useToast } from '../components/Toast';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import type { Product } from '../types';

function formatPrice(value: number): string {
  return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(value);
}

export function ProductDetailPage(): JSX.Element {
  const { id } = useParams<{ id: string }>();
  const productId = id ? Number(id) : NaN;
  const [product, setProduct] = useState<Product | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [quantity, setQuantity] = useState(1);
  const { add } = useCart();
  const toast = useToast();

  useEffect(() => {
    if (Number.isNaN(productId)) {
      setError('Invalid product id');
      setLoading(false);
      return;
    }
    let cancelled = false;
    setLoading(true);
    setError(null);
    getProduct(productId)
      .then((p) => {
        if (!cancelled) setProduct(p);
      })
      .catch((err) => {
        if (!cancelled) setError(extractErrorMessage(err, 'Could not load product'));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [productId]);

  if (loading) return <p className="text-slate-500">Loading...</p>;

  if (error || !product) {
    return (
      <div className="space-y-4">
        <Link to="/products" className="text-sm text-indigo-600 hover:underline">
          &larr; Back to products
        </Link>
        <div className="rounded-md border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          {error ?? 'Product not found'}
        </div>
      </div>
    );
  }

  const outOfStock = product.stockQuantity <= 0;

  return (
    <div className="space-y-4">
      <Link to="/products" className="text-sm text-indigo-600 hover:underline">
        &larr; Back to products
      </Link>
      <Card className="space-y-4">
        <div className="text-xs uppercase tracking-wide text-slate-500">{product.category}</div>
        <h1 className="text-3xl font-bold text-slate-900">{product.name}</h1>
        <p className="text-slate-700">{product.description}</p>
        <div className="flex items-center justify-between border-t border-slate-200 pt-4">
          <span className="text-2xl font-bold text-slate-900">{formatPrice(product.price)}</span>
          <span className="text-sm text-slate-500">
            {outOfStock ? 'Out of stock' : `${product.stockQuantity} available`}
          </span>
        </div>
        <div className="flex items-center gap-3">
          <label className="text-sm font-medium text-slate-700" htmlFor="qty">
            Quantity
          </label>
          <input
            id="qty"
            type="number"
            min={1}
            max={Math.max(1, product.stockQuantity)}
            value={quantity}
            onChange={(e) => setQuantity(Math.max(1, Number(e.target.value) || 1))}
            disabled={outOfStock}
            className="w-20 rounded-md border border-slate-300 px-2 py-1 text-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
          />
          <Button
            disabled={outOfStock}
            onClick={() => {
              add(product, quantity);
              toast.success(`Added ${quantity} x ${product.name} to cart`);
            }}
          >
            Add to cart
          </Button>
        </div>
      </Card>
    </div>
  );
}
