-- ====================================================================
-- 01 - Compte de connexion et bases du TP (MySQL 8 / MariaDB 10.4+)
-- À exécuter avec le compte d'administration MySQL (root).
--
-- Le mot de passe de tp_api n'est PAS écrit dans ce fichier : il est fourni
-- dans la variable de session @tp_password juste avant d'exécuter le script.
--   Windows : .\scripts\setup-windows.ps1 (le fait automatiquement)
--   Manuel  : mysql -u root -p
--             mysql> SET @tp_password = '<mot_de_passe_local_a_definir>';
--             mysql> SOURCE sql/01-create-user-and-databases.sql;
--
-- tp_api : ni administrateur, ni droit de créer d'autres bases ou d'autres comptes,
-- tous les droits uniquement sur tp_rest (démonstration) et tp_rest_test (tests).
-- Le script peut être relancé sans erreur.
-- ====================================================================

-- Arrêt si le mot de passe n'a pas été fourni
SET @check_pwd = IF(@tp_password IS NULL OR CHAR_LENGTH(@tp_password) < 8,
    'SIGNAL SQLSTATE ''45000'' SET MESSAGE_TEXT = ''Definissez @tp_password (8 caracteres minimum) avant ce script''',
    'DO 0');
PREPARE stmt FROM @check_pwd; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- 1. Bases en utf8mb4 (accents et caractères Unicode)
CREATE DATABASE IF NOT EXISTS tp_rest      CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS tp_rest_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- 2. Compte tp_api (connexions locales : localhost et 127.0.0.1)
SET @sql = CONCAT('CREATE USER IF NOT EXISTS ''tp_api''@''localhost'' IDENTIFIED BY ', QUOTE(@tp_password));
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = CONCAT('CREATE USER IF NOT EXISTS ''tp_api''@''127.0.0.1'' IDENTIFIED BY ', QUOTE(@tp_password));
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- Si le compte existait déjà : on met à jour son mot de passe
SET @sql = CONCAT('ALTER USER ''tp_api''@''localhost'' IDENTIFIED BY ', QUOTE(@tp_password));
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = CONCAT('ALTER USER ''tp_api''@''127.0.0.1'' IDENTIFIED BY ', QUOTE(@tp_password));
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
SET @sql = NULL;
SET @tp_password = NULL;

-- 3. Droits limités aux deux bases du TP (pas de GRANT OPTION, aucun droit global)
GRANT ALL PRIVILEGES ON tp_rest.*      TO 'tp_api'@'localhost', 'tp_api'@'127.0.0.1';
GRANT ALL PRIVILEGES ON tp_rest_test.* TO 'tp_api'@'localhost', 'tp_api'@'127.0.0.1';
FLUSH PRIVILEGES;

-- 4. Vérification : aucun privilège global (Super_priv, Create_user_priv = N)
SELECT User, Host, Super_priv, Create_user_priv, Grant_priv, Create_priv AS create_global
FROM mysql.user WHERE User = 'tp_api';
SHOW GRANTS FOR 'tp_api'@'localhost';
