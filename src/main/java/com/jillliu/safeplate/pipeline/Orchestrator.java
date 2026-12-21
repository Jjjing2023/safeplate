package com.jillliu.safeplate.pipeline;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
    static final int MAX_RESTAURANTS = 10;
    static final int MAX_REVIEWS_PER_RESTAURANT = 3;

    private final PlacesClient client;
    private final PlacesJsonParser parser;
    private final EvidenceClassifier classifier;
    private static final Logger log = LoggerFactory.getLogger(Orchestrator.class);

    private final Map<String, Assessment> cache = new ConcurrentHashMap<>();

    public Orchestrator(PlacesClient client, PlacesJsonParser parser, EvidenceClassifier classifier) {
        this.client = client;
        this.parser = parser;
        this.classifier = classifier;
    }

    public RestaurantsAssessmentWithFailedCount search(String query, LatLng current, double radius)
            throws IOException, InterruptedException {
        String json = client.searchText(query, current, radius);
        List<RestaurantWithReviews> all = parser.parseRestaurantsWithReviews(json);
        List<RestaurantWithReviews> nearby = selectNearby(all, current, radius);
        return findRestaurants(nearby, current);
    }

    static List<RestaurantWithReviews> selectNearby(List<RestaurantWithReviews> all, LatLng current, double radius) {
        return all.stream()
                .filter(rr -> current.distanceMetersTo(rr.restaurant().location()) <= radius)
                .limit(MAX_RESTAURANTS)
                .map(rr -> new RestaurantWithReviews(rr.restaurant(),
                        rr.reviews().stream().limit(MAX_REVIEWS_PER_RESTAURANT).toList()))
                .toList();
    }

    public RestaurantsAssessmentWithFailedCount findRestaurants(List<RestaurantWithReviews> restaurantsWithReviews,
            LatLng current) throws InterruptedException {
        List<RestaurantAssessment> assessmentList = new ArrayList<>();
        int failedCount = 0;
        for (RestaurantWithReviews rr : restaurantsWithReviews) {
            String placeId = rr.restaurant().placeId();
            Assessment assessment = (placeId == null) ? null : cache.get(placeId);
            if (assessment != null) {
                log.info("cache hit: {}", rr.restaurant().name());
            } else {
                log.info("cache miss: {} ({} reviews)", rr.restaurant().name(), rr.reviews().size());
            }
            if (assessment == null) {
                List<ClassifiedEvidence> evidenceList = new ArrayList<>();
                int failures = 0;
                for (Review r : rr.reviews()) {
                    Optional<EvidenceClassification> result = classifyWithRetry(r.text());
                    if (result.isPresent()) {
                        evidenceList.add(new ClassifiedEvidence(result.get(), EvidenceSource.PLACES_CONTEXTUAL));
                    } else {
                        failures++;
                    }
                }
                assessment = AssessmentRules.assess(evidenceList);
                failedCount += failures;
                if (failures > 0) {
                    log.info("not cached: {} had {} failed review", rr.restaurant().name(), failures);
                }
                if (placeId != null && failures == 0) {
                    cache.put(placeId, assessment);
                }
            }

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
