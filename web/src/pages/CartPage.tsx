import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useCart } from '../cart/CartContext';
import { createOrder } from '../api/orders';
import { extractErrorMessage } from '../api/client';
import { useToast } from '../components/Toast';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';

function formatPrice(value: number): string {
  return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(value);
}

export function CartPage(): JSX.Element {
  const { items, totalAmount, updateQuantity, remove, clear } = useCart();
  const [submitting, setSubmitting] = useState(false);
  const toast = useToast();
  const navigate = useNavigate();

  const handleCheckout = async (): Promise<void> => {
    if (items.length === 0) return;
    setSubmitting(true);
    try {
      const order = await createOrder({
        items: items.map((i) => ({ productId: i.productId, quantity: i.quantity })),
      });
      clear();
      toast.success(`Order ${order.orderNumber} placed`);
      navigate(`/orders/${order.id}`, { replace: true });
    } catch (err) {
      toast.error(extractErrorMessage(err, 'Checkout failed'));
    } finally {
      setSubmitting(false);
    }
  };

  if (items.length === 0) {
    return (
      <div className="space-y-4">
        <h1 className="text-2xl font-bold text-slate-900">Your cart</h1>
        <Card>
          <p className="text-slate-600">Your cart is empty.</p>
          <Link to="/products" className="mt-3 inline-block text-indigo-600 hover:underline">
            Browse products
          </Link>
        </Card>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-bold text-slate-900">Your cart</h1>

      <Card className="divide-y divide-slate-200 p-0">
        {items.map((item) => (
          <div key={item.productId} className="flex items-center gap-4 p-4">
            <div className="flex-1">
              <Link
                to={`/products/${item.productId}`}
                className="font-medium text-slate-900 hover:text-indigo-700"
              >
                {item.productName}
              </Link>
              <p className="text-sm text-slate-500">{formatPrice(item.unitPrice)} each</p>
            </div>
            <input
              type="number"
              min={1}
              value={item.quantity}
              onChange={(e) => updateQuantity(item.productId, Math.max(1, Number(e.target.value) || 1))}
              className="w-20 rounded-md border border-slate-300 px-2 py-1 text-sm focus:border-indigo-500 focus:outline-none focus:ring-1 focus:ring-indigo-500"
            />
            <div className="w-24 text-right font-semibold text-slate-900">
              {formatPrice(item.unitPrice * item.quantity)}
            </div>
            <Button variant="ghost" size="sm" onClick={() => remove(item.productId)}>
              Remove
            </Button>
          </div>
        ))}
      </Card>

      <Card className="flex items-center justify-between">
        <div>
          <p className="text-sm text-slate-500">Total</p>
          <p className="text-2xl font-bold text-slate-900">{formatPrice(totalAmount)}</p>
        </div>
        <div className="flex gap-2">
          <Button variant="secondary" onClick={clear} disabled={submitting}>
            Clear cart
          </Button>
          <Button onClick={handleCheckout} disabled={submitting}>
            {submitting ? 'Placing order...' : 'Checkout'}
          </Button>
        </div>
      </Card>
    </div>
  );
}
