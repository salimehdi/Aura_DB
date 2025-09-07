package com.alimehdi.auradb.model.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * Query document representing a federated query execution in the AuraDB system.
 * Tracks query lifecycle and execution status.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "queries")
public class Query {
    
    @Id
    private String id;
    
    private String auraId;
    
    private String userId;
    
    private String queryCommand;
    
    private QueryStatus status;
    
    private Instant createdAt;
    
    private Instant completedAt;
    
    /**
     * Enum representing the possible states of a query execution.
     */
    public enum QueryStatus {
        PENDING, EXECUTING, COMPLETED, FAILED
    }
}
