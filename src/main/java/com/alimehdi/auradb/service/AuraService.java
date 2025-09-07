package com.alimehdi.auradb.service;

import com.alimehdi.auradb.model.document.Agent;
import com.alimehdi.auradb.model.document.Aura;
import com.alimehdi.auradb.model.document.Query;
import com.alimehdi.auradb.model.document.User;
import com.alimehdi.auradb.repository.AgentRepository;
import com.alimehdi.auradb.repository.AuraRepository;
import com.alimehdi.auradb.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Service for managing Aura (workspace) operations including creation, joining, and agent management.
 */
@Service
@RequiredArgsConstructor
public class AuraService {
    
    private final AuraRepository auraRepository;
    private final UserRepository userRepository;
    private final AgentRepository agentRepository;
    private final PasswordEncoder passwordEncoder;
    private final MongoTemplate mongoTemplate;
    
    /**
     * Create a new aura for a user.
     *
     * @param name The name of the aura
     * @param ownerUserId The ID of the user creating the aura
     * @return The created Aura
     */
    public Aura createAura(String name, String ownerUserId) {
        String joinCode = generateUniqueJoinCode();
        
        Aura aura = Aura.builder()
                .name(name)
                .ownerUserId(ownerUserId)
                .joinCode(joinCode)
                .members(new ArrayList<>(List.of(ownerUserId)))
                .agents(new ArrayList<>())
                .build();
        
        aura = auraRepository.save(aura);
        
        // Update user's aura_id
        User user = userRepository.findById(ownerUserId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setAuraId(aura.getId());
        userRepository.save(user);
        
        return aura;
    }
    
    /**
     * Join an existing aura using a join code.
     *
     * @param joinCode The join code of the aura
     * @param userId The ID of the user joining
     * @return The joined Aura
     */
    public Aura joinAura(String joinCode, String userId) {
        Aura aura = auraRepository.findByJoinCode(joinCode)
                .orElseThrow(() -> new RuntimeException("Invalid join code"));
        
        if (!aura.getMembers().contains(userId)) {
            aura.getMembers().add(userId);
            aura = auraRepository.save(aura);
        }
        
        // Update user's aura_id
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setAuraId(aura.getId());
        userRepository.save(user);
        
        return aura;
    }
    
    /**
     * Get an aura by its ID.
     *
     * @param auraId The ID of the aura
     * @return The Aura
     */
    public Aura getAuraById(String auraId) {
        return auraRepository.findById(auraId)
                .orElseThrow(() -> new RuntimeException("Aura not found"));
    }
    
    /**
     * Register a new agent for an aura.
     *
     * @param auraId The ID of the aura
     * @param ownerUserId The ID of the user registering the agent
     * @param agentName The name of the agent
     * @return The generated agent key (one-time secret)
     */
    public String registerAgent(String auraId, String ownerUserId, String agentName) {
        String agentKey = UUID.randomUUID().toString();
        String agentKeyHash = passwordEncoder.encode(agentKey);
        
        Agent agent = Agent.builder()
                .auraId(auraId)
                .ownerUserId(ownerUserId)
                .name(agentName)
                .agentKeyHash(agentKeyHash)
                .status(Agent.AgentStatus.OFFLINE)
                .lastSeen(Instant.now())
                .build();
        
        agent = agentRepository.save(agent);
        
        // Add agent to aura's agent list
        Aura aura = getAuraById(auraId);
        aura.getAgents().add(agent.getId());
        auraRepository.save(aura);
        
        return agentKey;
    }
    
    /**
     * Get all agents belonging to an aura.
     *
     * @param auraId The ID of the aura
     * @return List of agents
     */
    public List<Agent> getAgentsByAuraId(String auraId) {
        return agentRepository.findByAuraId(auraId);
    }
    
    /**
     * Get paginated query history for an aura.
     *
     * @param auraId The ID of the aura
     * @param pageable Pagination parameters
     * @return Page of queries
     */
    public Page<Query> getQueriesByAuraId(String auraId, Pageable pageable) {
        org.springframework.data.mongodb.core.query.Query query = 
                new org.springframework.data.mongodb.core.query.Query(Criteria.where("auraId").is(auraId));
        
        query.with(PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), 
                Sort.by(Sort.Direction.DESC, "createdAt")));
        
        List<Query> queries = mongoTemplate.find(query, Query.class);
        
        return PageableExecutionUtils.getPage(queries, pageable, 
                () -> mongoTemplate.count(query, Query.class));
    }
    
    /**
     * Generate a unique join code for an aura.
     *
     * @return A unique join code
     */
    private String generateUniqueJoinCode() {
        String joinCode;
        do {
            joinCode = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        } while (auraRepository.existsByJoinCode(joinCode));
        
        return joinCode;
    }
}
