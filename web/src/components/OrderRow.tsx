import { Link } from 'react-router-dom';
import { StatusBadge } from './StatusBadge';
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

export function OrderRow({ order }: { order: Order }): JSX.Element {
  return (
    <Link
      to={`/orders/${order.id}`}
      className="grid grid-cols-12 items-center gap-3 rounded-md border border-slate-200 bg-white px-4 py-3 text-sm hover:bg-slate-50"
    >
      <div className="col-span-4 font-medium text-slate-900">{order.orderNumber}</div>
      <div className="col-span-3 text-slate-600">{formatDate(order.createdAt)}</div>
      <div className="col-span-2">
        <StatusBadge status={order.status} />
      </div>
      <div className="col-span-2 text-right font-semibold text-slate-900">
        {formatPrice(order.totalAmount)}
      </div>
      <div className="col-span-1 text-right text-slate-400">&rsaquo;</div>
    </Link>
  );
}
