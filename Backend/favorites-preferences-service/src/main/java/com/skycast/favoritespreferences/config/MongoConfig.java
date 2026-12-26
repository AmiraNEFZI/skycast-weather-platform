package com.skycast.favoritespreferences.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.query.Collation;
import org.springframework.data.domain.Sort;

import jakarta.annotation.PostConstruct;

@Configuration
public class MongoConfig {
    
    private final MongoTemplate mongoTemplate;
    
    public MongoConfig(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }
    
    /**
     * Initialize MongoDB collections with indexes
     */
    @PostConstruct
    public void initializeCollections() {
        createFavoritesCollection();
        createUserPreferencesCollection();
    }
    
    /**
     * Create favorites collection with indexes
     */
    private void createFavoritesCollection() {
        String collectionName = "favorites";
        
        // Create collection if it doesn't exist
        if (!mongoTemplate.collectionExists(collectionName)) {
            mongoTemplate.createCollection(collectionName);
        }
        
        // Create indexes
        IndexOperations indexOps = mongoTemplate.indexOps(collectionName);
        
        try {
            // Index on userId for fast queries
            // Same name as the one created by @Indexed in Favorite, otherwise MongoDB rejects it and the next indexes are skipped
            indexOps.ensureIndex(new Index("userId", Sort.Direction.ASC).named("userId"));
            
            // Index on userId + position for ordering
            indexOps.ensureIndex(
                new Index()
                    .on("userId", Sort.Direction.ASC)
                    .on("position", Sort.Direction.ASC)
            );
            
            // Unique index on userId + cityId
            indexOps.ensureIndex(
                new Index()
                    .on("userId", Sort.Direction.ASC)
                    .on("cityId", Sort.Direction.ASC)
                    .unique()
            );
            
            // Index on userId + isDefault for finding default favorite
            indexOps.ensureIndex(
                new Index()
                    .on("userId", Sort.Direction.ASC)
                    .on("isDefault", Sort.Direction.ASC)
            );
            
            // Index on createdAt for time-based queries
            indexOps.ensureIndex(new Index("createdAt", Sort.Direction.DESC));
        } catch (Exception e) {
            // Index might already exist, that's OK
            System.out.println("Warning: Could not create index on favorites collection: " + e.getMessage());
        }
    }
    
    /**
     * Create user_preferences collection with indexes
     */
    private void createUserPreferencesCollection() {
        String collectionName = "user_preferences";
        
        // Create collection if it doesn't exist
        if (!mongoTemplate.collectionExists(collectionName)) {
            mongoTemplate.createCollection(collectionName);
        }
        
        // Create indexes
        IndexOperations indexOps = mongoTemplate.indexOps(collectionName);
        
        try {
            // userId is the _id (primary key), no need for index on _id
            // Index on updatedAt for time-based queries
            indexOps.ensureIndex(new Index("updatedAt", Sort.Direction.DESC));
        } catch (Exception e) {
            // Index might already exist, that's OK
            System.out.println("Warning: Could not create index on user_preferences collection: " + e.getMessage());
        }
    }
}
