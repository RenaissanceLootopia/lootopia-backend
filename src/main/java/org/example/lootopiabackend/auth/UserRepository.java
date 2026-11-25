package org.example.lootopiabackend.auth;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** L'e-mail est stocké en minuscules : l'appelant doit passer une valeur déjà normalisée. */
    boolean existsByEmail(String email);

    /** L'e-mail est stocké en minuscules : l'appelant doit passer une valeur déjà normalisée. */
    Optional<User> findByEmail(String email);

    // Écrit avec lower() pour utiliser l'index unique ux_users_pseudo.
    @Query("select count(u) > 0 from User u where lower(u.pseudo) = lower(:pseudo)")
    boolean existsByPseudoIgnoreCase(@Param("pseudo") String pseudo);
}
