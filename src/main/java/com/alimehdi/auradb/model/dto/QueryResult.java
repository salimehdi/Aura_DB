package com.alimehdi.auradb.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * DTO for query execution results containing aggregated data from all agents.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QueryResult {
    private String queryId;
    private boolean success;
    private String message;
    private List<Map<String, Object>> data;
    private int totalRows;
    private long executionTimeMs;
    private int agentsResponded;
    private int totalAgents;
}
