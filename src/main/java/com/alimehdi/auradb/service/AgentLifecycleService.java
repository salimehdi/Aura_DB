package com.alimehdi.auradb.service;

import com.alimehdi.auradb.model.document.Agent;
import com.alimehdi.auradb.repository.AgentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for managing agent lifecycle including online/offline status and WebSocket session mapping.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentLifecycleService {
    
    private final AgentRepository agentRepository;
    private final SimpMessagingTemplate messagingTemplate;
    
    // Map of agent ID to WebSocket session ID
    private final ConcurrentHashMap<String, String> agentSessionMap = new ConcurrentHashMap<>();
    
    /**
     * Set an agent as online and associate it with a WebSocket session.
     *
     * @param agentId The ID of the agent
     * @param sessionId The WebSocket session ID
     */
    public void setAgentOnline(String agentId, String sessionId) {
        Agent agent = agentRepository.findById(agentId)
                .orElseThrow(() -> new RuntimeException("Agent not found"));
        
        agent.setStatus(Agent.AgentStatus.ONLINE);
        agent.setLastSeen(Instant.now());
        agentRepository.save(agent);
        
        agentSessionMap.put(agentId, sessionId);
        
        // Broadcast status update to frontend
        broadcastAgentStatusUpdate(agent);
        
        log.info("Agent {} is now online with session {}", agentId, sessionId);
    }
    
    /**
     * Set an agent as offline and remove its WebSocket session association.
     *
     * @param agentId The ID of the agent
     */
    public void setAgentOffline(String agentId) {
        Agent agent = agentRepository.findById(agentId)
                .orElse(null);
        
        if (agent != null) {
            agent.setStatus(Agent.AgentStatus.OFFLINE);
            agent.setLastSeen(Instant.now());
            agentRepository.save(agent);
            
            agentSessionMap.remove(agentId);
            
            // Broadcast status update to frontend
            broadcastAgentStatusUpdate(agent);
            
            log.info("Agent {} is now offline", agentId);
        }
    }
    
    /**
     * Set an agent as offline by WebSocket session ID.
     *
     * @param sessionId The WebSocket session ID
     */
    public void setAgentOfflineBySession(String sessionId) {
        String agentId = getAgentIdBySession(sessionId);
        if (agentId != null) {
            setAgentOffline(agentId);
        }
    }
    
    /**
     * Get the WebSocket session ID for an agent.
     *
     * @param agentId The ID of the agent
     * @return The WebSocket session ID, or null if not found
     */
    public String getSessionIdByAgent(String agentId) {
        return agentSessionMap.get(agentId);
    }
    
    /**
     * Get the agent ID by WebSocket session ID.
     *
     * @param sessionId The WebSocket session ID
     * @return The agent ID, or null if not found
     */
    public String getAgentIdBySession(String sessionId) {
        return agentSessionMap.entrySet().stream()
                .filter(entry -> entry.getValue().equals(sessionId))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
    }
    
    /**
     * Check if an agent is currently online.
     *
     * @param agentId The ID of the agent
     * @return true if online, false otherwise
     */
    public boolean isAgentOnline(String agentId) {
        return agentSessionMap.containsKey(agentId);
    }
    
    /**
     * Broadcast agent status update to the frontend.
     *
     * @param agent The agent whose status changed
     */
    private void broadcastAgentStatusUpdate(Agent agent) {
        Map<String, Object> statusUpdate = Map.of(
                "type", "AGENT_STATUS_UPDATE",
                "agentId", agent.getId(),
                "agentName", agent.getName(),
                "status", agent.getStatus().toString(),
                "lastSeen", agent.getLastSeen().toString()
        );
        
        messagingTemplate.convertAndSend("/topic/aura/" + agent.getAuraId(), statusUpdate);
    }
}
