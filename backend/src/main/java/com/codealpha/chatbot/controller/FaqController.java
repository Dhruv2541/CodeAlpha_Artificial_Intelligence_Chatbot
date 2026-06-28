package com.codealpha.chatbot.controller;

import com.codealpha.chatbot.model.Faq;
import com.codealpha.chatbot.repository.FaqRepository;
import com.codealpha.chatbot.service.ChatService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/faqs")
@CrossOrigin(origins = "*")
public class FaqController {

    private static final Logger log = LoggerFactory.getLogger(FaqController.class);

    private final FaqRepository faqRepository;
    private final ChatService chatService;

    @Autowired
    public FaqController(FaqRepository faqRepository, ChatService chatService) {
        this.faqRepository = faqRepository;
        this.chatService = chatService;
    }

    @GetMapping
    public ResponseEntity<List<Faq>> getAllFaqs() {
        return ResponseEntity.ok(faqRepository.findAll());
    }

    @PostMapping
    public ResponseEntity<Faq> createFaq(@RequestBody Faq faq) {
        Faq savedFaq = faqRepository.save(faq);
        log.info("Saved new FAQ. Triggering model re-training and re-indexing...");
        chatService.trainAndIndex();
        return ResponseEntity.status(HttpStatus.CREATED).body(savedFaq);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Faq> updateFaq(@PathVariable Long id, @RequestBody Faq faqDetails) {
        return faqRepository.findById(id)
                .map(faq -> {
                    faq.setQuestion(faqDetails.getQuestion());
                    faq.setAnswer(faqDetails.getAnswer());
                    faq.setCategory(faqDetails.getCategory());
                    Faq updatedFaq = faqRepository.save(faq);
                    log.info("Updated FAQ ID: {}. Triggering model re-training and re-indexing...", id);
                    chatService.trainAndIndex();
                    return ResponseEntity.ok(updatedFaq);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteFaq(@PathVariable Long id) {
        return faqRepository.findById(id)
                .map(faq -> {
                    faqRepository.delete(faq);
                    log.info("Deleted FAQ ID: {}. Triggering model re-training and re-indexing...", id);
                    chatService.trainAndIndex();
                    return ResponseEntity.ok(Map.of("message", "FAQ deleted successfully", "id", id.toString()));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/train")
    public ResponseEntity<Map<String, String>> trainModel() {
        log.info("Manual training triggered via REST API.");
        chatService.trainAndIndex();
        return ResponseEntity.ok(Map.of("message", "Model re-trained and vectorized successfully"));
    }
}
