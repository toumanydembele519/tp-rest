# Compte rendu – TP API REST sécurisée avec Spring Boot

> Tous les secrets (mots de passe, clé JWT, tokens) sont masqués dans ce document.

## 1. Objectif

Concevoir une API REST JSON de gestion des produits et des utilisateurs, avec Spring Boot et PostgreSQL,
une authentification par email / mot de passe délivrant un JWT, et des droits différents selon le rôle
(`USER`, `ADMIN`). Présentation via Swagger UI.

## 2. Ce qui a été réalisé, étape par étape

| Étape | Réalisation |
|---|---|
| 1. Projet | Projet Maven Spring Boot 4.2.0, Java 21 : Web MVC, Security, Data JPA, Validation, PostgreSQL, JJWT 0.13.0, springdoc 3.2.1. Wrapper Maven 3.9.11. Profil `tp`. |
| 2. PostgreSQL | Rôle `tp_api` (non superutilisateur, sans CREATEDB / CREATEROLE), propriétaire des bases `tp_rest` et `tp_rest_test`. Script `scripts/init-db.sql`. Connexion par `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` sans valeur par défaut. `ddl-auto=update` uniquement dans le profil `tp`. |
| 3. Organisation | Packages `controller`, `service`, `repository`, `entity`, `dto`, `security`, `exception`, `validation`, `config`. Les entités JPA ne sont jamais exposées : DTO en entrée et en sortie. Identifiants générés par la base (`IDENTITY`), un `id` envoyé par le client est refusé. |
| 4. Données | Entités `User` (email unique `uk_users_email`, rôle stocké en texte, hachage BCrypt) et `Product` (`price numeric(12,2)`). Normalisation (trim, email en minuscules avec `Locale.ROOT`) dans les DTO **avant** la Bean Validation. Contraintes personnalisées `@ValidPassword` (8–72 caractères Unicode) et `@MaxScale(2)` (refus de `1.230` sans arrondi). |
| 5. Utilisateurs | Inscription publique (rôle USER forcé, `role` dans le corps → 400), CRUD ADMIN. Email : contrôle dans le service (message lisible) + contrainte PostgreSQL (écritures concurrentes) ; seule la violation de `uk_users_email` devient 409. Password omis sur PUT → hachage conservé ; `null` ou invalide → 400. Profil `bootstrap` pour le premier ADMIN. |
| 6. JWT / Security | JWT HS256 (`sub` = id, `iat`, `exp`), clé Base64 ≥ 32 octets vérifiée au démarrage, durée 900 s. Filtre vérifiant signature, algorithme et expiration, puis rechargement du compte en base à chaque requête. Stateless, sans formulaire, sans HTTP Basic, CSRF désactivé (justifié dans le README). |
| 7. Produits | CRUD complet : lecture USER/ADMIN, écriture ADMIN. 201 + `Location`, 204 sans corps, 404, 400 pour identifiant non convertible. |
| 8. Erreurs | `GlobalExceptionHandler` + `RestAuthenticationEntryPoint` + `RestAccessDeniedHandler` : même format JSON `{status, message, errors, path, timestamp}` pour les contrôleurs et Spring Security. Aucun détail SQL, trace, mot de passe, token ou hachage. |
| 9. Swagger | Titre, description, version ; schéma `bearerAuth` (HTTP, bearer, JWT) sur les opérations protégées ; inscription/connexion explicitement publiques. Exemples fictifs ; mots de passe uniquement dans les modèles d'entrée. Ressources de documentation autorisées sans token. |
| 10. Tests | 118 tests unitaires et d'intégration, tous au vert, dont une suite directement sur PostgreSQL (`tp_rest_test`). |

## 3. Problèmes rencontrés et corrections

Les tests ont révélé trois écarts, corrigés avant la remise :

