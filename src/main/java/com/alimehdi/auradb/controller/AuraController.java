package com.alimehdi.auradb.controller;

import com.alimehdi.auradb.model.document.Agent;
import com.alimehdi.auradb.model.document.Aura;
import com.alimehdi.auradb.model.document.Query;
import com.alimehdi.auradb.model.document.User;
import com.alimehdi.auradb.model.dto.QueryRequest;
import com.alimehdi.auradb.model.dto.QueryResult;
import com.alimehdi.auradb.service.AuraService;
import com.alimehdi.auradb.service.QueryOrchestrationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST controller for Aura (workspace) operations including creation, joining, and query execution.
 */
@RestController
@RequestMapping("/api/auras")
@RequiredArgsConstructor
public class AuraController {

    private final AuraService auraService;
    private final QueryOrchestrationService queryOrchestrationService;

    /**
     * Create a new aura for the authenticated user.
     *
     * @param request Map containing aura name and optional master schema
     * @param authentication Current user authentication
     * @return ResponseEntity with created aura details
     */
    @PostMapping("/")
    public ResponseEntity<?> createAura(@RequestBody Map<String, Object> request, Authentication authentication) {
        User user = (User) authentication.getPrincipal();
        String auraName = (String) request.get("name");
        String masterSchema = (String) request.get("master_schema");

        if (auraName == null || auraName.trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Aura name is required"));
        }

        Aura aura = auraService.createAura(auraName, user.getId(), masterSchema);
        return ResponseEntity.ok(aura);
    }

    /**
     * Join an existing aura using a join code.
     *
     * @param request Map containing join code
     * @param authentication Current user authentication
     * @return ResponseEntity with join result
     */
    @PostMapping("/join")
    public ResponseEntity<?> joinAura(@RequestBody Map<String, String> request, Authentication authentication) {
        User user = (User) authentication.getPrincipal();
        String joinCode = request.get("joinCode");

        if (joinCode == null || joinCode.trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Join code is required"));
        }

        try {
            Aura aura = auraService.joinAura(joinCode, user.getId());
            return ResponseEntity.ok(aura);
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", e.getMessage()));
        }
    }

    /**
     * Get details of the aura the user belongs to.
     *
     * @param authentication Current user authentication
     * @return ResponseEntity with aura details
     */
    @GetMapping("/mine")
    public ResponseEntity<?> getMyAura(Authentication authentication) {
        User user = (User) authentication.getPrincipal();

        if (user.getAuraId() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "User is not part of any aura"));
        }

        Aura aura = auraService.getAuraById(user.getAuraId());
        return ResponseEntity.ok(aura);
    }

    /**
     * Register a new agent for the user's aura.
     *
     * @param request Map containing agent name
     * @param authentication Current user authentication
     * @return ResponseEntity with agent key
     */
    @PostMapping("/agents")
    public ResponseEntity<?> registerAgent(@RequestBody Map<String, String> request, Authentication authentication) {
        User user = (User) authentication.getPrincipal();
        String agentName = request.get("name");

        if (user.getAuraId() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "User is not part of any aura"));
        }

        if (agentName == null || agentName.trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Agent name is required"));
        }

        String agentKey = auraService.registerAgent(user.getAuraId(), user.getId(), agentName);
        return ResponseEntity.ok(Map.of("agentKey", agentKey));
    }

    /**
     * List all agents in the user's aura with their current status.
     *
     * @param authentication Current user authentication
     * @return ResponseEntity with list of agents
     */
    @GetMapping("/agents")
    public ResponseEntity<?> getAgents(Authentication authentication) {
        User user = (User) authentication.getPrincipal();

        if (user.getAuraId() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "User is not part of any aura"));
        }

        List<Agent> agents = auraService.getAgentsByAuraId(user.getAuraId());
        return ResponseEntity.ok(agents);
    }

    /**
     * Get paginated history of queries for the aura.
     *
     * @param authentication Current user authentication
     * @param pageable Pagination parameters
     * @return ResponseEntity with query history
     */
    @GetMapping("/queries")
    public ResponseEntity<?> getQueries(Authentication authentication, Pageable pageable) {
        User user = (User) authentication.getPrincipal();

        if (user.getAuraId() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "User is not part of any aura"));
        }

        Page<Query> queries = auraService.getQueriesByAuraId(user.getAuraId(), pageable);
        return ResponseEntity.ok(queries);
    }

    /**
     * Execute a federated query across all agents in the aura.
     * This endpoint is synchronous and blocks until results are aggregated.
     *
     * @param request QueryRequest containing the SQL command
     * @param authentication Current user authentication
     * @return ResponseEntity with aggregated query results
     */
    @PostMapping("/query")
    public ResponseEntity<?> executeQuery(@RequestBody QueryRequest request, Authentication authentication) {
        User user = (User) authentication.getPrincipal();

        if (user.getAuraId() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "User is not part of any aura"));
        }

        if (request.getQueryCommand() == null || request.getQueryCommand().trim().isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Query command is required"));
        }

        try {
            QueryResult result = queryOrchestrationService.executeFederatedQuery(user.getAuraId(), request);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Query execution failed: " + e.getMessage()));
        }
    }

    /**
     * Get the master schema of the user's aura.
     *
     * @param authentication Current user authentication
     * @return ResponseEntity with master schema
     */
    @GetMapping("/schema")
    public ResponseEntity<?> getAuraSchema(Authentication authentication) {
        User user = (User) authentication.getPrincipal();

        if (user.getAuraId() == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "User is not part of any aura"));
        }

        Aura aura = auraService.getAuraById(user.getAuraId());
        return ResponseEntity.ok(Map.of("master_schema", aura.getMasterSchema()));
    }
}
