import { Link, NavLink, useNavigate } from 'react-router-dom';
import clsx from 'clsx';
import { useAuth } from '../auth/useAuth';
import { useCart } from '../cart/CartContext';

export function Header(): JSX.Element {
  const { isAuthenticated, user, logout } = useAuth();
  const { itemCount } = useCart();
  const navigate = useNavigate();

  const handleLogout = (): void => {
    logout();
    navigate('/login', { replace: true });
  };

  const linkClasses = ({ isActive }: { isActive: boolean }): string =>
    clsx(
      'rounded px-3 py-1.5 text-sm font-medium transition-colors',
      isActive ? 'bg-slate-700 text-white' : 'text-slate-200 hover:bg-slate-800 hover:text-white',
    );

  return (
    <header className="bg-slate-900 text-white">
      <div className="mx-auto flex max-w-6xl items-center justify-between px-4 py-3">
        <Link to="/" className="text-lg font-bold tracking-tight">
          APIDesign Shop
        </Link>
        <nav className="flex items-center gap-2">
          <NavLink to="/products" className={linkClasses}>
            Products
          </NavLink>
          <NavLink to="/cart" className={linkClasses}>
            Cart{itemCount > 0 ? ` (${itemCount})` : ''}
          </NavLink>
          {isAuthenticated ? (
            <>
              <NavLink to="/orders" className={linkClasses}>
                Orders
              </NavLink>
              <NavLink to="/profile" className={linkClasses}>
                Profile
              </NavLink>
              <span className="ml-2 hidden text-xs text-slate-400 sm:inline">
                {user?.email}
              </span>
              <button
                type="button"
                onClick={handleLogout}
                className="ml-2 rounded bg-red-600 px-3 py-1.5 text-sm font-medium hover:bg-red-700"
              >
                Logout
              </button>
            </>
          ) : (
            <>
              <NavLink to="/login" className={linkClasses}>
                Log in
              </NavLink>
              <NavLink
                to="/register"
                className="ml-1 rounded bg-indigo-600 px-3 py-1.5 text-sm font-medium hover:bg-indigo-700"
              >
                Sign up
              </NavLink>
            </>
          )}
        </nav>
      </div>
    </header>
  );
}
