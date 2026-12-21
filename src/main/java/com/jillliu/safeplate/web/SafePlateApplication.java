package com.jillliu.safeplate.web;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import com.jillliu.safeplate.llm.ClassifyConfig;
import com.jillliu.safeplate.llm.EvidenceClassifier;
import com.jillliu.safeplate.llm.LangChain4jClassifier;
import com.jillliu.safeplate.pipeline.Orchestrator;
import com.jillliu.safeplate.places.PlacesClient;
import com.jillliu.safeplate.places.PlacesJsonParser;

@SpringBootApplication
public class SafePlateApplication {

    public static void main(String[] args) {
        SpringApplication.run(SafePlateApplication.class, args);
    }

    @Bean
    Orchestrator orchestrator() {
        PlacesClient client = new PlacesClient(System.getenv("PLACES_API_KEY"));
        ClassifyConfig config = new ClassifyConfig("qwen3:8b", "v3", false, 0.0);
        EvidenceClassifier classifier = new LangChain4jClassifier(config);
        PlacesJsonParser parser = new PlacesJsonParser();
        return new Orchestrator(client, parser, classifier);
    }

}
