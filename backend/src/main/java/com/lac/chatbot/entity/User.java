package com.lac.chatbot.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, unique = true, length = 180)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "preferred_language_code", nullable = false, length = 10)
    private String preferredLanguageCode = "en";

    @Column(name = "secondary_language_code", length = 10)
    private String secondaryLanguageCode;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "context_memory_enabled")
    private Boolean contextMemoryEnabled = true;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private Set<Role> roles = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getPreferredLanguageCode() { return preferredLanguageCode; }
    public void setPreferredLanguageCode(String preferredLanguageCode) { this.preferredLanguageCode = preferredLanguageCode; }
    public String getSecondaryLanguageCode() { return secondaryLanguageCode; }
    public void setSecondaryLanguageCode(String secondaryLanguageCode) { this.secondaryLanguageCode = secondaryLanguageCode; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isContextMemoryEnabledEffective() { return contextMemoryEnabled == null || contextMemoryEnabled; }
    public Boolean getContextMemoryEnabled() { return contextMemoryEnabled; }
    public void setContextMemoryEnabled(Boolean contextMemoryEnabled) { this.contextMemoryEnabled = contextMemoryEnabled; }
    public Set<Role> getRoles() { return roles; }
    public void setRoles(Set<Role> roles) { this.roles = roles; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
