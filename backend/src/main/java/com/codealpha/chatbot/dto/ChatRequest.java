package com.codealpha.chatbot.dto;

public class ChatRequest {
    private String message;
    private String sessionId;
    private String provider;
    private String apiKey;
    private String modelName;
    private String baseUrl;

    public ChatRequest() {
    }

    public ChatRequest(String message, String sessionId, String provider, String apiKey, String modelName, String baseUrl) {
        this.message = message;
        this.sessionId = sessionId;
        this.provider = provider;
        this.apiKey = apiKey;
        this.modelName = modelName;
        this.baseUrl = baseUrl;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }
}
