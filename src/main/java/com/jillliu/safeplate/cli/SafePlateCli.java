package com.jillliu.safeplate.cli;

import java.io.IOException;
import java.util.List;

import com.jillliu.safeplate.assess.RestaurantAssessment;
import com.jillliu.safeplate.llm.ClassifyConfig;
import com.jillliu.safeplate.llm.EvidenceClassifier;
import com.jillliu.safeplate.llm.LangChain4jClassifier;
import com.jillliu.safeplate.pipeline.Orchestrator;
import com.jillliu.safeplate.pipeline.RestaurantsAssessmentWithFailedCount;
import com.jillliu.safeplate.places.LatLng;
import com.jillliu.safeplate.places.PlacesClient;
import com.jillliu.safeplate.places.PlacesJsonParser;

public class SafePlateCli {

    public static void main(String[] args) throws IOException, InterruptedException {
        String apiKey = System.getenv("PLACES_API_KEY");
        if (apiKey == null) {
            System.err.println("Set PLACES_API_KEY first");
        }
        PlacesClient client = new PlacesClient(System.getenv("PLACES_API_KEY"));
        ClassifyConfig config = new ClassifyConfig("qwen3:8b", "v3", false, 0.0);
        EvidenceClassifier classifier = new LangChain4jClassifier(config);
        PlacesJsonParser parser = new PlacesJsonParser();
        Orchestrator orchestrator = new Orchestrator(client, parser, classifier);
        String query = "gluten free food";
        LatLng current = new LatLng(40.7359, -73.9911);
        double radius = 1000;
        System.out.println("Classifying reviews. This takes a few minutes...");
        RestaurantsAssessmentWithFailedCount result = orchestrator.search(query, current, radius);
        List<RestaurantAssessment> ranked = result.ranked();
        String formattedResult = ResultsFormatter.format(ranked);
        int count = result.failedCount();
        System.out.println(formattedResult);
        if (count > 0) {
            System.out.println(count + " reviews could not be classified (Ollama Errors)");
        }

    }

}
