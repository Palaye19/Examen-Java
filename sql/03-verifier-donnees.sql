-- ====================================================================
-- 03 - Contrôles sans afficher de secret
--   mysql -h 127.0.0.1 -u tp_api -p tp_rest < sql/03-verifier-donnees.sql
-- ====================================================================

-- Comptes : présence d'un hachage BCrypt vérifiée sans l'afficher
SELECT id, name, email, role,
       LEFT(password_hash, 4) AS prefixe_bcrypt,      -- $2a$ attendu
       LENGTH(password_hash)  AS longueur_hachage     -- 60 attendu
FROM users
ORDER BY id;

-- Produits
SELECT id, name, price, CHAR_LENGTH(description) AS longueur_description
FROM products
ORDER BY id;
