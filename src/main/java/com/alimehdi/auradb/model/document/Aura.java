package com.alimehdi.auradb.model.document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.index.Indexed;

import java.util.List;

/**
 * Aura document representing a workspace in the AuraDB system.
 * Contains schema information and member/agent associations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "auras")
public class Aura {
    
    @Id
    private String id;
    
    private String name;
    
    private String masterSchema;
    
    private String ownerUserId;
    
    private List<String> members;
    
    private List<String> agents;
    
    @Indexed(unique = true)
    private String joinCode;
}
