# TP – API REST sécurisée avec Spring Boot

API JSON de gestion des **produits** et des **utilisateurs** : Spring Boot, **MySQL**, authentification par **JWT** (rôles `USER` / `ADMIN`), documentation et démonstration avec **Swagger UI**.

> **Choix de base de données** : le sujet prévoit PostgreSQL ; ce projet utilise **MySQL** (MySQL 8.0.16+ ou MariaDB 10.4+, fournis par XAMPP, Laragon ou WampServer). Le compte `tp_api`, les bases `tp_rest` / `tp_rest_test`, les variables d'environnement et les contraintes suivent les mêmes exigences que celles demandées pour PostgreSQL.

> Toutes les valeurs de ce document sont **fictives**. Les marqueurs `<...>` sont à remplacer localement. Aucun secret ne doit être commité.

---

## Sommaire

1. [Versions](#1-versions)
2. [Prérequis et vérification du JDK](#2-prérequis-et-vérification-du-jdk)
3. [Organisation du projet](#3-organisation-du-projet)
4. [Installation sur une machine vierge](#4-installation-sur-une-machine-vierge)
5. [Premier ADMIN (profil bootstrap)](#5-premier-admin-profil-bootstrap)
6. [Créer un USER de test](#6-créer-un-user-de-test)
7. [Swagger UI et parcours de démonstration](#7-swagger-ui-et-parcours-de-démonstration)
8. [Routes de l'API](#8-routes-de-lapi)
9. [Formats et règles de validation](#9-formats-et-règles-de-validation)
10. [Format des erreurs](#10-format-des-erreurs)
11. [Choix de sécurité](#11-choix-de-sécurité)
12. [MySQL : `ddl-auto=update` et compléments SQL](#12-mysql--ddl-autoupdate-et-compléments-sql)
13. [Tests](#13-tests)
14. [Vérification finale](#14-vérification-finale)
15. [Dépannage](#15-dépannage)

---

## 1. Versions

| Composant | Version | Où |
|---|---|---|
| Java | **21** (LTS) | `pom.xml` → `java.version` |
| Spring Boot | **3.5.6** | `pom.xml` → parent |
| Maven | **3.9.x** (3.9 minimum, contrôlé par `maven-enforcer-plugin`) | – |
| Spring Web | géré par Spring Boot 3.5.6 (Spring Framework 6.2) | `spring-boot-starter-web` |
| Sécurité | Spring Security 6.5 (géré par Spring Boot) | `spring-boot-starter-security` |
| JPA | Spring Data JPA / Hibernate 6.6 (géré par Spring Boot) | `spring-boot-starter-data-jpa` |
| MySQL | pilote MySQL Connector/J géré par Spring Boot ; serveur **MySQL 8.0.16+ ou MariaDB 10.4+** | `com.mysql:mysql-connector-j` |
| JWT | **JJWT 0.12.6** (HS256) | `pom.xml` → `jjwt.version` |
| Documentation (Swagger) | **Springdoc OpenAPI 2.8.9** | `pom.xml` → `springdoc.version` |

## 2. Prérequis et vérification du JDK

- JDK 21, Maven 3.9+ (ou celui intégré à IntelliJ), MySQL 8.0.16+ ou MariaDB 10.4+, Git.
  - Windows : XAMPP, Laragon ou WampServer (démarrez le service MySQL), ou MySQL Installer.
  - macOS : `brew install openjdk@21 maven mysql` puis `brew services start mysql` (ou MAMP).

Vérifiez que **Maven utilise bien le JDK 21** :

```bash
mvn -version
# Attendu : "Apache Maven 3.9.x" et "Java version: 21..."
```

Si Maven affiche une autre version de Java, corrigez `JAVA_HOME` :

```bash
# macOS
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
```
```powershell
# Windows PowerShell (adaptez le chemin)
$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-21"
```

Le build échoue volontairement (`maven-enforcer-plugin`) si le JDK n'est pas en version 21 ou plus.

Compilation seule : `mvn -DskipTests package`. Sans variables d'environnement, l'application **refuse de démarrer** et liste les variables manquantes : c'est le comportement attendu (étape I.4).

## 3. Organisation du projet

```
src/main/java/sn/isep/tprest
├── TpRestApiApplication.java
├── config/       JwtProperties, OpenApiConfig, ClockConfig, RequiredSettingsCheck (secrets obligatoires)
├── entity/       User, Product, Role (entités JPA, jamais exposées dans l'API)
├── dto/          auth/ user/ product/ : formats de requête et de réponse
├── repository/   UserRepository, ProductRepository (accès aux données)
├── service/      UserService, ProductService, AuthService (règles métier)
├── validation/   InputRules, FieldErrors (normalisation et règles de l'étape IV)
├── controller/   AuthController, ProductController, UserController (HTTP uniquement)
├── security/     SecurityConfig, JwtService, JwtAuthenticationFilter, gestion 401/403 JSON
├── exception/    ApiError, GlobalExceptionHandler, exceptions métier
└── bootstrap/    AdminBootstrapRunner (profil bootstrap)
src/main/resources
├── application.properties       commun : tout vient des variables d'environnement
└── application-tp.properties    profil tp : ddl-auto=update, Swagger activé, TTL 900 s
sql/        scripts MySQL (compte, bases, compléments, contrôles)
scripts/    chargement du .env, génération de la clé JWT (macOS/Linux et Windows)
```

Les contrôleurs reçoivent les requêtes et appellent les services ; les règles métier sont dans les services ; les repositories accèdent aux données. Les identifiants sont générés par MySQL (`AUTO_INCREMENT`, stratégie `IDENTITY`) : un `id` envoyé dans un corps de requête est refusé (400).

## 4. Installation sur une machine vierge

> **Raccourci Windows** : `scripts\setup-windows.ps1` enchaîne les étapes 4.2 à 4.4 (compte MySQL et bases, `.env` avec clé JWT générée, compilation, création des tables, compléments SQL). Il trouve MySQL de XAMPP, Laragon, WampServer ou MySQL Server. Depuis le Terminal d'IntelliJ (dossier du projet) :
> ```powershell
> powershell -ExecutionPolicy Bypass -File scripts\setup-windows.ps1
> ```
> Les étapes ci-dessous détaillent ce que fait le script (et restent la procédure pour macOS / Linux).

### 4.1 Récupérer le projet

```bash
git clone <url_du_depot_github>
cd tp-rest-api
```

### 4.2 Créer le compte `tp_api` et les bases

MySQL doit être démarré (XAMPP / Laragon / WampServer : *Start MySQL*). Avec le **compte d'administration** `root` :

```bash
mysql -u root -p
```
```sql
SET @tp_password = '<mot_de_passe_local_a_definir>';
SOURCE sql/01-create-user-and-databases.sql;
```

Sous Windows, `scripts\setup-windows.ps1` fait cette étape pour vous (mots de passe saisis de façon masquée). Le script SQL (relançable sans erreur) :

| Action | Détail |
|---|---|
| `CREATE DATABASE tp_rest CHARACTER SET utf8mb4` | base de la démonstration |
| `CREATE DATABASE tp_rest_test CHARACTER SET utf8mb4` | base séparée pour les tests d'intégration |
| `CREATE USER 'tp_api'@'localhost'` (et `@'127.0.0.1'`) | compte de connexion, mot de passe pris dans `@tp_password` (jamais écrit dans le fichier) |
| `GRANT ALL PRIVILEGES ON tp_rest.* / tp_rest_test.* TO tp_api` | droits limités à ces deux bases : créer et utiliser ses tables |
| aucun privilège global, pas de `GRANT OPTION` | `tp_api` n'est pas administrateur et ne peut créer ni d'autres bases ni d'autres comptes |

Vérification :

```bash
mysql -h 127.0.0.1 -u tp_api -p tp_rest -e "SELECT CURRENT_USER(), DATABASE();"
```

Spring Boot se connecte **toujours** avec `tp_api`, jamais avec `root`.

### 4.3 Configurer les variables d'environnement

| Variable | Exemple documentaire (sans secret réel) | Usage |
|---|---|---|
| `DB_URL` | `jdbc:mysql://127.0.0.1:3306/tp_rest?allowPublicKeyRetrieval=true&useSSL=false` | URL JDBC → `spring.datasource.url` |
| `DB_USERNAME` | `tp_api` | Identifiant → `spring.datasource.username` |
| `DB_PASSWORD` | `<mot_de_passe_local_a_definir>` | Secret → `spring.datasource.password` |
| `JWT_SECRET_BASE64` | `<cle_base64_generee_localement>` | Clé de signature JWT |
| `JWT_TTL_SECONDS` | `900` | Validité du token : 15 minutes |
| `SPRING_PROFILES_ACTIVE` | `tp` | Profil d'exécution du TP |
| `TEST_DB_URL` | `jdbc:mysql://127.0.0.1:3306/tp_rest_test?allowPublicKeyRetrieval=true&useSSL=false` | Base des tests (facultatif, c'est la valeur par défaut) |

1. Copiez le modèle (le fichier `.env` est ignoré par Git) :

   ```bash
   cp .env.example .env              # macOS / Linux
   ```
   ```powershell
   Copy-Item .env.example .env       # Windows
   ```

2. Générez la clé JWT : **32 octets aléatoires** encodés en Base64. Une phrase ou 32 caractères tapés à la main ne conviennent pas.

   ```bash
   ./scripts/generate-jwt-secret.sh          # macOS / Linux (équivaut à : openssl rand -base64 32)
   ```
   ```powershell
   .\scripts\generate-jwt-secret.ps1         # Windows
   ```

   Le script vérifie la taille après décodage (32 octets). Collez la ligne `JWT_SECRET_BASE64=...` dans `.env`.

3. Renseignez `DB_PASSWORD` avec le mot de passe de `tp_api` choisi à l'étape 4.2. Format du fichier : `CLE=valeur`, sans guillemets ni espaces autour de `=`.

**Comment `.env` est chargé** : Spring Boot **ne lit pas** `.env` tout seul. Deux mécanismes, au choix :
- `application.properties` contient `spring.config.import=optional:file:.env[.properties]` : au démarrage, Spring Boot importe **explicitement** le fichier `.env` du dossier de lancement s'il existe (format `CLE=valeur` des fichiers `.properties` : pas de guillemets ; un `\` dans un mot de passe doit être doublé). Les variables d'environnement réelles restent prioritaires. C'est ce qui permet de lancer l'API directement depuis IntelliJ.
- Les scripts `scripts/with-env.sh` (macOS/Linux) et `scripts/with-env.ps1` (Windows) exportent les variables de `.env` dans l'environnement du processus, puis lancent la commande demandée (utile pour `SPRING_PROFILES_ACTIVE`, qui doit être une vraie variable d'environnement ou un argument `-Dspring.profiles.active=tp`).

**IntelliJ** : le dossier `.run/` fournit des configurations prêtes (menu déroulant en haut à droite) : « TpRestApi (profil tp) », « TpRestApi (premier ADMIN - bootstrap) », « Compiler (mvn package) » et « Tests (mvn test) ».

**Démarrage refusé si un secret manque** : `RequiredSettingsCheck` arrête l'application et liste les variables absentes. `JwtService` refuse une clé non Base64 ou de moins de 32 octets, et une durée nulle ou négative. Aucune valeur de secours n'existe dans le code.

### 4.4 Premier démarrage et compléments SQL

```bash
./scripts/with-env.sh mvn spring-boot:run          # macOS / Linux
```
```powershell
.\scripts\with-env.ps1 mvn spring-boot:run         # Windows
```

Au premier démarrage (profil `tp`), Hibernate crée les tables `users` et `products`. Arrêtez l'application (`Ctrl+C`), puis appliquez les contraintes complémentaires (script reproductible, relançable) :

```bash
mysql -h 127.0.0.1 -u tp_api -p tp_rest < sql/02-complements-schema.sql
```

Redémarrez : `./scripts/with-env.sh mvn spring-boot:run`. L'application démarre sans erreur sur `http://localhost:8080`.

## 5. Premier ADMIN (profil bootstrap)

Le profil `bootstrap` est **désactivé par défaut**. Il s'active localement, **en complément de `tp`**, avec des variables **temporaires** définies dans le terminal (pas dans `.env`). Lancez **une seule instance**.

**macOS / Linux :**

```bash
export SPRING_PROFILES_ACTIVE=tp,bootstrap
export BOOTSTRAP_ADMIN_NAME="Admin TP"
export BOOTSTRAP_ADMIN_EMAIL="admin.tp@example.com"
read -rs -p "Mot de passe du premier ADMIN : " BOOTSTRAP_ADMIN_PASSWORD; echo
export BOOTSTRAP_ADMIN_PASSWORD
./scripts/with-env.sh mvn spring-boot:run
```

**Windows PowerShell :**

```powershell
$env:SPRING_PROFILES_ACTIVE = "tp,bootstrap"
$env:BOOTSTRAP_ADMIN_NAME = "Admin TP"
$env:BOOTSTRAP_ADMIN_EMAIL = "admin.tp@example.com"
$secure = Read-Host "Mot de passe du premier ADMIN" -AsSecureString
$env:BOOTSTRAP_ADMIN_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringAuto([Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure))
.\scripts\with-env.ps1 mvn spring-boot:run
```

Comportement :

| Situation | Résultat |
|---|---|
| Aucun ADMIN, email libre | Compte ADMIN créé avec les **mêmes validations** et le **même hachage BCrypt** que les autres créations. Journal : `Bootstrap : premier ADMIN créé (id=..., email=...)` |
| Un ADMIN existe déjà | **Aucun compte n'est créé ni modifié** |
| Aucun ADMIN mais email déjà pris | **Arrêt** avec un message explicite ; le compte existant n'est ni promu ni modifié |
| Variable manquante ou valeur invalide | Arrêt avec la liste des variables ou des règles non respectées (jamais la valeur) |

**Après réussite** : arrêtez l'application (`Ctrl+C`), retirez le profil `bootstrap` et les variables, puis redémarrez avec `tp` seul.

```bash
unset BOOTSTRAP_ADMIN_NAME BOOTSTRAP_ADMIN_EMAIL BOOTSTRAP_ADMIN_PASSWORD SPRING_PROFILES_ACTIVE
./scripts/with-env.sh mvn spring-boot:run          # SPRING_PROFILES_ACTIVE=tp vient de .env
```
```powershell
Remove-Item Env:BOOTSTRAP_ADMIN_NAME, Env:BOOTSTRAP_ADMIN_EMAIL, Env:BOOTSTRAP_ADMIN_PASSWORD, Env:SPRING_PROFILES_ACTIVE
.\scripts\with-env.ps1 mvn spring-boot:run
```

**Depuis IntelliJ** : ajoutez **temporairement** la ligne `BOOTSTRAP_ADMIN_PASSWORD=<votre_mot_de_passe>` dans `.env` (fichier ignoré par Git), lancez la configuration « TpRestApi (premier ADMIN - bootstrap) » (profils `tp,bootstrap`, nom et email fictifs déjà renseignés), attendez le message `premier ADMIN créé`, arrêtez l'application puis **supprimez** la ligne `BOOTSTRAP_ADMIN_PASSWORD` de `.env`. Ne mettez jamais ce mot de passe dans la configuration `.run/` : ce dossier est commité.

Il n'existe **aucun endpoint public d'initialisation** ni **aucun mot de passe par défaut**.

## 6. Créer un USER de test

Par l'URI publique d'inscription (le rôle `USER` est attribué par le serveur). Depuis Swagger UI (section 7) ou en ligne de commande :

```bash
read -rs -p "Mot de passe du USER de test : " USER_PWD; echo
curl -s -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"User Test\",\"email\":\"user.tp@example.com\",\"password\":\"$USER_PWD\"}"
unset USER_PWD
```

Réponse attendue : `201`, en-tête `Location: http://localhost:8080/api/users/{id}`, corps `{"id":..,"name":"User Test","email":"user.tp@example.com","role":"USER"}`.

Contrôle des hachages en base, **sans les afficher** :

```bash
mysql -h 127.0.0.1 -u tp_api -p tp_rest < sql/03-verifier-donnees.sql
# prefixe_bcrypt = $2a$ et longueur_hachage = 60, aucune valeur de hachage affichée
```

## 7. Swagger UI et parcours de démonstration

- **URL** : <http://localhost:8080/swagger-ui/index.html> (ou <http://localhost:8080/swagger-ui.html>, qui redirige)
- Document OpenAPI : <http://localhost:8080/v3/api-docs> (JSON) et `/v3/api-docs.yaml`
- Accessibles **sans token** dans le profil `tp` ; les routes métier gardent leurs règles d'accès.
- Schéma de sécurité `bearerAuth` : type HTTP, scheme `bearer`, bearerFormat `JWT`. Il est associé aux opérations « Produits » et « Utilisateurs » (cadenas). L'inscription et la connexion sont **explicitement publiques**.

**Parcours de démonstration (10 min)** :

1. Ouvrez Swagger UI sans token. `POST /api/auth/register` → `201`, le rôle retourné est **USER**.
2. `POST /api/auth/login` avec ce compte → copiez la valeur `accessToken`.
3. Cliquez sur **Authorize**, collez **le JWT seul** (sans guillemets ni préfixe `Bearer` : Swagger l'ajoute), validez, fermez.
4. `GET /api/products` → `200`. `POST /api/products` → **403**. `GET /api/users` → **403**.
5. **Authorize → Logout**, connectez-vous avec l'ADMIN, collez son token. Produits : créer (`201`), lister/consulter (`200`), modifier (`200`), supprimer (`204`). Utilisateurs : mêmes opérations.
6. **Logout** : `GET /api/products/{id}` → **401**. Avec l'ADMIN : erreur de validation (ex. `"price": 1.230` → `400`) et conflit d'email (création avec un email existant → `409`).

Dans la commande `curl` générée par Swagger (ou l'onglet Réseau du navigateur), vérifiez qu'il y a **un seul** en-tête `Authorization: Bearer <token>` avec **un seul** préfixe `Bearer`. Masquez tokens et mots de passe dans les captures ; ne remettez pas d'export réseau brut (`.har`).

## 8. Routes de l'API

| Méthode | Chemin | Fonction | Accès | Succès |
|---|---|---|---|---|
| POST | `/api/auth/register` | Inscrire un compte USER | Public | 201 + `Location` |
| POST | `/api/auth/login` | Authentifier et émettre un JWT | Public | 200 |
| GET | `/api/products` | Lister les produits | USER ou ADMIN | 200 |
| GET | `/api/products/{id}` | Consulter un produit | USER ou ADMIN | 200 |
| POST | `/api/products` | Créer un produit | ADMIN | 201 + `Location` |
| PUT | `/api/products/{id}` | Modifier un produit | ADMIN | 200 |
| DELETE | `/api/products/{id}` | Supprimer un produit | ADMIN | 204 (sans corps) |
| GET | `/api/users` | Lister les utilisateurs | ADMIN | 200 |
| GET | `/api/users/{id}` | Consulter un utilisateur | ADMIN | 200 |
| POST | `/api/users` | Créer un utilisateur et son rôle | ADMIN | 201 + `Location` |
| PUT | `/api/users/{id}` | Modifier un utilisateur | ADMIN | 200 |
| DELETE | `/api/users/{id}` | Supprimer un utilisateur | ADMIN | 204 (sans corps) |

Il n'y a pas de route « mon compte » : un USER qui appelle `/api/users/{son id}` reçoit **403**.

## 9. Formats et règles de validation

| Requête / réponse | Champs |
|---|---|
| Réponse utilisateur | `{id, name, email, role}` (jamais `password` ni hachage) |
| Réponse produit | `{id, name, description, price}` |
| Inscription | `{name, email, password}` ; un champ `role` → **400**, aucune création |
| Création par ADMIN | `{name, email, password, role}` |
| Modification utilisateur | `{name, email, role}` + `password` facultatif |
| Connexion | `{email, password}` → `{accessToken, tokenType: "Bearer", expiresIn}` |
| Produit (POST et PUT) | `{name, price}` + `description` facultative |

| Champ | Règle |
|---|---|
| `name` | obligatoire ; espaces aux extrémités retirés **avant** le contrôle ; 2 à 100 caractères ; valeur nettoyée stockée |
| `email` | obligatoire ; `strip()` puis minuscules avec `Locale.ROOT` (indépendant de la langue du système) **avant** validation et stockage ; format valide (partie locale ≤ 64, labels de domaine ≤ 63) ; 254 caractères au plus ; unique |
| `password` | obligatoire à la création ; 8 à 72 caractères Unicode, contrôlés séparément ; **jamais modifié** (espaces conservés) ; haché avec BCrypt. Limite technique : BCrypt n'utilise que 72 **octets**, un mot de passe de 72 caractères très accentués est donc refusé avec un message explicite |
| `role` | `USER` ou `ADMIN` ; stocké par son libellé (`EnumType.STRING`) ; valeur inconnue → 400 |
| `description` | facultative ; 1000 caractères au plus ; jamais tronquée |
| `price` | obligatoire ; `BigDecimal` ; strictement positif ; 2 décimales au plus, **sans arrondi** (`1.230` est refusé) ; stocké en `numeric(12,2)` |

PUT utilisateur : `password` **omis** → hachage conservé ; `password` **présent** → doit être non null et valide (sinon 400, rien n'est modifié). Un compte peut garder son propre email ; l'email d'un autre compte → 409.

Un PUT ne crée jamais de ressource absente (404). Toute requête refusée laisse la base inchangée.

## 10. Format des erreurs

```json
{"status":400,"message":"Données invalides","errors":{"price":"Le prix doit être strictement positif"},"timestamp":"2026-12-01T10:15:30Z","path":"/api/products"}
```

| Statut | Situation |
|---|---|
| 400 | Donnée invalide, rôle inconnu, champ non autorisé, identifiant mal formé (`/api/products/abc`), corps JSON illisible |
| 401 | Connexion incorrecte (message générique identique pour email inconnu et mauvais mot de passe) ; token absent, invalide, expiré ou compte supprimé |
| 403 | Compte authentifié sans le rôle requis |
| 404 | Produit ou utilisateur inexistant, pour un appelant autorisé |
| 409 | Email normalisé déjà utilisé (inscription, création, modification) |

Les erreurs de Spring Security (401/403) utilisent le même format (`JsonAuthenticationEntryPoint`, `JsonAccessDeniedHandler`) : jamais de page HTML ni d'erreur 500 pour un token invalide. Aucune réponse ne contient de mot de passe, de token, de hachage, de détail SQL ou de trace technique. Le conflit d'email est identifié précisément par le nom de la contrainte `uk_users_email` : les autres erreurs de base ne deviennent pas des 409.

## 11. Choix de sécurité

- **JWT HS256** signé avec `JWT_SECRET_BASE64` (au moins 32 octets aléatoires, vérifiés après décodage au démarrage). Contenu : `sub` = identifiant de l'utilisateur, `iat`, `exp`. Aucun mot de passe ni hachage.
- **Durée** : `JWT_TTL_SECONDS`, 900 s (15 min) dans le profil `tp`. Clé et durée sont externalisées.
- **Vérification** de chaque token : signature, algorithme attendu (**HS256 uniquement**), expiration. Tokens non signés (`alg: none`), modifiés, mal formés ou expirés → 401.
- **Stateless** : pas de session serveur (`SessionCreationPolicy.STATELESS`), pas de formulaire de connexion, pas de HTTP Basic, aucun cookie.
- **CSRF désactivé** : l'attaque CSRF repose sur l'envoi automatique d'un cookie par le navigateur. Ici le token passe **uniquement** dans l'en-tête `Authorization`, qu'un site tiers ne peut pas ajouter à une requête ; il n'y a aucun cookie d'authentification à détourner.
- **Rôle relu en base à chaque requête** : le filtre JWT charge le compte du `sub`. Un compte supprimé → 401 ; un compte rétrogradé perd ses droits ADMIN **dès la requête suivante**. Correspondance des rôles : `USER` → `ROLE_USER`, `ADMIN` → `ROLE_ADMIN` (`hasRole("ADMIN")`).
- **BCrypt** pour tous les mots de passe ; une valeur déjà hachée n'est jamais rehachée.
- **Connexion** : email normalisé ; mot de passe comparé tel quel ; même message 401 pour email inconnu ou mauvais mot de passe (temps de réponse comparable grâce à un hachage factice).
- **Journaux** : aucun token, mot de passe ni hachage n'est journalisé (`toString()` masqués, SQL non affiché).
- **Limites retenues pour le TP** : pas de renouvellement (*refresh token*) ni de révocation après changement de mot de passe. Un token déjà émis reste valide jusqu'à son expiration (15 min au plus), **à condition** que le compte existe encore ; ses droits sont ceux présents en base au moment de chaque requête.

## 12. MySQL : `ddl-auto=update` et compléments SQL

- Profil `tp` uniquement : `spring.jpa.hibernate.ddl-auto=update`. Ailleurs : `none`.
- **Pourquoi `update` conserve les données** : au démarrage, Hibernate compare le schéma aux entités et ajoute seulement ce qui manque (tables, colonnes). Il ne supprime ni ne vide rien. À l'inverse, `create` supprime et recrée les tables à chaque démarrage, et `create-drop` les supprime en plus à l'arrêt : les données seraient perdues.
- **Limites** : `update` ne remplace pas des migrations (Flyway/Liquibase) ; il ne modifie pas les colonnes existantes et n'ajoute ou ne corrige pas toujours les contraintes d'une table existante. Le script `sql/02-complements-schema.sql` garantit de façon reproductible : unicité `uk_users_email`, rôle `USER`/`ADMIN`, longueur des noms, prix strictement positif (contraintes CHECK : MySQL 8.0.16+ / MariaDB 10.2+).
- **Vérification de la persistance** : créez un produit, arrêtez l'application, redémarrez-la, puis `GET /api/products` : le produit est toujours là.
- **Vérification de l'étape II.5** (création d'une table depuis une entité) : le démarrage en profil `tp` crée `users` et `products`, visibles avec `mysql -h 127.0.0.1 -u tp_api -p tp_rest -e "SHOW TABLES;"`. Le rôle est stocké par son libellé (colonne `enum('ADMIN','USER')` générée par Hibernate pour MySQL), jamais par son rang.

## 13. Tests

| Suite | Type | Contenu |
|---|---|---|
| `unit/InputRulesTest` | unitaire | règles de validation et normalisation, limites |
| `unit/JwtServiceTest` | unitaire | signature, token modifié, non signé, mal formé, autre algorithme, expiration (horloge contrôlée), taille de clé |
| `integration/AuthIntegrationTest` | intégration | inscription USER, rôle interdit, 409, connexion réussie/refusée, mot de passe non modifié, changement de mot de passe (nouveau accepté, ancien refusé) |
| `integration/SecurityIntegrationTest` | intégration | tokens absents/altérés/non signés/expirés, USER vs ADMIN, compte supprimé, changement de rôle avec un token déjà émis, absence de session, documentation publique, `bearerAuth` dans OpenAPI |
| `integration/ProductIntegrationTest` | intégration | CRUD ADMIN, USER en lecture et 403 en écriture sans changement, 404, 400 sur id mal formé, prix exact |
| `integration/UserIntegrationTest` | intégration | CRUD ADMIN, hachage conservé si password omis, password null/invalide, rôle inconnu, 409 après normalisation, conservation de son propre email |
| `integration/ValidationIntegrationTest` | intégration | tableau X.3 complet sur POST et PUT, base vérifiée inchangée à chaque refus |
| `integration/DatabaseConstraintIntegrationTest` | intégration MySQL | doublon d'email refusé par MySQL **en contournant le service**, mapping, persistance exacte |
| `integration/ErrorFormatIntegrationTest` | intégration | un cas par statut 400/401/403/404/409, format commun, aucune donnée sensible |

Les tests d'intégration utilisent la **configuration de sécurité réelle** et la base MySQL **séparée** `tp_rest_test` (profil `test`, schéma recréé à chaque exécution). Ils vérifient que le nom de la base se termine par `_test` avant toute écriture. Une clé JWT aléatoire est générée pour la durée des tests.

```bash
# Tests unitaires seuls (sans base de données)
mvn test -DexcludedGroups=integration

# Tous les tests (base tp_rest_test créée à l'étape 4.2)
./scripts/with-env.sh mvn test             # macOS / Linux
.\scripts\with-env.ps1 mvn test            # Windows
```

## 14. Vérification finale

Sur une machine propre : étapes 4 à 6, `mvn test`, parcours Swagger (section 7), puis redémarrage de l'application et contrôle que les données sont conservées. Rejouer le bootstrap alors qu'un ADMIN existe : le journal indique qu'**aucun compte n'a été modifié**.

## 15. Dépannage

| Symptôme | Cause probable |
|---|---|
| `Démarrage refusé : variable(s) d'environnement manquante(s)` | Lancement sans `scripts/with-env.*` ou `.env` incomplet |
| `JWT_SECRET_BASE64 doit contenir au moins 32 octets` | Clé tapée à la main : régénérez-la (section 4.3) |
| `Access denied for user 'tp_api'` | `DB_PASSWORD` différent du mot de passe choisi pour `tp_api` (relancez `sql/01` avec le bon `@tp_password`) |
| `Communications link failure` | MySQL n'est pas démarré (XAMPP / Laragon / WampServer) ou n'écoute pas sur le port 3306 |
| `Public Key Retrieval is not allowed` | Gardez `allowPublicKeyRetrieval=true&useSSL=false` dans `DB_URL` |
| Swagger affiche 401 partout après connexion | Token collé avec `Bearer ` ou des guillemets : collez la valeur seule |
| Les tests refusent de démarrer (« base dédiée ») | `TEST_DB_URL` pointe vers une base dont le nom ne finit pas par `_test` |
| `mvn` utilise Java 17 | Corrigez `JAVA_HOME` (section 2) |

---

**Remise** : dépôt GitHub du projet (accès donné à `ssidibe@ept.edu.sn` : *Settings → Collaborators → Add people*), ce README et le compte rendu (secrets masqués).
