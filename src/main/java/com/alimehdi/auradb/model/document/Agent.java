package com.alimehdi.auradb.model.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Agent document representing a desktop agent in the AuraDB system.
 * Stores agent metadata and connection status.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "agents")
public class Agent {
    
    @Id
    private String id;
    
    private String auraId;
    
    private String ownerUserId;
    
    private String name;
    
    private String agentKeyHash;
    
    private AgentStatus status;
    
    private Instant lastSeen;
    
    /**
     * Enum representing the possible states of an agent.
     */
    public enum AgentStatus {
        ONLINE, OFFLINE
    }
}
