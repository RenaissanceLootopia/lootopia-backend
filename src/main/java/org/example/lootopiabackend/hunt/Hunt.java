package org.example.lootopiabackend.hunt;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "hunt")
public class Hunt {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    // Simple identifiant : lire une chasse ne charge jamais le compte de son propriétaire.
    @Column(name = "owner_id", updatable = false)
    private UUID ownerId;

    @Column(nullable = false)
    private String title;

    private String description;

    private String location;

    @Column(name = "badge_label", nullable = false)
    private String badgeLabel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private HuntStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    protected Hunt() {
    }

    /** RG-05 : une chasse naît toujours en brouillon. */
    Hunt(UUID ownerId, String title, String description, String location, String badgeLabel, Instant now) {
        this.ownerId = ownerId;
        this.status = HuntStatus.BROUILLON;
        this.createdAt = now;
        update(title, description, location, badgeLabel, now);
    }

    void update(String title, String description, String location, String badgeLabel, Instant now) {
        this.title = title;
        this.description = description;
        this.location = location;
        this.badgeLabel = badgeLabel;
        this.updatedAt = now;
    }

    /** Une modification des étapes compte comme une modification de la chasse (tri de la liste, EF-010). */
    void touch(Instant now) {
        this.updatedAt = now;
    }

    /** UC-05 : la chasse passe en publiée. Les contrôles (statut, RG-05) sont faits par le service. */
    void publish(Instant now) {
        this.status = HuntStatus.PUBLIEE;
        this.publishedAt = now;
        this.updatedAt = now;
    }

    boolean isOwnedBy(UUID userId) {
        return ownerId != null && ownerId.equals(userId);
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getLocation() {
        return location;
    }

    public String getBadgeLabel() {
        return badgeLabel;
    }

    public HuntStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }
}
