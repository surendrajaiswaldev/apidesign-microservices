import { orderApi } from './client';
import type { CreateOrderRequest, Order, PageResponse } from '../types';

export async function createOrder(payload: CreateOrderRequest): Promise<Order> {
  const res = await orderApi.post<Order>('/orders', payload);
  return res.data;
}

export async function listMyOrders(page = 0, size = 20): Promise<PageResponse<Order>> {
  const res = await orderApi.get<PageResponse<Order>>('/orders/me', {
    params: { page, size },
  });
  return res.data;
}

export async function getOrder(id: number): Promise<Order> {
  const res = await orderApi.get<Order>(`/orders/${id}`);
  return res.data;
}
