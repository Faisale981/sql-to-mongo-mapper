-- Sample legacy schema and data for the demo (PostgreSQL).
CREATE TABLE customers   (id BIGINT PRIMARY KEY, name VARCHAR(100) NOT NULL, email VARCHAR(150));
CREATE TABLE products    (id BIGINT PRIMARY KEY, sku VARCHAR(30) NOT NULL, name VARCHAR(100) NOT NULL);
CREATE TABLE orders      (id BIGINT PRIMARY KEY,
                          customer_id BIGINT NOT NULL REFERENCES customers(id),
                          status VARCHAR(20) NOT NULL,
                          placed_at TIMESTAMP NOT NULL);
CREATE TABLE order_items (order_id BIGINT NOT NULL REFERENCES orders(id),
                          product_id BIGINT NOT NULL REFERENCES products(id),
                          qty INT NOT NULL,
                          unit_price NUMERIC(10,2) NOT NULL,
                          PRIMARY KEY (order_id, product_id));
CREATE INDEX idx_orders_customer ON orders(customer_id);

INSERT INTO customers SELECT g, 'Customer ' || g, 'c' || g || '@example.com' FROM generate_series(1, 200) g;
INSERT INTO products  SELECT g, 'SKU-' || lpad(g::text, 4, '0'), 'Product ' || g FROM generate_series(1, 50) g;
INSERT INTO orders    SELECT g, 1 + (g % 200), (ARRAY['new','paid','shipped'])[1 + (g % 3)],
                             now() - (g || ' hours')::interval
                      FROM generate_series(1, 2000) g;
INSERT INTO order_items
  SELECT o.id, ((o.id + k) % 50) + 1, 1 + (k % 3), ((((o.id + k) % 50) + 1) * 1.5)::numeric(10,2)
  FROM orders o, generate_series(1, 3) k;
