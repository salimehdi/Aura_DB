package com.alimehdi.auradb.repository;

import com.alimehdi.auradb.model.document.Aura;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository interface for Aura document operations.
 */
@Repository
public interface AuraRepository extends MongoRepository<Aura, String> {
    
    /**
     * Find an aura by join code.
     *
     * @param joinCode the join code to search for
     * @return Optional containing the aura if found
     */
    Optional<Aura> findByJoinCode(String joinCode);
    
    /**
     * Check if an aura exists by join code.
     *
     * @param joinCode the join code to check
     * @return true if aura exists, false otherwise
     */
    boolean existsByJoinCode(String joinCode);
}
