package com.alimehdi.auradb.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for query execution requests containing the SQL command.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class QueryRequest {
    private String queryCommand;
}
