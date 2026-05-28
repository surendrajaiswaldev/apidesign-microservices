import { Link } from 'react-router-dom';
import { Card } from './ui/Card';
import { Button } from './ui/Button';
import { useCart } from '../cart/CartContext';
import { useToast } from './Toast';
import type { Product } from '../types';

function formatPrice(value: number): string {
  return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(value);
}

export function ProductCard({ product }: { product: Product }): JSX.Element {
  const { add } = useCart();
  const toast = useToast();
  const outOfStock = product.stockQuantity <= 0;

  return (
    <Card className="flex flex-col">
      <div className="mb-1 text-xs uppercase tracking-wide text-slate-500">
        {product.category}
      </div>
      <Link
        to={`/products/${product.id}`}
        className="text-lg font-semibold text-slate-900 hover:text-indigo-700"
      >
        {product.name}
      </Link>
      <p className="mt-1 line-clamp-2 flex-1 text-sm text-slate-600">
        {product.description}
      </p>
      <div className="mt-3 flex items-center justify-between">
        <span className="text-lg font-bold text-slate-900">{formatPrice(product.price)}</span>
        <span className="text-xs text-slate-500">
          {outOfStock ? 'Out of stock' : `${product.stockQuantity} in stock`}
        </span>
      </div>
      <Button
        className="mt-3"
        disabled={outOfStock}
        onClick={() => {
          add(product, 1);
          toast.success(`Added ${product.name} to cart`);
        }}
      >
        Add to cart
      </Button>
    </Card>
  );
}
