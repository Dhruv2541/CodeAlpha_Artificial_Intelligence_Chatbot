package com.codealpha.chatbot.service;

import com.codealpha.chatbot.dto.ChatMessageDto;
import com.codealpha.chatbot.dto.ChatRequest;
import com.codealpha.chatbot.dto.ChatResponse;
import com.codealpha.chatbot.dto.ChatResponse.FaqReference;
import com.codealpha.chatbot.model.Faq;
import com.codealpha.chatbot.repository.FaqRepository;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final FaqRepository faqRepository;
    private final NlpService nlpService;
    private final RagService ragService;

    @Autowired
    public ChatService(FaqRepository faqRepository, NlpService nlpService, RagService ragService) {
        this.faqRepository = faqRepository;
        this.nlpService = nlpService;
        this.ragService = ragService;
    }

    @Value("${chatbot.llm.provider}")
    private String defaultProvider;

    @Value("${chatbot.llm.openai.api-key}")
    private String defaultOpenAiKey;

    @Value("${chatbot.llm.openai.model-name}")
    private String defaultOpenAiModel;

    @Value("${chatbot.llm.ollama.base-url}")
    private String defaultOllamaUrl;

    @Value("${chatbot.llm.ollama.model-name}")
    private String defaultOllamaModel;

    // Session ID -> List of chat messages (for multi-turn tracking)
    private final Map<String, List<ChatMessageDto>> sessionHistories = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        log.info("Initializing Chatbot database and training models...");
        
        // 1. Seed default FAQs if the DB is empty
        if (faqRepository.count() == 0) {
            log.info("FAQ database is empty. Seeding default FAQs...");
            List<Faq> seedFaqs = Arrays.asList(
                new Faq(null, "What is your return policy?", "We offer a 30-day return policy on all unused items. You can request a return directly from your profile settings or by contacting support.", "Policies"),
                new Faq(null, "How can I contact support?", "You can contact our support team 24/7 via email at support@codealpha.org or call our helpline at +1-800-555-0199.", "Support"),
                new Faq(null, "What programming languages is this chatbot built with?", "This AI Chatbot is built with Java (Spring Boot) on the backend and React (Vite) on the frontend.", "Technology"),
                new Faq(null, "How do I reset my password?", "To reset your password, click on the 'Forgot Password' link on the login page and enter your email address. We will send you a password reset link.", "Account"),
                new Faq(null, "What is Retrieval-Augmented Generation (RAG)?", "RAG is an AI framework that retrieves relevant information from an external knowledge source (like a vector database of FAQs) and passes it to a Large Language Model to generate accurate, context-aware answers.", "AI/NLP")
            );
            faqRepository.saveAll(seedFaqs);
            log.info("Seeded {} FAQs successfully.", seedFaqs.size());
        }

        // 2. Train and Index NLP and Vector DB
        trainAndIndex();
    }

    /**
     * Re-trains the NLP model and re-indexes the Vector DB with current database FAQs.
     */
    public synchronized void trainAndIndex() {
        List<Faq> faqs = faqRepository.findAll();
        nlpService.trainModel(faqs);
        ragService.rebuildIndex(faqs);
    }

    public List<ChatMessageDto> getSessionHistory(String sessionId) {
        return sessionHistories.getOrDefault(sessionId, new ArrayList<>());
    }

    public void clearSession(String sessionId) {
        sessionHistories.remove(sessionId);
        log.info("Cleared chat session: {}", sessionId);
    }

    /**
     * Process message from user and generate hybrid response.
     */
    public ChatResponse processMessage(ChatRequest request) {
        String userMessage = request.getMessage();
        String sessionId = request.getSessionId();

        if (sessionId == null || sessionId.trim().isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }

        // Initialize history list if needed
        sessionHistories.computeIfAbsent(sessionId, k -> new ArrayList<>());
        
        // Append user query to history
        sessionHistories.get(sessionId).add(new ChatMessageDto("user", userMessage, System.currentTimeMillis()));

        // Determine active settings
        String provider = request.getProvider() != null ? request.getProvider() : defaultProvider;
        String apiKey = request.getApiKey() != null && !request.getApiKey().trim().isEmpty() ? request.getApiKey() : defaultOpenAiKey;
        String modelName = request.getModelName() != null && !request.getModelName().trim().isEmpty() ? request.getModelName() : 
                           ("openai".equalsIgnoreCase(provider) ? defaultOpenAiModel : defaultOllamaModel);
        String baseUrl = request.getBaseUrl() != null && !request.getBaseUrl().trim().isEmpty() ? request.getBaseUrl() : defaultOllamaUrl;

        log.info("Processing message for session: {}. Provider: {}, Message: {}", sessionId, provider, userMessage);

        // 1. NLP Intent Classification
        Map<String, Double> intentResults = nlpService.classifyIntent(userMessage);
        String bestIntent = intentResults.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("unknown");
        Double confidence = intentResults.getOrDefault(bestIntent, 0.0);

        log.info("Detected intent: {} with confidence {}", bestIntent, confidence);

        // 2. Rule-Based Fallbacks for standard administrative intents
        ChatResponse ruleResponse = checkRuleBasedIntents(bestIntent, confidence, sessionId);
        if (ruleResponse != null) {
            sessionHistories.get(sessionId).add(new ChatMessageDto("assistant", ruleResponse.getResponse(), System.currentTimeMillis()));
            return ruleResponse;
        }

        // 3. Vector Database Search (RAG)
        List<EmbeddingMatch<TextSegment>> vectorMatches = ragService.search(userMessage, 3);
        List<FaqReference> references = new ArrayList<>();
        
        for (EmbeddingMatch<TextSegment> match : vectorMatches) {
            TextSegment segment = match.embedded();
            Long faqId = segment.metadata().getLong("faq_id");
            String question = segment.metadata().getString("question");
            references.add(new FaqReference(faqId, question, match.score()));
        }

        // 4. Formulate Response based on Provider Settings
        ChatResponse.ChatResponseBuilder responseBuilder = ChatResponse.builder()
                .sessionId(sessionId)
                .intent(bestIntent)
                .confidence(confidence)
                .retrievedFaqs(references);

        // If similarity is extremely high (e.g. > 0.75), return direct match immediately
        if (!vectorMatches.isEmpty() && vectorMatches.get(0).score() > 0.75) {
            String answer = vectorMatches.get(0).embedded().metadata().getString("answer");
            responseBuilder.response(answer)
                    .source("Vector Search (Exact Match)");
            ChatResponse res = responseBuilder.build();
            sessionHistories.get(sessionId).add(new ChatMessageDto("assistant", res.getResponse(), System.currentTimeMillis()));
            return res;
        }

        // Otherwise, synthesize via LLM or use offline fallbacks
        String finalAnswer;
        String source;

        if ("openai".equalsIgnoreCase(provider)) {
            if (apiKey == null || apiKey.trim().isEmpty()) {
                finalAnswer = "[System: Fallback to local offline mode. OpenAI API key is missing.]\n\n" + getOfflineFallbackAnswer(vectorMatches);
                source = "Local Fallback";
            } else {
                try {
                    finalAnswer = generateWithOpenAi(userMessage, vectorMatches, sessionId, apiKey, modelName);
                    source = "OpenAI (" + modelName + ")";
                } catch (Exception e) {
                    log.error("Failed to generate response using OpenAI", e);
                    finalAnswer = "[System: Fallback to local offline mode due to OpenAI API connection error.]\n\n" + getOfflineFallbackAnswer(vectorMatches);
                    source = "Local Fallback";
                }
            }
        } else if ("ollama".equalsIgnoreCase(provider)) {
            try {
                finalAnswer = generateWithOllama(userMessage, vectorMatches, sessionId, baseUrl, modelName);
                source = "Ollama (" + modelName + ")";
            } catch (Exception e) {
                log.error("Failed to generate response using Ollama", e);
                finalAnswer = "[System: Fallback to local offline mode. Make sure your local Ollama server is running at " + baseUrl + ".]\n\n" + getOfflineFallbackAnswer(vectorMatches);
                source = "Local Fallback";
            }
        } else {
            // Local fallback responder
            finalAnswer = getOfflineFallbackAnswer(vectorMatches);
            source = "Local Fallback";
        }

        responseBuilder.response(finalAnswer).source(source);
        ChatResponse res = responseBuilder.build();
        
        // Append response to history
        sessionHistories.get(sessionId).add(new ChatMessageDto("assistant", res.getResponse(), System.currentTimeMillis()));
        return res;
    }

    private ChatResponse checkRuleBasedIntents(String intent, Double confidence, String sessionId) {
        if ("greeting".equalsIgnoreCase(intent) && confidence > 0.4) {
            return ChatResponse.builder()
                    .response("Hello! I am your AI Chatbot assistant. How can I help you today?")
                    .sessionId(sessionId)
                    .intent(intent)
                    .confidence(confidence)
                    .source("Rule-Based")
                    .build();
        }
        if ("goodbye".equalsIgnoreCase(intent) && confidence > 0.4) {
            return ChatResponse.builder()
                    .response("Goodbye! It was nice chatting with you. Feel free to reach out anytime you need assistance!")
                    .sessionId(sessionId)
                    .intent(intent)
                    .confidence(confidence)
                    .source("Rule-Based")
                    .build();
        }
        if ("help".equalsIgnoreCase(intent) && confidence > 0.4) {
            return ChatResponse.builder()
                    .response("I can help you answer frequently asked questions about our services, policies, and products. You can also add/edit these FAQs in the FAQ Management panel! Let me know what you need help with.")
                    .sessionId(sessionId)
                    .intent(intent)
                    .confidence(confidence)
                    .source("Rule-Based")
                    .build();
        }
        if ("creator".equalsIgnoreCase(intent) && confidence > 0.4) {
            return ChatResponse.builder()
                    .response("I am a hybrid AI Chatbot created as a core task for the CodeAlpha Java Programming Internship. I use Spring Boot with OpenNLP and LangChain4j on the backend, and React on the frontend.")
                    .sessionId(sessionId)
                    .intent(intent)
                    .confidence(confidence)
                    .source("Rule-Based")
                    .build();
        }
        return null;
    }

    private String getOfflineFallbackAnswer(List<EmbeddingMatch<TextSegment>> matches) {
        if (!matches.isEmpty() && matches.get(0).score() > 0.50) {
            TextSegment segment = matches.get(0).embedded();
            return "Based on my knowledge base, here is the best match I found:\n\n" +
                    "**Q: " + segment.metadata().getString("question") + "**\n" +
                    "**A:** " + segment.metadata().getString("answer") + "\n\n" +
                    "*(Let me know if this answers your question or if I can assist with anything else!)*";
        }
        return "I'm sorry, I couldn't find a direct answer to that in my current knowledge base. " +
                "You can add this question and its answer in the FAQ Management panel so I can learn to answer it in the future!";
    }

    private String generateWithOpenAi(String query, List<EmbeddingMatch<TextSegment>> matches, String sessionId, String apiKey, String modelName) {
        OpenAiChatModel chatModel = OpenAiChatModel.builder()
                .apiKey(apiKey)
                .modelName(modelName)
                .temperature(0.3)
                .build();

        return generateWithLlm(chatModel, query, matches, sessionId);
    }

    private String generateWithOllama(String query, List<EmbeddingMatch<TextSegment>> matches, String sessionId, String baseUrl, String modelName) {
        OllamaChatModel chatModel = OllamaChatModel.builder()
                .baseUrl(baseUrl)
                .modelName(modelName)
                .temperature(0.3)
                .build();

        return generateWithLlm(chatModel, query, matches, sessionId);
    }

    private String generateWithLlm(dev.langchain4j.model.chat.ChatLanguageModel chatModel, String query, List<EmbeddingMatch<TextSegment>> matches, String sessionId) {
        // Build retrieved context
        String context = matches.stream()
                .map(match -> "Q: " + match.embedded().metadata().getString("question") + "\nA: " + match.embedded().metadata().getString("answer"))
                .collect(Collectors.joining("\n\n"));

        // Compile messages history
        List<dev.langchain4j.data.message.ChatMessage> messages = new ArrayList<>();
        
        // System Prompt explaining context and role
        messages.add(SystemMessage.from("You are a helpful AI chatbot. Answer the user's query using the following FAQ context. " +
                "If the context is relevant, use it. If not, use your general knowledge to politely answer. " +
                "Keep your answer brief, professional, and friendly.\n\nFAQ Context:\n" + (context.isEmpty() ? "[No relevant FAQs found]" : context)));

        // Retrieve last 6 messages of conversation history to keep it contextual and fast
        List<ChatMessageDto> history = sessionHistories.getOrDefault(sessionId, new ArrayList<>());
        int historySize = history.size();
        int startIndex = Math.max(0, historySize - 7); // exclude the very last user message which is sent separately or included at the end
        
        for (int i = startIndex; i < historySize - 1; i++) {
            ChatMessageDto msg = history.get(i);
            if ("user".equalsIgnoreCase(msg.getRole())) {
                messages.add(UserMessage.from(msg.getContent()));
            } else if ("assistant".equalsIgnoreCase(msg.getRole())) {
                messages.add(AiMessage.from(msg.getContent()));
            }
        }

        // Add the current user message
        messages.add(UserMessage.from(query));

        // Generate LLM response
        return chatModel.generate(messages).content().text();
    }
}
