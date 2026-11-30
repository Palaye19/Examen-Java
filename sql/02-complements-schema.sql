-- ====================================================================
-- 02 - Compléments au schéma créé par ddl-auto=update (profil tp)
-- À exécuter APRÈS un premier démarrage de l'application, avec tp_api :
--   mysql -h 127.0.0.1 -u tp_api -p tp_rest < sql/02-complements-schema.sql
--
-- update crée les tables et colonnes manquantes, mais ne remplace pas des
-- migrations : il n'ajoute pas toujours les contraintes sur une table existante
-- et ne corrige pas celles déjà présentes. Ce script ajoute, de façon reproductible
-- (relançable sans erreur), les contraintes exigées par le sujet.
-- Requiert MySQL 8.0.16+ ou MariaDB 10.2+ (contraintes CHECK).
-- ====================================================================

-- Unicité de l'email (index uk_users_email)
SET @n = (SELECT COUNT(*) FROM information_schema.statistics
          WHERE table_schema = DATABASE() AND table_name = 'users' AND index_name = 'uk_users_email');
SET @sql = IF(@n = 0, 'ALTER TABLE users ADD CONSTRAINT uk_users_email UNIQUE (email)', 'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Rôle stocké par son libellé
SET @n = (SELECT COUNT(*) FROM information_schema.table_constraints
          WHERE constraint_schema = DATABASE() AND table_name = 'users' AND constraint_name = 'ck_users_role');
SET @sql = IF(@n = 0, 'ALTER TABLE users ADD CONSTRAINT ck_users_role CHECK (role IN (''USER'', ''ADMIN''))', 'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Longueur des noms (2 à 100 après nettoyage)
SET @n = (SELECT COUNT(*) FROM information_schema.table_constraints
          WHERE constraint_schema = DATABASE() AND table_name = 'users' AND constraint_name = 'ck_users_name_length');
SET @sql = IF(@n = 0, 'ALTER TABLE users ADD CONSTRAINT ck_users_name_length CHECK (CHAR_LENGTH(name) BETWEEN 2 AND 100)', 'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

SET @n = (SELECT COUNT(*) FROM information_schema.table_constraints
          WHERE constraint_schema = DATABASE() AND table_name = 'products' AND constraint_name = 'ck_products_name_length');
SET @sql = IF(@n = 0, 'ALTER TABLE products ADD CONSTRAINT ck_products_name_length CHECK (CHAR_LENGTH(name) BETWEEN 2 AND 100)', 'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Prix strictement positif (decimal(12,2) : au plus deux décimales)
SET @n = (SELECT COUNT(*) FROM information_schema.table_constraints
          WHERE constraint_schema = DATABASE() AND table_name = 'products' AND constraint_name = 'ck_products_price_positive');
SET @sql = IF(@n = 0, 'ALTER TABLE products ADD CONSTRAINT ck_products_price_positive CHECK (price > 0)', 'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Vérification
SELECT table_name, constraint_name, constraint_type
FROM information_schema.table_constraints
WHERE constraint_schema = DATABASE() AND table_name IN ('users', 'products')
ORDER BY table_name, constraint_name;
