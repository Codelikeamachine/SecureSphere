-- V2__insert_initial_admin.sql
-- Insert the default super admin account with temporary password hash for baseline compatibility.
INSERT INTO users (username, email, password_hash, role, created_at, updated_at)
SELECT 'sa', 'admin@vultracker.local', '$2a$10$EUzDxeqvFv8mEk6eOy7jqOLpMI8oHgEcFAqJmfZlO1pHFEGMp4nwy', 'ADMIN', NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'sa');


