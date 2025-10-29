package com.example.service;

import com.example.model.persistence.*;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import lombok.extern.slf4j.Slf4j;

import javax.inject.Singleton;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Instant;

/**
 * Service for JSON-based data storage per user
 * Saves data to ~/.runelite/ge-trading-assistant/{username}.json
 */
@Slf4j
@Singleton
public class DataStorageService {
    
    private final Gson gson;
    private File pluginDirectory;
    private String currentUsername;
    private UserTradingData currentData;
    
    public DataStorageService() {
        this.gson = new GsonBuilder()
                .setPrettyPrinting()
                .create();
    }
    
    /**
     * Initialize the storage service with plugin directory
     */
    public void initialize(File pluginDirectory) {
        this.pluginDirectory = pluginDirectory;
        
        // Ensure plugin directory exists
        if (!pluginDirectory.exists()) {
            pluginDirectory.mkdirs();
            log.info("Created plugin directory: {}", pluginDirectory.getAbsolutePath());
        }
        
        log.info("DataStorageService initialized with directory: {}", pluginDirectory.getAbsolutePath());
    }
    
    /**
     * Set the current OSRS username and load their data
     */
    public void setUsername(String username) {
        if (username == null || username.isEmpty()) {
            log.warn("Attempted to set empty username");
            return;
        }
        
        // Save current data before switching users
        if (currentUsername != null && !currentUsername.equals(username)) {
            save();
        }
        
        this.currentUsername = sanitizeUsername(username);
        log.info("Switched to user: {}", currentUsername);
        
        // Load data for this user
        load();
    }
    
    /**
     * Get the current username
     */
    public String getCurrentUsername() {
        return currentUsername;
    }
    
    /**
     * Get current user's trading data
     */
    public UserTradingData getData() {
        if (currentData == null) {
            currentData = new UserTradingData();
            currentData.setUsername(currentUsername);
        }
        return currentData;
    }
    
    /**
     * Load user data from JSON file
     */
    public void load() {
        if (currentUsername == null) {
            log.warn("Cannot load data: no username set");
            return;
        }
        
        File dataFile = getUserDataFile();
        
        if (!dataFile.exists()) {
            log.info("No existing data file for user {}, creating new", currentUsername);
            currentData = new UserTradingData();
            currentData.setUsername(currentUsername);
            return;
        }
        
        try (Reader reader = new InputStreamReader(new FileInputStream(dataFile), StandardCharsets.UTF_8)) {
            currentData = gson.fromJson(reader, UserTradingData.class);
            
            if (currentData == null) {
                log.warn("Loaded null data for {}, creating new", currentUsername);
                currentData = new UserTradingData();
                currentData.setUsername(currentUsername);
            } else {
                log.info("Loaded data for user {}: {} active positions, {} transactions, {} flips",
                        currentUsername,
                        currentData.getActivePositions().size(),
                        currentData.getTransactionHistory().size(),
                        currentData.getFlipHistory().size());
            }
        } catch (Exception e) {
            log.error("Failed to load data for user " + currentUsername, e);
            // Create backup of corrupted file
            backupCorruptedFile(dataFile);
            // Start with fresh data
            currentData = new UserTradingData();
            currentData.setUsername(currentUsername);
        }
    }
    
