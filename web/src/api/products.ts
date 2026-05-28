import { productApi } from './client';
import type { PageResponse, Product } from '../types';

export async function listProducts(page = 0, size = 20): Promise<PageResponse<Product>> {
  const res = await productApi.get<PageResponse<Product>>('/products', {
    params: { page, size },
  });
  return res.data;
}

export async function getProduct(id: number): Promise<Product> {
  const res = await productApi.get<Product>(`/products/${id}`);
  return res.data;
}
