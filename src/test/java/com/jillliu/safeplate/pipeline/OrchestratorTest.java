package com.jillliu.safeplate.pipeline;

import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.jillliu.safeplate.assess.AccommodationLevel;
import com.jillliu.safeplate.llm.EvidenceCategory;
import com.jillliu.safeplate.llm.EvidenceClassification;
import com.jillliu.safeplate.llm.EvidenceClassifier;
import com.jillliu.safeplate.places.LatLng;
import com.jillliu.safeplate.places.PriceLevel;
import com.jillliu.safeplate.places.Restaurant;
import com.jillliu.safeplate.places.RestaurantWithReviews;
import com.jillliu.safeplate.places.Review;

public class OrchestratorTest {

    private static final LatLng CURRENT = new LatLng(40.7359, -73.9911);
    private static final LatLng NEAR = new LatLng(40.7369, -73.9911);
    private static final LatLng FAR = new LatLng(40.7449, -73.9911);

    private static final EvidenceClassifier alwaysPositive = text -> new EvidenceClassification(
            EvidenceCategory.POSITIVE, text, "fake");

    private static Orchestrator orchestrator(EvidenceClassifier c) {
        return new Orchestrator(null, null, c);
    }

    private static final EvidenceClassifier byText = text -> {
        if (text.contains("fail")) {
            throw new IOException("fake failure");
        } else if (text.contains("bad")) {
            return new EvidenceClassification(EvidenceCategory.NEGATIVE, text, "bad");
        } else {
            return new EvidenceClassification(EvidenceCategory.POSITIVE, text, "fake");
        }
    };

    private static RestaurantWithReviews rwr(String name, LatLng location, String... reviewTexts) {
        Restaurant r = new Restaurant(null, name, null, location, PriceLevel.UNSPECIFIED, List.of(), null, null, null,
                null);

        List<Review> reviews = new ArrayList<>();
        for (String t : reviewTexts) {
            Review review = new Review(null, t, null, null, null);
            reviews.add(review);
        }
        return new RestaurantWithReviews(r, reviews);
    }

    private static RestaurantWithReviews rwrWithId(String placeId, LatLng location, String... reviewTexts) {
        Restaurant r = new Restaurant(placeId, placeId, null, location, PriceLevel.UNSPECIFIED, List.of(), null, null,
                null, null);
        List<Review> reviews = new ArrayList<>();
        for (String t : reviewTexts) {
            reviews.add(new Review(null, t, null, null, null));
        }
        return new RestaurantWithReviews(r, reviews);
    }

    @Test
    void allPositiveReviewsGiveGreen() throws InterruptedException {
        Orchestrator orchestrator = orchestrator(alwaysPositive);
        RestaurantWithReviews rwr = rwr("A", CURRENT, "good", "great");
        RestaurantsAssessmentWithFailedCount result = orchestrator.findRestaurants(List.of(rwr), CURRENT);
        assertEquals(1, result.ranked().size());
        assertEquals(AccommodationLevel.GREEN, result.ranked().get(0).assessment().level());
        assertEquals(2, result.ranked().get(0).assessment().positiveCount());
        assertEquals(0, result.failedCount());
    }

    @Test
    void negativeRestaurantIsFilteredOut() throws InterruptedException {
        Orchestrator orchestrator = orchestrator(byText);
        RestaurantWithReviews one = rwr("A", CURRENT, "good");
        RestaurantWithReviews two = rwr("B", CURRENT, "bad");
        List<RestaurantWithReviews> rwr = new ArrayList<>(List.of(one, two));
        RestaurantsAssessmentWithFailedCount result = orchestrator.findRestaurants(rwr, CURRENT);
        assertEquals(1, result.ranked().size());
        assertEquals("A", result.ranked().get(0).restaurant().name());
        assertEquals(0, result.failedCount());
    }

    @Test
    void restaurantWithNoReviewsIsUnknown() throws InterruptedException {
        Orchestrator orchestrator = orchestrator(alwaysPositive);
        RestaurantWithReviews rwr = rwr("A", CURRENT);
        RestaurantsAssessmentWithFailedCount result = orchestrator.findRestaurants(List.of(rwr), CURRENT);
        assertEquals(1, result.ranked().size());
        assertEquals("A", result.ranked().get(0).restaurant().name());
        assertEquals(AccommodationLevel.UNKNOWN, result.ranked().get(0).assessment().level());
        assertEquals(0, result.ranked().get(0).assessment().positiveCount());
    }

    @Test
    void resultsSortedByDistance() throws InterruptedException {
        RestaurantWithReviews one = rwr("A", FAR, "good");
        RestaurantWithReviews two = rwr("B", NEAR, "good");
        Orchestrator orchestrator = orchestrator(alwaysPositive);
        RestaurantsAssessmentWithFailedCount result = orchestrator.findRestaurants(List.of(one, two), CURRENT);
        assertEquals("B", result.ranked().get(0).restaurant().name());
        assertEquals("A", result.ranked().get(1).restaurant().name());
        assertEquals(CURRENT.distanceMetersTo(FAR), result.ranked().get(1).distanceMeters());
    }

