package com.codealpha.chatbot.service;

import com.codealpha.chatbot.model.Faq;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import opennlp.tools.doccat.*;
import opennlp.tools.tokenize.SimpleTokenizer;
import opennlp.tools.util.CollectionObjectStream;
import opennlp.tools.util.ObjectStream;
import opennlp.tools.util.TrainingParameters;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.*;

@Service
public class NlpService {

    private static final Logger log = LoggerFactory.getLogger(NlpService.class);

    private DoccatModel model;
    private DocumentCategorizerME categorizer;
    private final SimpleTokenizer tokenizer = SimpleTokenizer.INSTANCE;

    /**
     * Tokenize raw message string into words.
     */
    public String[] tokenize(String text) {
        if (text == null || text.trim().isEmpty()) {
            return new String[0];
        }
        return tokenizer.tokenize(text.toLowerCase());
    }

    /**
     * Train the intent classifier dynamically with current FAQs and system intents.
     */
    public synchronized void trainModel(List<Faq> faqs) {
        log.info("Starting OpenNLP Intent Classifier training with {} FAQs...", faqs.size());
        List<DocumentSample> samples = new ArrayList<>();

        // 1. Seed standard greeting intents
        samples.add(new DocumentSample("greeting", new String[]{"hello", "hi", "hey", "greetings", "good", "morning", "afternoon", "evening", "yo"}));
        samples.add(new DocumentSample("greeting", new String[]{"howdy", "sup", "hi", "there", "hello", "there"}));

        // 2. Seed standard goodbye intents
        samples.add(new DocumentSample("goodbye", new String[]{"bye", "goodbye", "exit", "quit", "see", "you", "later", "farewell", "stop"}));
        samples.add(new DocumentSample("goodbye", new String[]{"talk", "to", "you", "later", "bye", "bye"}));

        // 3. Seed standard help/info intents
        samples.add(new DocumentSample("help", new String[]{"help", "info", "support", "what", "can", "you", "do", "features", "assistance"}));
        samples.add(new DocumentSample("help", new String[]{"commands", "options", "show", "help", "guide"}));

        // 4. Seed system/creator questions
        samples.add(new DocumentSample("creator", new String[]{"who", "created", "you", "maker", "developer", "author", "programmer"}));
        samples.add(new DocumentSample("creator", new String[]{"who", "are", "you", "what", "is", "your", "name", "tell", "me", "about", "yourself"}));

        // 5. Seed FAQ items (Map each FAQ to its own category "faq_<id>")
        for (Faq faq : faqs) {
            String category = "faq_" + faq.getId();
            String[] questionTokens = tokenize(faq.getQuestion());
            if (questionTokens.length > 0) {
                samples.add(new DocumentSample(category, questionTokens));
                
                // Add minor variations by extracting keywords/nouns if present
                if (faq.getCategory() != null && !faq.getCategory().isEmpty()) {
                    String[] categoryTokens = tokenize(faq.getCategory());
                    List<String> combined = new ArrayList<>(Arrays.asList(questionTokens));
                    combined.addAll(Arrays.asList(categoryTokens));
                    samples.add(new DocumentSample(category, combined.toArray(new String[0])));
                }
            }
        }

        try (ObjectStream<DocumentSample> sampleStream = new CollectionObjectStream<>(samples)) {
            TrainingParameters params = new TrainingParameters();
            params.put(TrainingParameters.ITERATIONS_PARAM, 100);
            params.put(TrainingParameters.CUTOFF_PARAM, 1);

            DoccatFactory factory = new DoccatFactory();
            
            // Train NLP model
            this.model = DocumentCategorizerME.train("en", sampleStream, params, factory);
            this.categorizer = new DocumentCategorizerME(this.model);
            log.info("OpenNLP Intent Classifier trained successfully!");
        } catch (IOException e) {
            log.error("Failed to train OpenNLP Intent Classifier model", e);
        }
    }

    /**
     * Classifies the input text and returns the predicted category (intent).
     */
    public synchronized Map<String, Double> classifyIntent(String text) {
        if (categorizer == null) {
            log.warn("NLP categorizer is not trained yet. Returning default category.");
            Map<String, Double> fallback = new HashMap<>();
            fallback.put("unknown", 1.0);
            return fallback;
        }

        String[] tokens = tokenize(text);
        if (tokens.length == 0) {
            Map<String, Double> fallback = new HashMap<>();
            fallback.put("unknown", 1.0);
            return fallback;
        }

        double[] outcomes = categorizer.categorize(tokens);
        String bestCategory = categorizer.getBestCategory(outcomes);
        
        Map<String, Double> results = new HashMap<>();
        results.put(bestCategory, outcomes[categorizer.getIndex(bestCategory)]);
        
        // Also add other top intents for debugging
        for (int i = 0; i < categorizer.getNumberOfCategories(); i++) {
            results.put(categorizer.getCategory(i), outcomes[i]);
        }
        return results;
    }

    /**
     * Helper to get just the best matching intent.
     */
    public String getBestIntent(String text) {
        Map<String, Double> outcomes = classifyIntent(text);
        return outcomes.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("unknown");
    }
}
