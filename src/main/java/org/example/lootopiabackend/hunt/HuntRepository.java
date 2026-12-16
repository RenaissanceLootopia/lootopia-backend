package org.example.lootopiabackend.hunt;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface HuntRepository extends JpaRepository<Hunt, UUID> {
}
