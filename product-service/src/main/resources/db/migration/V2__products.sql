CREATE TABLE products (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    sku VARCHAR(64) NOT NULL UNIQUE,
    price NUMERIC(12, 2) NOT NULL CHECK (price >= 0),
    stock_quantity INTEGER NOT NULL DEFAULT 0 CHECK (stock_quantity >= 0),
    category VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_products_category ON products(category);
CREATE INDEX idx_products_sku ON products(sku);

-- Seed a few rows so the React UI has something to show on first load
INSERT INTO products (name, description, sku, price, stock_quantity, category) VALUES
  ('Mechanical Keyboard', 'Tactile switches, hot-swappable', 'KBD-001', 129.99, 50, 'PERIPHERALS'),
  ('Wireless Mouse',      'Low-latency, USB-C',             'MOU-001',  59.99, 80, 'PERIPHERALS'),
  ('27" 4K Monitor',      'IPS panel, 60Hz',                'MON-001', 349.00, 20, 'DISPLAYS'),
  ('USB-C Hub',           '7-in-1',                         'HUB-001',  39.50, 100,'ACCESSORIES'),
  ('Laptop Stand',        'Aluminum, adjustable',           'STD-001',  49.00, 60, 'ACCESSORIES');
