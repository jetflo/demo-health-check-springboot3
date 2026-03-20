package com.demo.healthcheck.domain;

import jakarta.persistence.*;

/**
 * Entité mappée sur la table {@code app_metadata} créée par {@code docker/postgres/init.sql}.
 *
 * <p>Cette table est minimaliste : elle sert uniquement à valider que JPA peut se connecter
 * à PostgreSQL et que le schéma correspond ({@code ddl-auto: validate}).</p>
 */
@Entity
@Table(name = "app_metadata")
public class AppMetadata {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String key;

    @Column(length = 255)
    private String value;

    public Long getId()      { return id; }
    public String getKey()   { return key; }
    public String getValue() { return value; }
}
