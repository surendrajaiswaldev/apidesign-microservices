import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { listMyOrders } from '../api/orders';
import { extractErrorMessage } from '../api/client';
import { OrderRow } from '../components/OrderRow';
import { Card } from '../components/ui/Card';
import type { Order } from '../types';

export function OrdersPage(): JSX.Element {
  const [orders, setOrders] = useState<Order[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    listMyOrders(0, 50)
      .then((res) => {
        if (!cancelled) setOrders(res.content);
      })
      .catch((err) => {
        if (!cancelled) setError(extractErrorMessage(err, 'Could not load orders'));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  return (
    <div className="space-y-4">
      <h1 className="text-2xl font-bold text-slate-900">Your orders</h1>

      {loading && <p className="text-slate-500">Loading orders...</p>}

      {!loading && error && (
        <div className="rounded-md border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          {error}
        </div>
      )}

      {!loading && !error && orders.length === 0 && (
        <Card>
          <p className="text-slate-600">You have not placed any orders yet.</p>
          <Link to="/products" className="mt-3 inline-block text-indigo-600 hover:underline">
            Browse products
          </Link>
        </Card>
      )}

      {!loading && !error && orders.length > 0 && (
        <div className="space-y-2">
          {orders.map((o) => (
            <OrderRow key={o.id} order={o} />
          ))}
        </div>
      )}
    </div>
  );
}
