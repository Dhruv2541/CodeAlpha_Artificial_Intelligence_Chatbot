package com.codealpha.chatbot.service;

import com.codealpha.chatbot.model.Faq;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2q.AllMiniLmL6V2QuantizedEmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class RagService {

    private static final Logger log = LoggerFactory.getLogger(RagService.class);

    private final EmbeddingModel embeddingModel;
    private InMemoryEmbeddingStore<TextSegment> embeddingStore;

    public RagService() {
        log.info("Initializing Local Embedding Model (AllMiniLmL6V2QuantizedEmbeddingModel)...");
        this.embeddingModel = new AllMiniLmL6V2QuantizedEmbeddingModel();
        this.embeddingStore = new InMemoryEmbeddingStore<>();
        log.info("Local Embedding Model initialized successfully.");
    }

    /**
     * Rebuilds the vector database by indexing all FAQs.
     */
    public synchronized void rebuildIndex(List<Faq> faqs) {
        log.info("Rebuilding vector database index with {} FAQs...", faqs.size());
        InMemoryEmbeddingStore<TextSegment> newStore = new InMemoryEmbeddingStore<>();
        
        for (Faq faq : faqs) {
            Metadata metadata = new Metadata();
            metadata.add("faq_id", faq.getId());
            metadata.add("question", faq.getQuestion());
            metadata.add("answer", faq.getAnswer());
            
            // Format text segment with both the question and answer for semantic indexing
            TextSegment segment = TextSegment.from("Question: " + faq.getQuestion() + "\nAnswer: " + faq.getAnswer(), metadata);
            try {
                Embedding embedding = embeddingModel.embed(segment).content();
                newStore.add(embedding, segment);
            } catch (Exception e) {
                log.error("Failed to generate embedding for FAQ ID: " + faq.getId(), e);
            }
        }
        
        this.embeddingStore = newStore;
        log.info("Vector database index rebuilt successfully.");
    }

    /**
     * Performs semantic search over the indexed FAQs.
     */
    public List<EmbeddingMatch<TextSegment>> search(String queryText, int maxResults) {
        if (embeddingStore == null) {
            log.warn("Vector store is not initialized.");
            return new ArrayList<>();
        }
        try {
            Embedding queryEmbedding = embeddingModel.embed(queryText).content();
            return embeddingStore.findRelevant(queryEmbedding, maxResults, 0.0);
        } catch (Exception e) {
            log.error("Error performing semantic search", e);
            return new ArrayList<>();
        }
    }
}
