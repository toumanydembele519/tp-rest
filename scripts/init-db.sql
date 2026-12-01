-- Creation de la base et du role de connexion du TP.
-- A executer avec un compte d'administration PostgreSQL, par exemple :
--   sudo -u postgres psql -v app_password="'<mot_de_passe_local_a_definir>'" -f scripts/init-db.sql
-- (les apostrophes simples a l'interieur des doubles sont necessaires)

-- Role de connexion : ni superutilisateur, ni creation de bases, ni creation de roles.
CREATE ROLE tp_api LOGIN PASSWORD :app_password NOSUPERUSER NOCREATEDB NOCREATEROLE NOINHERIT;

-- Base de demonstration et base SEPAREE pour les tests d'integration, toutes deux possedees par tp_api.
CREATE DATABASE tp_rest OWNER tp_api;
CREATE DATABASE tp_rest_test OWNER tp_api;

-- Droits sur le schema public : seul tp_api peut y creer des objets.
\connect tp_rest
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO tp_api;

\connect tp_rest_test
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE, CREATE ON SCHEMA public TO tp_api;
