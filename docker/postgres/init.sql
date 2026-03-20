-- Script d'initialisation PostgreSQL
-- Exécuté automatiquement au premier démarrage du conteneur

-- La base healthcheck_db et l'utilisateur demo sont créés
-- via les variables d'environnement POSTGRES_DB / POSTGRES_USER / POSTGRES_PASSWORD

-- Table minimaliste pour valider la connexion JPA
CREATE TABLE IF NOT EXISTS app_metadata (
    id    BIGSERIAL PRIMARY KEY,
    key   VARCHAR(100) NOT NULL UNIQUE,
    value VARCHAR(255)
);

INSERT INTO app_metadata (key, value)
VALUES ('version', '0.0.1-SNAPSHOT')
ON CONFLICT (key) DO NOTHING;
