package com.jillliu.safeplate.assess;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.jillliu.safeplate.places.PriceLevel;
import com.jillliu.safeplate.places.Restaurant;

public class ResultRankerTest {

    private static RestaurantAssessment ra(String name, AccommodationLevel level, double distanceMeters) {
        Restaurant r = new Restaurant(name, name, null, null, PriceLevel.UNSPECIFIED, List.of(), null, null, null,
                null);
        Assessment a = new Assessment(level, 0, 0, "");
        return new RestaurantAssessment(r, a, distanceMeters);
    }

    @Test
    void dropsRed() {
        RestaurantAssessment a = ra("A", AccommodationLevel.GREEN, 100);
        RestaurantAssessment b = ra("B", AccommodationLevel.RED, 200);
        RestaurantAssessment c = ra("C", AccommodationLevel.UNKNOWN, 300);
        List<RestaurantAssessment> assessments = new ArrayList<>(List.of(a, b, c));
        List<RestaurantAssessment> result = ResultRanker.rank(assessments);
        assertEquals(List.of(a, c), result);
    }

    @Test
    void ordersByLevelBeforeDistance() {
        RestaurantAssessment a = ra("A", AccommodationLevel.UNKNOWN, 100);
        RestaurantAssessment b = ra("B", AccommodationLevel.GREEN, 900);
        RestaurantAssessment c = ra("C", AccommodationLevel.YELLOW, 500);
        List<RestaurantAssessment> assessments = new ArrayList<>(List.of(a, b, c));
        List<RestaurantAssessment> result = ResultRanker.rank(assessments);
        assertEquals(List.of(b, c, a), result);
    }

    @Test
    void ordersByDistanceWithinSameLevel() {
        RestaurantAssessment a = ra("A", AccommodationLevel.GREEN, 800);
        RestaurantAssessment b = ra("B", AccommodationLevel.GREEN, 200);
        RestaurantAssessment c = ra("C", AccommodationLevel.GREEN, 500);
        List<RestaurantAssessment> assessments = new ArrayList<>(List.of(a, b, c));
        List<RestaurantAssessment> result = ResultRanker.rank(assessments);
        assertEquals(List.of(b, c, a), result);
    }

    @Test
    void ordersMixedLevelsAndDistances() {
        RestaurantAssessment a = ra("A", AccommodationLevel.YELLOW, 300);
        RestaurantAssessment b = ra("B", AccommodationLevel.GREEN, 700);
        RestaurantAssessment c = ra("C", AccommodationLevel.UNKNOWN, 50);
        RestaurantAssessment d = ra("D", AccommodationLevel.GREEN, 100);
        RestaurantAssessment e = ra("E", AccommodationLevel.YELLOW, 100);
        List<RestaurantAssessment> assessments = new ArrayList<>(List.of(a, b, c, d, e));
        List<RestaurantAssessment> result = ResultRanker.rank(assessments);
        assertEquals(List.of(d, b, e, a, c), result);

    }

    @Test
    void emptyInputGivesEmptyResult() {
        List<RestaurantAssessment> assessments = List.of();
        List<RestaurantAssessment> result = ResultRanker.rank(assessments);
        assertEquals(List.of(), result);
    }

    @Test
    void allRedGivesEmptyResult() {
        RestaurantAssessment a = ra("A", AccommodationLevel.RED, 800);
        RestaurantAssessment b = ra("B", AccommodationLevel.RED, 200);
        List<RestaurantAssessment> assessments = new ArrayList<>(List.of(a, b));
        List<RestaurantAssessment> result = ResultRanker.rank(assessments);
        assertEquals(List.of(), result);
    }

    @Test
    void doesNotModifyInput() {
        RestaurantAssessment a = ra("A", AccommodationLevel.GREEN, 800);
        RestaurantAssessment b = ra("B", AccommodationLevel.RED, 200);
        RestaurantAssessment c = ra("C", AccommodationLevel.GREEN, 500);
        List<RestaurantAssessment> input = new ArrayList<>(List.of(a, b, c));
        ResultRanker.rank(input);
        List<String> names = input.stream().map(x -> x.restaurant().name()).toList();
        assertEquals(List.of("A", "B", "C"), names);
    }

}
