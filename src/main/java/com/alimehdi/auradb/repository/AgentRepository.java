package com.alimehdi.auradb.repository;

import com.alimehdi.auradb.model.document.Agent;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository interface for Agent document operations.
 */
@Repository
public interface AgentRepository extends MongoRepository<Agent, String> {
    
    /**
     * Find all agents belonging to a specific aura.
     *
     * @param auraId the aura ID to search for
     * @return List of agents in the aura
     */
    List<Agent> findByAuraId(String auraId);
    
    /**
     * Find all online agents belonging to a specific aura.
     *
     * @param auraId the aura ID to search for
     * @param status the agent status to filter by
     * @return List of online agents in the aura
     */
    List<Agent> findByAuraIdAndStatus(String auraId, Agent.AgentStatus status);
    
    /**
     * Find an agent by its hashed key.
     *
     * @param agentKeyHash the hashed agent key
     * @return Optional containing the agent if found
     */
    Optional<Agent> findByAgentKeyHash(String agentKeyHash);
}
