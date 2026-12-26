-- Run as a PostgreSQL superuser, e.g.:  psql -U postgres -f schema.sql
CREATE DATABASE ecommerce_db;

-- Tables (users, products) are created automatically by Hibernate
-- (hibernate.hbm2ddl.auto=update) the first time the app starts.

-- users.user_type holds the two user types: 'ADMIN' or 'END_USER' (default 'END_USER').
-- Upgrading a database created by an earlier version, where this column was called "role"
-- (run BEFORE starting the new version of the app):
--   ALTER TABLE users RENAME COLUMN role TO user_type;
--   ALTER TABLE users RENAME CONSTRAINT users_role_check TO users_user_type_check;

-- Make an existing user an admin:
--   UPDATE users SET user_type = 'ADMIN' WHERE email = 'someone@example.com';

-- Social login (Google + Facebook): password becomes optional, plus provider columns.
-- New installs get these automatically. On an existing database run, BEFORE starting the new version:
--   ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;
--   ALTER TABLE users ADD COLUMN IF NOT EXISTS auth_provider varchar(20) NOT NULL DEFAULT 'LOCAL';
--   ALTER TABLE users DROP CONSTRAINT IF EXISTS users_auth_provider_check;
--   ALTER TABLE users ADD CONSTRAINT users_auth_provider_check CHECK (auth_provider IN ('LOCAL', 'FACEBOOK', 'GOOGLE'));
--   ALTER TABLE users ADD COLUMN IF NOT EXISTS facebook_id varchar(64) UNIQUE;
--   ALTER TABLE users ADD COLUMN IF NOT EXISTS google_id varchar(64) UNIQUE;
-- (If you ran the earlier Facebook-only version, first: ALTER TABLE users RENAME COLUMN provider_id TO facebook_id;)

-- Staff user types (Salesforce-style) + supervisor + deactivation, all on the users table.
-- users.user_type: ADMIN | SALES_MANAGER | TECHNICAL_ARCHITECT | EMPLOYEE | END_USER
-- Admins create every staff type; a Sales Manager creates Employees only and becomes their supervisor.
-- On an existing database run, BEFORE starting the new version:
--   ALTER TABLE users DROP CONSTRAINT IF EXISTS users_user_type_check;
--   ALTER TABLE users ADD CONSTRAINT users_user_type_check
--       CHECK (user_type IN ('ADMIN', 'SALES_MANAGER', 'TECHNICAL_ARCHITECT', 'EMPLOYEE', 'END_USER'));
--   ALTER TABLE users ADD COLUMN IF NOT EXISTS active boolean NOT NULL DEFAULT true;
--   ALTER TABLE users ADD COLUMN IF NOT EXISTS supervisor_id bigint;
--   ALTER TABLE users ADD CONSTRAINT fk_users_supervisor FOREIGN KEY (supervisor_id) REFERENCES users(id) ON DELETE SET NULL;

-- Permissions per staff user type are stored in user_type_permissions (edited on /admin/permissions).
-- Hibernate creates the table and the app fills it with the defaults on first start:
--   CREATE TABLE user_type_permissions (
--       id bigserial PRIMARY KEY,
--       user_type varchar(20) NOT NULL,   -- SALES_MANAGER | TECHNICAL_ARCHITECT | EMPLOYEE
--       permission varchar(40) NOT NULL,  -- VIEW_DASHBOARD | VIEW_ORDER_REPORT | UPDATE_ORDER_STATUS | VIEW_USER_REPORT | MANAGE_TEAM
--       CONSTRAINT uk_user_type_permission UNIQUE (user_type, permission)
--   );
-- ADMIN always has every permission and END_USER none; neither is stored here.

-- Add to Cart / Order Summary module.
-- Products get a stock level (run BEFORE starting the new version, so existing products are not "out of stock"):
--   ALTER TABLE products ADD COLUMN IF NOT EXISTS stock_quantity integer NOT NULL DEFAULT 0;
--   UPDATE products SET stock_quantity = 50 WHERE stock_quantity = 0;
--   ALTER TABLE products ADD CONSTRAINT chk_products_stock_non_negative CHECK (stock_quantity >= 0);
-- Hibernate then creates the rest automatically (hbm2ddl.auto=update):
--   carts(id, user_id UNIQUE NULL -> users, guest_token UNIQUE NULL, updated_at)
--       one cart per logged-in user, or per anonymous visitor (guest_token = their "cart_token" cookie)
--   cart_items(id, cart_id -> carts, product_id -> products, quantity, unit_price, UNIQUE(cart_id, product_id))
--   orders gains: subtotal, tax_rate, tax_amount, delivery_fee (total_amount = final payable amount)

-- Payments: Cash on Delivery, Razorpay online payment, OTP-verified mobile, receipts.
-- Created automatically by Hibernate (hbm2ddl.auto=update); for reference:
--   orders gains:
--     payment_method varchar(20) NOT NULL DEFAULT 'COD'       -- COD | ONLINE
--     payment_status varchar(20) NOT NULL DEFAULT 'PENDING'   -- PENDING | PAID (COD becomes PAID when DELIVERED)
--     razorpay_order_id varchar(40) UNIQUE, razorpay_payment_id varchar(40), paid_at timestamp
--     ship_name, ship_phone, ship_email, ship_address, ship_city, ship_pincode   -- delivery contact & address
--   users gains:
--     verified_phone varchar(10)   -- mobile number confirmed by OTP; later checkouts with it skip the OTP

-- Pricing rules, edited on /admin/pricing. One row (id = 1).
-- Hibernate creates the table and the app fills it with the defaults on first start:
--   CREATE TABLE pricing_settings (
--       id bigint PRIMARY KEY,
--       gst_rate numeric(5,4) NOT NULL,              -- 0.1800 = 18%
--       free_delivery_above numeric(10,2) NOT NULL,
--       delivery_fee numeric(10,2) NOT NULL,
--       cod_max_amount numeric(10,2) NOT NULL,
--       max_qty_per_item integer NOT NULL
--   );

-- Every table has created_at and updated_at (timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP), see models/BaseEntity.
-- Hibernate adds the missing columns on the next start; rows that already exist get the time of that start.
-- Optional, run once AFTER that first start, to use the older dates that are already known:
--   UPDATE users  SET updated_at = created_at;
--   UPDATE carts  SET created_at = updated_at;
--   UPDATE orders SET created_at = order_date, updated_at = coalesce(paid_at, order_date);
--   UPDATE order_items i SET created_at = o.order_date, updated_at = o.order_date FROM orders o WHERE o.id = i.order_id;
