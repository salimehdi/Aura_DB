package com.alimehdi.auradb.websocket;

import com.alimehdi.auradb.service.AgentLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * WebSocket event listener for managing agent lifecycle during connection and disconnection events.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketEventListener {
    
    private final AgentLifecycleService agentLifecycleService;
    
    /**
     * Handle WebSocket session connect events.
     *
     * @param event The session connect event
     */
    @EventListener
    public void handleWebSocketConnectListener(SessionConnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        
        log.info("WebSocket connection established: session {}", sessionId);
    }
    
    /**
     * Handle WebSocket session disconnect events.
     * Automatically sets the associated agent as offline.
     *
     * @param event The session disconnect event
     */
    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();
        
        log.info("WebSocket connection closed: session {}", sessionId);
        
        // Set agent offline if this session was associated with an agent
        agentLifecycleService.setAgentOfflineBySession(sessionId);
    }
}
