package com.alimehdi.auradb.repository;

import com.alimehdi.auradb.model.document.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

/**
 * Repository interface for Query document operations.
 */
@Repository
public interface QueryRepository extends MongoRepository<Query, String> {

    /**
     * Find queries by aura ID with pagination.
     *
     * @param auraId The ID of the aura
     * @param pageable Pagination parameters
     * @return Page of queries
     */
    Page<Query> findByAuraIdOrderByCreatedAtDesc(String auraId, Pageable pageable);
}
