package org.example.lootopiabackend.hunt;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HuntRepository extends JpaRepository<Hunt, UUID> {

    // Servi par l'index ix_hunt_owner (owner_id, updated_at DESC).
    List<Hunt> findByOwnerIdOrderByUpdatedAtDesc(UUID ownerId);
}
