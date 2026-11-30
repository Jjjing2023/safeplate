package com.jillliu.safeplate.assess;

import java.util.Comparator;
import java.util.List;

public class ResultRanker {
    public static List<RestaurantAssessment> rank(List<RestaurantAssessment> restaurantAssessments) {
        return restaurantAssessments.stream()
                .filter(x -> x.assessment().level() != AccommodationLevel.RED)
                .sorted(Comparator.comparing((RestaurantAssessment x) -> x.assessment().level())
                        .thenComparingDouble(RestaurantAssessment::distanceMeters))
                .toList();
    }

}
