-- Migration script to support chef orders
-- Run this SQL script on your MySQL database to update the orders table
-- 
-- Instructions:
-- 1. Connect to your MySQL database: mysql -u root -p
-- 2. Use the database: USE srfood;
-- 3. Run this script: SOURCE database_migration.sql; (or copy-paste the commands)

-- Make restaurant_id nullable to support chef orders
ALTER TABLE orders MODIFY COLUMN restaurant_id BIGINT NULL;

-- Verify chef_profile_id column exists (Hibernate should have added it)
-- If the column doesn't exist, uncomment the following line:
-- ALTER TABLE orders ADD COLUMN chef_profile_id BIGINT NULL;

-- Verify foreign key constraint exists (Hibernate should have added it)
-- If the constraint doesn't exist, uncomment the following line:
-- ALTER TABLE orders ADD CONSTRAINT fk_order_chef_profile FOREIGN KEY (chef_profile_id) REFERENCES chef_profiles(id);

