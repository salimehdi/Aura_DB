package com.alimehdi.auradb.service;

import com.alimehdi.auradb.model.document.Agent;
import com.alimehdi.auradb.model.document.Query;
import com.alimehdi.auradb.model.dto.QueryRequest;
import com.alimehdi.auradb.model.dto.QueryResult;
import com.alimehdi.auradb.repository.AgentRepository;
import com.alimehdi.auradb.repository.QueryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Service for orchestrating federated queries across multiple desktop agents.
 * This is the core component that fans out queries and aggregates results.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QueryOrchestrationService {

    private final AgentRepository agentRepository;
    private final QueryRepository queryRepository;
    private final AgentLifecycleService agentLifecycleService;
    private final SimpMessagingTemplate messagingTemplate;

    // Map to store pending query futures by correlation ID
    private final ConcurrentHashMap<String, CompletableFuture<Map<String, Object>>> pendingQueries = new ConcurrentHashMap<>();

    /**
     * Execute a federated query across all online agents in an aura.
     * This method is synchronous for the client and blocks until results are aggregated.
     *
     * @param auraId The ID of the aura
     * @param request The query request
     * @return Aggregated query results
     */
    public QueryResult executeFederatedQuery(String auraId, QueryRequest request) {
        String queryId = UUID.randomUUID().toString();
        long startTime = System.currentTimeMillis();

        log.info("Starting federated query {} for aura {}", queryId, auraId);

        // Find all online agents for the aura
        List<Agent> onlineAgents = agentRepository.findByAuraIdAndStatus(auraId, Agent.AgentStatus.ONLINE);

        Query queryDoc = Query.builder()
                .id(queryId)
                .auraId(auraId)
                .queryCommand(request.getQueryCommand())
                .status(Query.QueryStatus.EXECUTING)
                .participatingAgents(onlineAgents.stream().map(Agent::getId).collect(Collectors.toList()))
                .totalAgents(onlineAgents.size())
                .createdAt(Instant.now())
                .build();
        queryRepository.save(queryDoc);

        if (onlineAgents.isEmpty()) {
            queryDoc.setStatus(Query.QueryStatus.FAILED);
            queryDoc.setCompletedAt(Instant.now());
            queryDoc.setExecutionTimeMs(System.currentTimeMillis() - startTime);
            queryDoc.setAgentsResponded(0);
            queryDoc.setResults(new ArrayList<>());
            queryRepository.save(queryDoc);

            return QueryResult.builder()
                    .queryId(queryId)
                    .success(false)
                    .message("No online agents available")
                    .data(new ArrayList<>())
                    .totalRows(0)
                    .executionTimeMs(System.currentTimeMillis() - startTime)
                    .agentsResponded(0)
                    .totalAgents(0)
                    .build();
        }

        // Create futures for each agent
        List<CompletableFuture<Map<String, Object>>> agentFutures = new ArrayList<>();

        for (Agent agent : onlineAgents) {
            if (agentLifecycleService.isAgentOnline(agent.getId())) {
                CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();
                pendingQueries.put(queryId + "_" + agent.getId(), future);
                agentFutures.add(future);

                // Send query to agent asynchronously
                sendQueryToAgent(agent.getId(), queryId, request.getQueryCommand());
            }
        }

        if (agentFutures.isEmpty()) {
            return QueryResult.builder()
                    .queryId(queryId)
                    .success(false)
                    .message("No agents could be reached")
                    .data(new ArrayList<>())
                    .totalRows(0)
                    .executionTimeMs(System.currentTimeMillis() - startTime)
                    .agentsResponded(0)
                    .totalAgents(onlineAgents.size())
                    .build();
        }

        try {
            // Wait for all agents to respond or timeout (30 seconds)
            CompletableFuture<Void> allFutures = CompletableFuture.allOf(
                    agentFutures.toArray(new CompletableFuture[0])
            );

            allFutures.get(30, TimeUnit.SECONDS);

            // Aggregate results
            List<Map<String, Object>> aggregatedData = new ArrayList<>();
            int successfulResponses = 0;

            for (CompletableFuture<Map<String, Object>> future : agentFutures) {
                try {
                    Map<String, Object> result = future.get();
                    if (result != null && result.containsKey("data")) {
                        @SuppressWarnings("unchecked")
                        List<Map<String, Object>> agentData = (List<Map<String, Object>>) result.get("data");
                        if (agentData != null) {
                            aggregatedData.addAll(agentData);
                        }
                        successfulResponses++;
                    }
                } catch (Exception e) {
                    log.error("Error getting result from agent future", e);
                }
            }

            long executionTime = System.currentTimeMillis() - startTime;

            queryDoc.setStatus(successfulResponses > 0 ? Query.QueryStatus.COMPLETED : Query.QueryStatus.FAILED);
            queryDoc.setCompletedAt(Instant.now());
            queryDoc.setExecutionTimeMs(executionTime);
            queryDoc.setAgentsResponded(successfulResponses);
            queryDoc.setResults(aggregatedData);
            queryRepository.save(queryDoc);

            return QueryResult.builder()
                    .queryId(queryId)
                    .success(successfulResponses > 0)
                    .message(successfulResponses > 0 ? "Query executed successfully" : "No successful responses")
                    .data(aggregatedData)
                    .totalRows(aggregatedData.size())
                    .executionTimeMs(executionTime)
                    .agentsResponded(successfulResponses)
                    .totalAgents(onlineAgents.size())
                    .build();

        } catch (Exception e) {
            log.error("Error executing federated query", e);

            queryDoc.setStatus(Query.QueryStatus.FAILED);
            queryDoc.setCompletedAt(Instant.now());
            queryDoc.setExecutionTimeMs(System.currentTimeMillis() - startTime);
            queryDoc.setAgentsResponded(0);
            queryDoc.setResults(new ArrayList<>());
            queryRepository.save(queryDoc);

            // Clean up pending queries
            cleanupPendingQueries(queryId);

            return QueryResult.builder()
                    .queryId(queryId)
                    .success(false)
                    .message("Query execution failed: " + e.getMessage())
                    .data(new ArrayList<>())
                    .totalRows(0)
                    .executionTimeMs(System.currentTimeMillis() - startTime)
                    .agentsResponded(0)
                    .totalAgents(onlineAgents.size())
                    .build();
        }
    }

    /**
     * Send a query command to a specific agent via WebSocket.
     *
     * @param agentId The ID of the agent
     * @param queryId The correlation ID for the query
     * @param queryCommand The SQL command to execute
     */
    @Async
    public void sendQueryToAgent(String agentId, String queryId, String queryCommand) {
        String sessionId = agentLifecycleService.getSessionIdByAgent(agentId);

        if (sessionId != null) {
            Map<String, Object> queryMessage = Map.of(
                    "type", "EXECUTE_QUERY",
                    "correlationId", queryId,
                    "queryCommand", queryCommand,
                    "timestamp", System.currentTimeMillis()
            );

            messagingTemplate.convertAndSendToUser(sessionId, "/queue/query", queryMessage);
            log.info("Sent query {} to agent {}", queryId, agentId);
        } else {
            log.warn("No active session found for agent {}", agentId);
            // Complete the future with null to indicate failure
            String correlationKey = queryId + "_" + agentId;
            CompletableFuture<Map<String, Object>> future = pendingQueries.get(correlationKey);
            if (future != null) {
                future.complete(null);
                pendingQueries.remove(correlationKey);
            }
        }
    }

    /**
     * Handle query result received from an agent.
     *
     * @param agentId The ID of the agent that sent the result
     * @param correlationId The correlation ID (query ID)
     * @param result The query result data
     */
    public void handleQueryResult(String agentId, String correlationId, Map<String, Object> result) {
        String correlationKey = correlationId + "_" + agentId;
        CompletableFuture<Map<String, Object>> future = pendingQueries.get(correlationKey);

        if (future != null) {
            future.complete(result);
            pendingQueries.remove(correlationKey);
            log.info("Received query result from agent {} for query {}", agentId, correlationId);
        } else {
            log.warn("No pending query found for correlation key {}", correlationKey);
        }
    }

    /**
     * Clean up pending queries for a specific query ID.
     *
     * @param queryId The query ID to clean up
     */
    private void cleanupPendingQueries(String queryId) {
        pendingQueries.entrySet().removeIf(entry -> entry.getKey().startsWith(queryId + "_"));
    }
}
