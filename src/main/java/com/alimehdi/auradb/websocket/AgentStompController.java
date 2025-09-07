package com.alimehdi.auradb.websocket;

import com.alimehdi.auradb.model.document.Agent;
import com.alimehdi.auradb.repository.AgentRepository;
import com.alimehdi.auradb.service.AgentLifecycleService;
import com.alimehdi.auradb.service.QueryOrchestrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;

import java.time.Instant;
import java.util.Map;

/**
 * STOMP controller for handling WebSocket messages from desktop agents.
 * Manages agent authentication, heartbeats, and query result processing.
 */
@Slf4j
@Controller
@RequiredArgsConstructor
public class AgentStompController {
    
    private final AgentRepository agentRepository;
    private final AgentLifecycleService agentLifecycleService;
    private final QueryOrchestrationService queryOrchestrationService;
    private final PasswordEncoder passwordEncoder;
    
    /**
     * Handle agent authentication messages.
     * Validates the agent key and associates the WebSocket session with the agent.
     *
     * @param payload Message payload containing agent key
     * @param sessionId WebSocket session ID
     */
    @MessageMapping("/agent.authenticate")
    public void authenticateAgent(@Payload Map<String, Object> payload, 
                                  @Header("simpSessionId") String sessionId) {
        try {
            String agentKey = (String) payload.get("agentKey");
            
            if (agentKey == null || agentKey.trim().isEmpty()) {
                log.warn("Authentication failed: missing agent key for session {}", sessionId);
                return;
            }
            
            // Find agent by validating the key against all stored hashes
            Agent agent = findAgentByKey(agentKey);
            
            if (agent != null) {
                agentLifecycleService.setAgentOnline(agent.getId(), sessionId);
                log.info("Agent {} authenticated successfully with session {}", agent.getId(), sessionId);
            } else {
                log.warn("Authentication failed: invalid agent key for session {}", sessionId);
            }
            
        } catch (Exception e) {
            log.error("Error during agent authentication for session {}", sessionId, e);
        }
    }
    
    /**
     * Handle agent heartbeat messages to keep the agent status as online.
     *
     * @param payload Message payload (can be empty)
     * @param sessionId WebSocket session ID
     */
    @MessageMapping("/agent.heartbeat")
    public void handleHeartbeat(@Payload Map<String, Object> payload, 
                                @Header("simpSessionId") String sessionId) {
        try {
            String agentId = agentLifecycleService.getAgentIdBySession(sessionId);
            
            if (agentId != null) {
                Agent agent = agentRepository.findById(agentId).orElse(null);
                if (agent != null) {
                    agent.setLastSeen(Instant.now());
                    agentRepository.save(agent);
                    log.debug("Heartbeat received from agent {} (session {})", agentId, sessionId);
                }
            } else {
                log.warn("Heartbeat received from unauthenticated session {}", sessionId);
            }
            
        } catch (Exception e) {
            log.error("Error handling heartbeat for session {}", sessionId, e);
        }
    }
    
    /**
     * Handle query result messages from agents.
     * Processes the result and completes the corresponding query future.
     *
     * @param payload Message payload containing query result and correlation ID
     * @param sessionId WebSocket session ID
     */
    @MessageMapping("/agent.queryResult")
    public void handleQueryResult(@Payload Map<String, Object> payload, 
                                  @Header("simpSessionId") String sessionId) {
        try {
            String correlationId = (String) payload.get("correlationId");
            String agentId = agentLifecycleService.getAgentIdBySession(sessionId);
            
            if (correlationId == null || agentId == null) {
                log.warn("Invalid query result: missing correlationId or agentId for session {}", sessionId);
                return;
            }
            
            // Extract result data
            @SuppressWarnings("unchecked")
            Map<String, Object> resultData = (Map<String, Object>) payload.get("result");
            
            if (resultData == null) {
                log.warn("Query result missing result data for correlation {} from agent {}", correlationId, agentId);
                resultData = Map.of("data", java.util.List.of(), "success", false, "message", "No result data");
            }
            
            queryOrchestrationService.handleQueryResult(agentId, correlationId, resultData);
            log.info("Processed query result for correlation {} from agent {}", correlationId, agentId);
            
        } catch (Exception e) {
            log.error("Error handling query result for session {}", sessionId, e);
        }
    }
    
    /**
     * Find an agent by validating the provided key against stored hashes.
     *
     * @param agentKey The agent key to validate
     * @return The matching Agent, or null if not found
     */
    private Agent findAgentByKey(String agentKey) {
        // Note: This is not the most efficient approach for large numbers of agents
        // In production, consider using a more efficient lookup mechanism
        return agentRepository.findAll().stream()
                .filter(agent -> passwordEncoder.matches(agentKey, agent.getAgentKeyHash()))
                .findFirst()
                .orElse(null);
    }
}
