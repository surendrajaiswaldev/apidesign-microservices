// TypeScript types matching the API DTOs from auth/user/product/order services.

// --- auth-service ---
export interface AuthRequest {
  email: string;
  password: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: 'Bearer';
  expiresIn: number;
}

export interface RefreshRequest {
  refreshToken: string;
}

// RFC 7807 ProblemDetail (Spring's default error shape).
export interface ProblemDetail {
  type?: string;
  title: string;
  status: number;
  detail?: string;
  instance?: string;
  // arbitrary extension fields
  [key: string]: unknown;
}

// --- user-service ---
export interface UserProfile {
  id: number;
  authUserId: number;
  firstName?: string;
  lastName?: string;
  phone?: string;
  addressLine?: string;
  city?: string;
  country?: string;
  createdAt: string;
  updatedAt: string;
}

export type UpdateProfileRequest = Partial<
  Pick<UserProfile, 'firstName' | 'lastName' | 'phone' | 'addressLine' | 'city' | 'country'>
>;

// --- product-service ---
export interface Product {
  id: number;
  name: string;
  description: string;
  price: number;
  stockQuantity: number;
  category: string;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
}

// --- order-service ---
export type OrderStatus =
  | 'PENDING'
  | 'CONFIRMED'
  | 'SHIPPED'
  | 'DELIVERED'
  | 'CANCELLED';

export interface OrderItem {
  productId: number;
  productName: string;
  quantity: number;
  unitPrice: number;
}

export interface Order {
  id: number;
  orderNumber: string;
  status: OrderStatus;
  totalAmount: number;
  items: OrderItem[];
  createdAt: string;
}

export interface CreateOrderItemRequest {
  productId: number;
  quantity: number;
}

export interface CreateOrderRequest {
  items: CreateOrderItemRequest[];
}

// --- client-side cart ---
export interface CartItem {
  productId: number;
  productName: string;
  unitPrice: number;
  quantity: number;
}

// --- auth context user (decoded from JWT) ---
export interface AuthUser {
  authUserId: number;
  email: string;
  roles: string[];
}
