import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getOrder } from '../api/orders';
import { extractErrorMessage } from '../api/client';
import { Card } from '../components/ui/Card';
import { StatusBadge } from '../components/StatusBadge';
import type { Order } from '../types';

function formatPrice(value: number): string {
  return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(value);
}

function formatDate(iso: string): string {
  try {
    return new Date(iso).toLocaleString();
  } catch {
    return iso;
  }
}

export function OrderDetailPage(): JSX.Element {
  const { id } = useParams<{ id: string }>();
  const orderId = id ? Number(id) : NaN;
  const [order, setOrder] = useState<Order | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (Number.isNaN(orderId)) {
      setError('Invalid order id');
      setLoading(false);
      return;
    }
    let cancelled = false;
    setLoading(true);
    setError(null);
    getOrder(orderId)
      .then((o) => {
        if (!cancelled) setOrder(o);
      })
      .catch((err) => {
        if (!cancelled) setError(extractErrorMessage(err, 'Could not load order'));
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [orderId]);

  if (loading) return <p className="text-slate-500">Loading order...</p>;

  if (error || !order) {
    return (
      <div className="space-y-4">
        <Link to="/orders" className="text-sm text-indigo-600 hover:underline">
          &larr; Back to orders
        </Link>
        <div className="rounded-md border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          {error ?? 'Order not found'}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      <Link to="/orders" className="text-sm text-indigo-600 hover:underline">
        &larr; Back to orders
      </Link>

      <Card className="space-y-3">
        <div className="flex items-start justify-between">
          <div>
            <h1 className="text-2xl font-bold text-slate-900">Order {order.orderNumber}</h1>
            <p className="text-sm text-slate-500">Placed {formatDate(order.createdAt)}</p>
          </div>
          <StatusBadge status={order.status} />
        </div>
      </Card>

      <Card className="p-0">
        <div className="border-b border-slate-200 px-4 py-3 font-semibold text-slate-700">
          Items
        </div>
        <div className="divide-y divide-slate-200">
          {order.items.map((item) => (
            <div
              key={item.productId}
              className="flex items-center justify-between gap-4 px-4 py-3 text-sm"
            >
              <div className="flex-1">
                <p className="font-medium text-slate-900">{item.productName}</p>
                <p className="text-slate-500">
                  {item.quantity} &times; {formatPrice(item.unitPrice)}
                </p>
              </div>
              <div className="font-semibold text-slate-900">
                {formatPrice(item.unitPrice * item.quantity)}
              </div>
            </div>
          ))}
        </div>
        <div className="flex items-center justify-between border-t border-slate-200 bg-slate-50 px-4 py-3">
          <span className="font-semibold text-slate-700">Total</span>
          <span className="text-lg font-bold text-slate-900">
            {formatPrice(order.totalAmount)}
          </span>
        </div>
      </Card>
    </div>
  );
}