1. **Rôle envoyé comme nombre** : par défaut, Jackson acceptait `"role": 1` et le convertissait en `ADMIN`
   (rang de l'énumération). C'est une faille d'élévation de privilèges. Correction : `EnumFeature.FAIL_ON_NUMBERS_FOR_ENUMS`
   (classe `JacksonConfig`) → 400.
2. **`"password": null` sur PUT** : il faut distinguer « champ absent » (hachage conservé) de « champ fourni à null » (400).
   Un `record` ne permet pas cette distinction ; `UserUpdateRequest` est devenu une classe dont le setter mémorise
   la présence du champ, avec une contrainte de classe dédiée.
3. **Limite de BCrypt** : BCrypt ne prend en compte que 72 octets. Un mot de passe de 72 caractères accentués
   (144 octets) aurait été refusé avec une erreur 500 par Spring Security. Il est désormais refusé en 400 avec un message clair.

## 4. Tests effectués

### 4.1 Tests automatisés (`./mvnw test`)

```
Tests run: 4,  Failures: 0 -- AdminBootstrapTest
Tests run: 7,  Failures: 0 -- AuthIntegrationTest
Tests run: 5,  Failures: 0 -- PostgresPersistenceTest
Tests run: 8,  Failures: 0 -- ProductIntegrationTest
Tests run: 14, Failures: 0 -- SecurityIntegrationTest
Tests run: 8,  Failures: 0 -- UserIntegrationTest
Tests run: 64, Failures: 0 -- ValidationIntegrationTest
Tests run: 4,  Failures: 0 -- JwtServiceTest
Tests run: 4,  Failures: 0 -- ValidatorsTest
Total : 118 tests, 0 échec, 0 erreur
```

Cas de validation couverts sur POST **et** PUT (avec vérification que la base n'a pas changé après chaque refus) :

| Champ | Valides / limites | Invalides (400) |
|---|---|---|
| Noms | 2 et 100 caractères, `"  Clavier  "` stocké `"Clavier"`, 100 caractères entourés d'espaces | absent, null, vide, espaces, 1 ou 101 caractères après trim |
| Email | normalisation espaces/majuscules, email de 254 caractères (partie locale 64, labels ≤ 63) | absent, null, vide, sans `@`, double `@`, espace interne, 255 caractères |
| Mot de passe | 8 et 72 caractères, espaces et Unicode conservés | absent à la création, null si fourni, 7 et 73 caractères |
| Rôle | USER et ADMIN en création/modification administratives | hors énumération, minuscules, vide, numérique, absent ; présent à l'inscription |
| Description | absente, null, vide, 1000 caractères | 1001 caractères (pas de troncature) |
| Prix | 0.01, 1, 12.34 | absent, null, 0, 0.00, négatif, 1.234, 1.230, texte |

Autres scénarios : CRUD produits et utilisateurs, inscription avec rôle USER, connexion réussie / refusée
(même message), tokens absents, mal formés, altérés, non signés, signés avec une autre clé, HS512, expirés
(horloge contrôlée), comparaison USER/ADMIN sur les mêmes routes, suppression de compte avec token déjà émis (401),
changement de rôle avec token déjà émis, changement de mot de passe (nouveau accepté, ancien refusé),
409 à la création et à la modification après normalisation, conservation de son propre email, 404, JSON mal formé,
doublon d'email inséré directement par le repository (refus de PostgreSQL), documentation publique, absence de session et de cookie.

### 4.2 Vérifications manuelles

- **Démarrage sans `JWT_SECRET_BASE64`** : l'application refuse de démarrer. Clé de 16 octets : refus avec
  « JWT_SECRET_BASE64 doit contenir au moins 32 octets apres decodage ».
- **Bootstrap** : premier démarrage `tp,bootstrap` → ADMIN créé (nom et email normalisés). Second démarrage
  `tp,bootstrap` avec un ADMIN existant → « aucun compte n'a été modifié » (empreinte MD5 de la table `users` identique avant/après).
- **Persistance** : après arrêt puis redémarrage avec `tp` seul, les comptes et produits sont toujours présents.
- **Schéma** inspecté avec `\d users` : `uk_users_email` UNIQUE, `CHECK` sur le rôle, `password_hash varchar(60)`.
- **Journaux** : aucune occurrence du mot de passe ni de `$2a$` dans les logs.
- **Swagger UI** : `/swagger-ui.html` → redirection 302 vers `/swagger-ui/index.html` (200) ; `bearerAuth` présent ;
  `register` et `login` avec `security: []`, toutes les autres opérations avec `bearerAuth`.

Extrait d'appels réalisés (tokens masqués) :

```
POST /api/auth/register  {"name":"  Awa Diop ","email":" AWA@Example.com ",...}
  -> 201 {"id":2,"name":"Awa Diop","email":"awa@example.com","role":"USER"}  Location: /api/users/2
POST /api/auth/register  {...,"role":"ADMIN"}
  -> 400 {"status":400,"message":"Données invalides","errors":{"role":"Champ non autorisé"}}
POST /api/auth/login     (mauvais mot de passe / email inconnu)
  -> 401 {"status":401,"message":"Email ou mot de passe incorrect"}   (identiques)
POST /api/auth/login     -> 200 {"accessToken":"<masqué>","tokenType":"Bearer","expiresIn":900}
GET  /api/products       (sans token)   -> 401 {"status":401,"message":"Authentification requise"}
GET  /api/products       (token USER)   -> 200 []
POST /api/products       (token USER)   -> 403 {"status":403,"message":"Accès refusé : rôle insuffisant"}
GET  /api/users          (token USER)   -> 403
POST /api/products       (token ADMIN) {"name":"  Clavier  ","price":12.34} -> 201 {"id":1,"name":"Clavier","description":null,"price":12.34}
POST /api/products       {"name":"   ","price":1.230}
  -> 400 {"errors":{"name":"Le nom est obligatoire","price":"Le prix doit avoir au plus deux chiffres après la virgule"}}
GET  /api/products/abc   -> 400 {"errors":{"id":"Valeur mal formée"}}
GET  /api/products/999   -> 404 {"message":"Produit introuvable (id=999)"}
PUT  /api/users/2        {"email":"ADMIN@example.com",...} -> 409 {"message":"Cet email est déjà utilisé"}
DELETE /api/products/1   -> 204 ; à nouveau -> 404
```

Capture de Swagger UI : [`swagger-ui.png`](swagger-ui.png).

## 5. Limites et choix assumés

- Pas de refresh token ni de révocation : un token reste valide jusqu'à son expiration (15 min) après un changement
  de mot de passe ; l'existence du compte et son rôle actuel sont toutefois contrôlés à chaque requête.
- `ddl-auto=update` est réservé au profil `tp` ; il ne remplace pas des migrations.
- Pagination non implémentée (facultative).
- Un ADMIN peut supprimer ou rétrograder n'importe quel compte, y compris le sien : ce n'est pas interdit par le sujet.