    /**
     * Save user data to JSON file
     */
    public void save() {
        if (currentUsername == null) {
            log.warn("Cannot save data: no username set");
            return;
        }
        
        if (currentData == null) {
            log.warn("Cannot save data: no data to save");
            return;
        }
        
        // Update last saved timestamp
        currentData.setLastSaved(Instant.now());
        currentData.setUsername(currentUsername);
        
        File dataFile = getUserDataFile();
        File tempFile = new File(dataFile.getParentFile(), dataFile.getName() + ".tmp");
        
        try {
            // Write to temporary file first
            try (Writer writer = new OutputStreamWriter(new FileOutputStream(tempFile), StandardCharsets.UTF_8)) {
                gson.toJson(currentData, writer);
                writer.flush();
            }
            
            // Atomically move temp file to actual file
            Files.move(tempFile.toPath(), dataFile.toPath(), 
                      StandardCopyOption.REPLACE_EXISTING, 
                      StandardCopyOption.ATOMIC_MOVE);
            
            log.debug("Saved data for user {}: {} positions, {} transactions, {} flips",
                    currentUsername,
                    currentData.getActivePositions().size(),
                    currentData.getTransactionHistory().size(),
                    currentData.getFlipHistory().size());
            
        } catch (Exception e) {
            log.error("Failed to save data for user " + currentUsername, e);
            // Clean up temp file if it exists
            if (tempFile.exists()) {
                tempFile.delete();
            }
        }
    }
    
    /**
     * Auto-save on interval (call from game tick or timer)
     */
    public void autoSave() {
        if (currentData != null && currentUsername != null) {
            save();
        }
    }
    
    /**
     * Export data to specific file (for backup)
     */
    public void exportData(File exportFile) throws IOException {
        if (currentData == null) {
            throw new IOException("No data to export");
        }
        
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(exportFile), StandardCharsets.UTF_8)) {
            gson.toJson(currentData, writer);
            writer.flush();
        }
        
        log.info("Exported data to: {}", exportFile.getAbsolutePath());
    }
    
    /**
     * Import data from file
     */
    public void importData(File importFile) throws IOException {
        try (Reader reader = new InputStreamReader(new FileInputStream(importFile), StandardCharsets.UTF_8)) {
            UserTradingData importedData = gson.fromJson(reader, UserTradingData.class);
            
            if (importedData != null) {
                currentData = importedData;
                currentData.setUsername(currentUsername);
                save();
                log.info("Imported data from: {}", importFile.getAbsolutePath());
            } else {
                throw new IOException("Failed to parse import file");
            }
        }
    }
    
    /**
     * Clear all data for current user (reset)
     */
    public void clearAllData() {
        if (currentUsername != null) {
            currentData = new UserTradingData();
            currentData.setUsername(currentUsername);
            save();
            log.info("Cleared all data for user: {}", currentUsername);
        }
    }
    
    /**
     * Get data file for current user
     */
    private File getUserDataFile() {
        return new File(pluginDirectory, currentUsername + ".json");
    }
    
    /**
     * Sanitize username for file system (remove invalid characters)
     */
    private String sanitizeUsername(String username) {
        // Remove or replace characters that are invalid in filenames
        return username.replaceAll("[^a-zA-Z0-9_\\-]", "_").toLowerCase();
    }
    
    /**
     * Create backup of corrupted data file
     */
    private void backupCorruptedFile(File dataFile) {
        try {
            File backupFile = new File(dataFile.getParentFile(), 
                                      dataFile.getName() + ".corrupted." + System.currentTimeMillis());
            Files.copy(dataFile.toPath(), backupFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            log.info("Created backup of corrupted file: {}", backupFile.getName());
        } catch (Exception e) {
            log.error("Failed to backup corrupted file", e);
        }
    }
    
    /**
     * List all user data files in the plugin directory
     */
    public String[] listUserDataFiles() {
        if (pluginDirectory == null || !pluginDirectory.exists()) {
            return new String[0];
        }
        
        File[] files = pluginDirectory.listFiles((dir, name) -> name.endsWith(".json") && !name.contains(".tmp"));
        
        if (files == null || files.length == 0) {
            return new String[0];
        }
        
        String[] usernames = new String[files.length];
        for (int i = 0; i < files.length; i++) {
            String filename = files[i].getName();
            usernames[i] = filename.substring(0, filename.length() - 5); // Remove .json
        }
        
        return usernames;
    }
    
    /**
     * Close and cleanup
     */
    public void close() {
        // Save data before closing
        if (currentData != null && currentUsername != null) {
            save();
        }
        log.info("DataStorageService closed");
    }
}