    @Test
    void oneFailureDoesNotDropOtherReview() throws InterruptedException {
        RestaurantWithReviews rwr = rwr("A", NEAR, "good", "fail", "great");
        Orchestrator orchestrator = orchestrator(byText);
        RestaurantsAssessmentWithFailedCount result = orchestrator.findRestaurants(List.of(rwr), CURRENT);
        assertEquals(AccommodationLevel.GREEN, result.ranked().get(0).assessment().level());
        assertEquals(2, result.ranked().get(0).assessment().positiveCount());
        assertEquals(1, result.failedCount());
    }

    @Test
    void allReviewsFailedGivesUnknown() throws InterruptedException {
        RestaurantWithReviews rwr = rwr("A", CURRENT, "failed", "failed2");
        Orchestrator orchestrator = orchestrator(byText);
        RestaurantsAssessmentWithFailedCount result = orchestrator.findRestaurants(List.of(rwr), CURRENT);
        assertEquals(2, result.failedCount());
        assertEquals(AccommodationLevel.UNKNOWN, result.ranked().get(0).assessment().level());
    }

    @Test
    void failedCountsAddsUpAcrossRestaurant() throws InterruptedException {
        RestaurantWithReviews rwr = rwr("A", CURRENT, "fail1");
        RestaurantWithReviews rwr2 = rwr("B", CURRENT, "fail2", "fail3");
        Orchestrator orchestrator = orchestrator(byText);
        RestaurantsAssessmentWithFailedCount result = orchestrator.findRestaurants(List.of(rwr, rwr2), CURRENT);
        assertEquals(3, result.failedCount());
    }

    @Test
    void emptyInputGivesEmptyResult() throws InterruptedException {
        Orchestrator orchestrator = orchestrator(alwaysPositive);
        RestaurantsAssessmentWithFailedCount result = orchestrator.findRestaurants(List.of(), CURRENT);
        assertTrue(result.ranked().isEmpty());
        assertEquals(0, result.failedCount());
    }

    @Test
    void retriesOnceAfterIOException() throws InterruptedException {
        AtomicInteger call = new AtomicInteger();
        EvidenceClassifier failsOncThenPositive = text -> {
            if (call.incrementAndGet() == 1) {
                throw new IOException("first call fails");
            }
            return new EvidenceClassification(EvidenceCategory.POSITIVE, text, "fake");
        };

        Orchestrator orchestrator = orchestrator(failsOncThenPositive);
        RestaurantWithReviews a = rwr("A", NEAR, "good");
        RestaurantsAssessmentWithFailedCount result = orchestrator.findRestaurants(List.of(a), CURRENT);
        assertEquals(2, call.get());
        assertEquals(0, result.failedCount());
        assertEquals(1, result.ranked().size());
        assertEquals("A", result.ranked().get(0).restaurant().name());
        assertEquals(AccommodationLevel.GREEN, result.ranked().get(0).assessment().level());
        assertEquals(1, result.ranked().get(0).assessment().positiveCount());
    }

    @Test
    void failsAfterTwoIOException() throws InterruptedException {
        AtomicInteger call = new AtomicInteger();
        EvidenceClassifier failsBothTrials = text -> {
            call.incrementAndGet();
            throw new IOException("always fail");
        };
        Orchestrator orchestrator = orchestrator(failsBothTrials);
        RestaurantWithReviews a = rwr("A", NEAR, "good");
        RestaurantsAssessmentWithFailedCount result = orchestrator.findRestaurants(List.of(a), CURRENT);
        assertEquals(2, call.get());
        assertEquals(1, result.failedCount());
        assertEquals(1, result.ranked().size()); // A display as UNKNOWN to users
    }

    @Test
    void failsAfterInterruptedException() {
        AtomicInteger call = new AtomicInteger();
        EvidenceClassifier failsAfterInterruptedExeption = text -> {
            call.incrementAndGet();
            throw new InterruptedException("failed!");
        };
        Orchestrator orchestrator = orchestrator(failsAfterInterruptedExeption);
        RestaurantWithReviews a = rwr("A", NEAR, "GOOD");
        assertThrows(InterruptedException.class, () -> orchestrator.findRestaurants(List.of(a), CURRENT));
    }

    @Test
    void selectNearbyDropsPlacesOutsideRadius() {
        List<RestaurantWithReviews> all = List.of(rwr("near", NEAR), rwr("far", FAR));
        List<RestaurantWithReviews> result = Orchestrator.selectNearby(all, CURRENT, 1000);
        assertEquals(1, result.size());
        assertEquals("near", result.get(0).restaurant().name());
    }

