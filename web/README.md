# APIDesign Web UI

React 18 storefront for the APIDesign microservices learning project. Talks to
the four backend services (auth, user, product, order) via Axios and renders a
small e-commerce flow.

## Stack

- React 18.3 + TypeScript 5 + Vite 5
- Tailwind CSS 3.4
- React Router 6
- Axios (with JWT injection + refresh-on-401 interceptor)
- React Context for auth, cart, and toast state (no Redux/Zustand)

## Prerequisites

- Node.js 20 or newer
- npm 10+ (ships with Node 20)
- Backend services running on `localhost:8081-8084` (the UI degrades
  gracefully and shows errors when they aren't up yet)

## Setup

```bash
cd web
npm install
```

## Run

```bash
npm run dev      # vite dev server at http://localhost:5173
npm run build    # type-check + production build into dist/
npm run preview  # serve the production build locally
npm run lint     # type-check only (no emit)
```

## Environment variables

Vite reads `.env` (and `.env.local` if present). Defaults work for local dev.

| Variable           | Default                  | Used by                |
|--------------------|--------------------------|------------------------|
| VITE_AUTH_URL      | http://localhost:8081    | auth-service client    |
| VITE_USER_URL      | http://localhost:8082    | user-service client    |
| VITE_PRODUCT_URL   | http://localhost:8083    | product-service client |
| VITE_ORDER_URL     | http://localhost:8084    | order-service client   |

Copy `.env.example` to `.env` and edit if your services run elsewhere.

## Token handling (read this before forking)

- The **access token** lives only in React state (memory). It is never
  written to `localStorage`/`sessionStorage` to limit XSS blast radius.
- The **refresh token** is stored in `localStorage` under
  `apidesign.refreshToken`. This is acceptable for a learning project.
  Production deployments should switch to an `httpOnly`, `Secure`,
  `SameSite=Strict` cookie set by the auth-service.
- On a 401 from any service, the Axios response interceptor calls
  `/auth/refresh` once; on success it replays the original request, on
  failure it clears tokens and the UI redirects to `/login`.

## Demo flow

1. Visit http://localhost:5173 (redirects to `/products`).
2. Click **Sign up** &rarr; create an account.
3. Browse products on `/products`, open a detail page, **Add to cart**.
4. Open `/cart`, adjust quantities, click **Checkout**.
5. You land on `/orders/:id` showing the new order; `/orders` lists history.
6. Edit your shipping details on `/profile`.

## Project layout

```
src/
  api/         axios clients + service modules
  auth/        AuthContext, useAuth, ProtectedRoute
  cart/        client-side CartContext (localStorage-persisted)
  components/  Layout/Header/Footer + ProductCard/OrderRow/StatusBadge + ui/
  pages/       one file per route
  App.tsx      <Routes>
  main.tsx     React entry
  types.ts     API DTO types
```
