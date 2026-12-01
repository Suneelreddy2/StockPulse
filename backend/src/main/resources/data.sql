-- StockPulse Seed Data (8 Products + Initial Snapshot & Demo Pending Review)

INSERT INTO products (id, sku, name, category, current_price, stock_level, reorder_threshold, demand_velocity, status, cost_price, supplier_id) VALUES
  ('PRD-001', 'SKU-ELEC-001', 'Wireless Earbuds Pro',     'ELECTRONICS', 79.99,  45,  20, 3,  'ACTIVE',               38.00, 'SUP-ELEC-01'),
  ('PRD-002', 'SKU-ELEC-002', 'USB-C Hub 7-Port',           'ELECTRONICS', 34.99,  120, 30, 1,  'ACTIVE',               14.50, 'SUP-ELEC-01'),
  ('PRD-003', 'SKU-APP-001',  'Organic Cotton T-Shirt',     'APPAREL',     24.99,  8,   15, 12, 'PRICE_REVIEW_PENDING', 9.00,  'SUP-APP-02'),
  ('PRD-004', 'SKU-APP-002',  'Running Shorts — Navy',      'APPAREL',     39.99,  55,  20, 2,  'ACTIVE',               16.00, 'SUP-APP-02'),
  ('PRD-005', 'SKU-HOME-001', 'Ceramic Pour-Over Set',      'HOME',        49.99,  22,  10, 4,  'ACTIVE',               21.00, 'SUP-HOME-03'),
  ('PRD-006', 'SKU-HOME-002', 'LED Desk Lamp — Dimmable',   'HOME',        59.99,  0,   15, 0,  'OUT_OF_STOCK',         25.00, 'SUP-HOME-03'),
  ('PRD-007', 'SKU-ELEC-003', 'Portable Charger 20K',       'ELECTRONICS', 44.99,  18,  25, 8,  'ACTIVE',               19.50, 'SUP-ELEC-01'),
  ('PRD-008', 'SKU-APP-003',  'Hoodie — Heather Grey',      'APPAREL',     54.99,  11,  12, 15, 'ACTIVE',               22.00, 'SUP-APP-02');

-- Initial pending suggestions for PRD-003 (already in PRICE_REVIEW_PENDING)
INSERT INTO pricing_suggestions (product_id, current_price, recommended_price, direction, confidence, reasoning, status, trigger_reason, flagged_for_review, strategy_used, created_at) VALUES
  ('PRD-003', 24.99, 27.49, 'INCREASE', 0.84, 'Stock level (8) is 46.7% below reorder threshold (15) while maintaining strong 24h demand velocity (12 units). Modest 10% price increase protects remaining inventory until replenishment arrives.', 'PENDING', 'INVENTORY_LOW', false, 'SEED_BASELINE', CURRENT_TIMESTAMP);

INSERT INTO reorder_suggestions (product_id, current_stock, recommended_quantity, suggested_lead_time_days, confidence, reasoning, status, trigger_reason, strategy_used, created_at) VALUES
  ('PRD-003', 8, 37, 5, 0.88, 'Current stock (8) is below reorder threshold (15) with velocity of 12 units/24h (under 1 day of cover). Ordering 37 units restores buffer to 3x reorder threshold.', 'PENDING', 'INVENTORY_LOW', 'SEED_BASELINE', CURRENT_TIMESTAMP);

INSERT INTO inventory_snapshots (product_id, stock_level, demand_velocity, timestamp, trigger_reason) VALUES
  ('PRD-003', 8, 12, CURRENT_TIMESTAMP, 'INITIAL'),
  ('PRD-007', 18, 8, CURRENT_TIMESTAMP, 'INITIAL'),
  ('PRD-008', 11, 15, CURRENT_TIMESTAMP, 'INITIAL');

INSERT INTO price_history (product_id, previous_price, price, trigger_reason, note, recorded_at) VALUES
  ('PRD-001', NULL,  74.99, 'INITIAL',       'Initial launch price',                    DATEADD('DAY', -14, CURRENT_TIMESTAMP)),
  ('PRD-001', 74.99, 79.99, 'DEMAND_SPIKE',  'Approved seasonal demand adjustment',     DATEADD('DAY', -5,  CURRENT_TIMESTAMP)),
  ('PRD-002', NULL,  34.99, 'INITIAL',       'Initial catalog price',                   DATEADD('DAY', -14, CURRENT_TIMESTAMP)),
  ('PRD-003', NULL,  22.99, 'INITIAL',       'Initial catalog price',                   DATEADD('DAY', -10, CURRENT_TIMESTAMP)),
  ('PRD-003', 22.99, 24.99, 'INVENTORY_LOW', 'Approved low-stock protection bump',      DATEADD('DAY', -3,  CURRENT_TIMESTAMP)),
  ('PRD-004', NULL,  39.99, 'INITIAL',       'Initial catalog price',                   DATEADD('DAY', -14, CURRENT_TIMESTAMP)),
  ('PRD-005', NULL,  49.99, 'INITIAL',       'Initial catalog price',                   DATEADD('DAY', -14, CURRENT_TIMESTAMP)),
  ('PRD-006', NULL,  59.99, 'INITIAL',       'Initial catalog price',                   DATEADD('DAY', -14, CURRENT_TIMESTAMP)),
  ('PRD-007', NULL,  41.99, 'INITIAL',       'Initial catalog price',                   DATEADD('DAY', -9,  CURRENT_TIMESTAMP)),
  ('PRD-007', 41.99, 44.99, 'INVENTORY_LOW', 'Approved replenishment margin protection',DATEADD('DAY', -2,  CURRENT_TIMESTAMP)),
  ('PRD-008', NULL,  49.99, 'INITIAL',       'Initial catalog price',                   DATEADD('DAY', -7,  CURRENT_TIMESTAMP)),
  ('PRD-008', 49.99, 54.99, 'DEMAND_SPIKE',  'Approved viral demand capture',           DATEADD('DAY', -1,  CURRENT_TIMESTAMP));
