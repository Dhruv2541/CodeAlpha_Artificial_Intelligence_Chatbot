package com.codealpha.chatbot.dto;

import java.util.List;

public class ChatResponse {
    private String response;
    private String sessionId;
    private String intent;
    private Double confidence;
    private String source;
    private List<FaqReference> retrievedFaqs;

    public ChatResponse() {
    }

    public ChatResponse(String response, String sessionId, String intent, Double confidence, String source, List<FaqReference> retrievedFaqs) {
        this.response = response;
        this.sessionId = sessionId;
        this.intent = intent;
        this.confidence = confidence;
        this.source = source;
        this.retrievedFaqs = retrievedFaqs;
    }

    public String getResponse() {
        return response;
    }

    public void setResponse(String response) {
        this.response = response;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getIntent() {
        return intent;
    }

    public void setIntent(String intent) {
        this.intent = intent;
    }

    public Double getConfidence() {
        return confidence;
    }

    public void setConfidence(Double confidence) {
        this.confidence = confidence;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public List<FaqReference> getRetrievedFaqs() {
        return retrievedFaqs;
    }

    public void setRetrievedFaqs(List<FaqReference> retrievedFaqs) {
        this.retrievedFaqs = retrievedFaqs;
    }

    public static ChatResponseBuilder builder() {
        return new ChatResponseBuilder();
    }

    public static class ChatResponseBuilder {
        private String response;
        private String sessionId;
        private String intent;
        private Double confidence;
        private String source;
        private List<FaqReference> retrievedFaqs;

        public ChatResponseBuilder response(String response) {
            this.response = response;
            return this;
        }

        public ChatResponseBuilder sessionId(String sessionId) {
            this.sessionId = sessionId;
            return this;
        }

        public ChatResponseBuilder intent(String intent) {
            this.intent = intent;
            return this;
        }

        public ChatResponseBuilder confidence(Double confidence) {
            this.confidence = confidence;
            return this;
        }

        public ChatResponseBuilder source(String source) {
            this.source = source;
            return this;
        }

        public ChatResponseBuilder retrievedFaqs(List<FaqReference> retrievedFaqs) {
            this.retrievedFaqs = retrievedFaqs;
            return this;
        }

        public ChatResponse build() {
            return new ChatResponse(response, sessionId, intent, confidence, source, retrievedFaqs);
        }
    }

    public static class FaqReference {
        private Long id;
        private String question;
        private Double similarityScore;

        public FaqReference() {
        }

        public FaqReference(Long id, String question, Double similarityScore) {
            this.id = id;
            this.question = question;
            this.similarityScore = similarityScore;
        }

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getQuestion() {
            return question;
        }

        public void setQuestion(String question) {
            this.question = question;
        }

        public Double getSimilarityScore() {
            return similarityScore;
        }

        public void setSimilarityScore(Double similarityScore) {
            this.similarityScore = similarityScore;
        }
    }
}
