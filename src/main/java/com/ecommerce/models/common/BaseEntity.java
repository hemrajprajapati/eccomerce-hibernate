package com.ecommerce.models.common;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;

/**
 * Gives every table created_at and updated_at, filled in automatically when a row is saved.
 * HQL "UPDATE ..." queries bypass this: they must set updatedAt themselves.
 */
@MappedSuperclass
public abstract class BaseEntity {

    // The database default lets Hibernate add the columns to tables that already have rows.
    @Column(name = "created_at", nullable = false, updatable = false)
    @ColumnDefault("CURRENT_TIMESTAMP")
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    @ColumnDefault("CURRENT_TIMESTAMP")
    private LocalDateTime updatedAt;

    @PrePersist
    void stampCreated() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void stampUpdated() {
        updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
