-- ============================================
-- Setup Database pour MS4
-- ============================================

-- 1. Créer la base de données
CREATE DATABASE IF NOT EXISTS skycast_favorites CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE skycast_favorites;

-- 2. Créer la table Favorites
CREATE TABLE IF NOT EXISTS favorites (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id VARCHAR(255) NOT NULL,
    city_id BIGINT NOT NULL,
    city_name VARCHAR(255),
    country VARCHAR(255),
    alias VARCHAR(50),
    position INT NOT NULL,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    UNIQUE KEY uk_user_city (user_id, city_id),
    KEY idx_user_id (user_id),
    KEY idx_position (position)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Créer la table User Preferences
CREATE TABLE IF NOT EXISTS user_preferences (
    user_id VARCHAR(255) PRIMARY KEY,
    temperature_unit VARCHAR(50) NOT NULL DEFAULT 'celsius',
    wind_speed_unit VARCHAR(50) NOT NULL DEFAULT 'kmh',
    language VARCHAR(50) NOT NULL DEFAULT 'fr',
    theme VARCHAR(50) NOT NULL DEFAULT 'light',
    notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    default_city_id BIGINT,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    
    KEY idx_updated_at (updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Créer les indexes de performance
CREATE INDEX idx_favorites_user_position ON favorites(user_id, position);
CREATE INDEX idx_favorites_is_default ON favorites(user_id, is_default);

-- ✅ Base de données créée!
SHOW TABLES;