    @Test
    void selectNearbyKeepsPlaceExactlyOnRadius() {
        double radius = CURRENT.distanceMetersTo(FAR);
        List<RestaurantWithReviews> result = Orchestrator.selectNearby(List.of(rwr("edge", FAR)), CURRENT, radius);
        assertEquals(1, result.size());
    }

    @Test
    void selectNearbyCapsRestaurantsAndKeepsOrder() {
        List<RestaurantWithReviews> all = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            all.add(rwr("r" + i, NEAR));
        }
        List<RestaurantWithReviews> result = Orchestrator.selectNearby(all, CURRENT, 1000);
        assertEquals(Orchestrator.MAX_RESTAURANTS, result.size());
        for (int i = 0; i < Orchestrator.MAX_RESTAURANTS; i++) {
            assertEquals("r" + i, result.get(i).restaurant().name());
        }
    }

    @Test
    void selectNearbyFiltersBeforeCapping() {
        List<RestaurantWithReviews> all = new ArrayList<>();
        int nearIndex = 0;
        for (int i = 0; i < 17; i++) {
            if (i % 3 == 1 && i < 15) {
                all.add(rwr("far" + i, FAR)); // 5 far places mixed in early
            } else {
                all.add(rwr("near" + nearIndex++, NEAR)); // 12 near places
            }
        }
        List<RestaurantWithReviews> result = Orchestrator.selectNearby(all, CURRENT, 1000);
        assertEquals(10, result.size());
        for (int i = 0; i < 10; i++) {
            assertEquals("near" + i, result.get(i).restaurant().name());
        }
    }

    @Test
    void selectNearbyCapsReviewsPerRestaurant() {
        RestaurantWithReviews a = rwr("A", NEAR, "r1", "r2", "r3", "r4", "r5");
        List<RestaurantWithReviews> result = Orchestrator.selectNearby(List.of(a), CURRENT, 1000);
        List<Review> reviews = result.get(0).reviews();
        assertEquals(Orchestrator.MAX_REVIEWS_PER_RESTAURANT, reviews.size());
        assertEquals("r1", reviews.get(0).text());
        assertEquals("r3", reviews.get(2).text());
    }

    @Test
    void selectNearbyKeepsRestaurantWithNoReviews() {
        List<RestaurantWithReviews> result = Orchestrator.selectNearby(List.of(rwr("A", NEAR)), CURRENT, 1000);
        assertEquals(1, result.size());
        assertTrue(result.get(0).reviews().isEmpty());
    }

    @Test
    void selectNearbyEmptyInputGivesEmptyList() {
        assertTrue(Orchestrator.selectNearby(List.of(), CURRENT, 1000).isEmpty());
    }

    // ---- cache ----

    @Test
    void secondSearchUsesCacheWithoutClassifying() throws InterruptedException {
        AtomicInteger calls = new AtomicInteger();
        EvidenceClassifier counting = text -> {
            calls.incrementAndGet();
            return alwaysPositive.classify(text);
        };
        Orchestrator orchestrator = orchestrator(counting);
        RestaurantWithReviews a = rwrWithId("p1", NEAR, "good", "great");

        RestaurantsAssessmentWithFailedCount first = orchestrator.findRestaurants(List.of(a), CURRENT);
        assertEquals(2, calls.get());
        RestaurantsAssessmentWithFailedCount second = orchestrator.findRestaurants(List.of(a), CURRENT);
        assertEquals(2, calls.get()); // no new classify calls
        assertSame(first.ranked().get(0).assessment(), second.ranked().get(0).assessment());
    }

    @Test
    void cachedAssessmentStillRecomputesDistance() throws InterruptedException {
        AtomicInteger calls = new AtomicInteger();
        EvidenceClassifier counting = text -> {
            calls.incrementAndGet();
            return alwaysPositive.classify(text);
        };
        Orchestrator orchestrator = orchestrator(counting);
        RestaurantWithReviews a = rwrWithId("p1", NEAR, "good");

        orchestrator.findRestaurants(List.of(a), CURRENT);
        RestaurantsAssessmentWithFailedCount fromFar = orchestrator.findRestaurants(List.of(a), FAR);
        assertEquals(1, calls.get());
        assertEquals(FAR.distanceMetersTo(NEAR), fromFar.ranked().get(0).distanceMeters());
    }

    @Test
    void assessmentWithFailuresIsNotCached() throws InterruptedException {
        AtomicInteger calls = new AtomicInteger();
        EvidenceClassifier counting = text -> {
            calls.incrementAndGet();
            return byText.classify(text);
        };
        Orchestrator orchestrator = orchestrator(counting);
        RestaurantWithReviews a = rwrWithId("p1", NEAR, "good", "fail");

        orchestrator.findRestaurants(List.of(a), CURRENT);
        assertEquals(3, calls.get()); // good: 1, fail: 2 (with retry)
        RestaurantsAssessmentWithFailedCount second = orchestrator.findRestaurants(List.of(a), CURRENT);
        assertEquals(6, calls.get()); // classified again, not served from cache
        assertEquals(1, second.failedCount());
    }

}
