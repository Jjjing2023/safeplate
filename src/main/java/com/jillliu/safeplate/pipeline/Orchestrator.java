package com.jillliu.safeplate.pipeline;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.jillliu.safeplate.assess.Assessment;
import com.jillliu.safeplate.assess.AssessmentRules;
import com.jillliu.safeplate.assess.ClassifiedEvidence;
import com.jillliu.safeplate.assess.EvidenceSource;
import com.jillliu.safeplate.assess.RestaurantAssessment;
import com.jillliu.safeplate.assess.ResultRanker;
import com.jillliu.safeplate.llm.EvidenceClassification;
import com.jillliu.safeplate.llm.EvidenceClassifier;
import com.jillliu.safeplate.places.LatLng;
import com.jillliu.safeplate.places.PlacesClient;
import com.jillliu.safeplate.places.PlacesJsonParser;
import com.jillliu.safeplate.places.RestaurantWithReviews;
import com.jillliu.safeplate.places.Review;

public class Orchestrator {
    private final PlacesClient client;
    private final PlacesJsonParser parser;
    private final EvidenceClassifier classifier;

    public Orchestrator(PlacesClient client, PlacesJsonParser parser, EvidenceClassifier classifier) {
        this.client = client;
        this.parser = parser;
        this.classifier = classifier;
    }

    public RestaurantsAssessmentWithFailedCount search(String query, LatLng current, double radius)
            throws IOException, InterruptedException {
        String json = client.searchText(query, current, radius);
        List<RestaurantWithReviews> restaurantsWithReviews = parser.parseRestaurantsWithReviews(json);
        return findRestaurants(restaurantsWithReviews, current);
    }

    public RestaurantsAssessmentWithFailedCount findRestaurants(List<RestaurantWithReviews> restaurantsWithReviews,
            LatLng current) throws InterruptedException {
        List<RestaurantAssessment> assessmentList = new ArrayList<>();
        int failedCount = 0;
        for (RestaurantWithReviews rr : restaurantsWithReviews) {
            List<ClassifiedEvidence> evidenceList = new ArrayList<>();
            List<Review> reviews = rr.reviews();
            for (Review r : reviews) {
                Optional<EvidenceClassification> result = classifyWithRetry(r.text());
                if (result.isPresent()) {
                    evidenceList.add(new ClassifiedEvidence(result.get(), EvidenceSource.PLACES_CONTEXTUAL));
                } else {
                    failedCount++;
                }
            }
            Assessment assessment = AssessmentRules.assess(evidenceList);
            double distance = current.distanceMetersTo(rr.restaurant().location());
            RestaurantAssessment ra = new RestaurantAssessment(rr.restaurant(), assessment, distance);
            assessmentList.add(ra);
        }
        List<RestaurantAssessment> rankedResult = ResultRanker.rank(assessmentList);
        return new RestaurantsAssessmentWithFailedCount(rankedResult, failedCount);
    }

    private Optional<EvidenceClassification> classifyWithRetry(String text) throws InterruptedException {
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                return Optional.of(classifier.classify(text));
            } catch (IOException e) {
                // network or Ollama failure; fall through and try again
            }
        }
        return Optional.empty();
    }
}
