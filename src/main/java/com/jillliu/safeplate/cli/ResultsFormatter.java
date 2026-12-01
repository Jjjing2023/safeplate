package com.jillliu.safeplate.cli;

import java.util.List;

import com.jillliu.safeplate.assess.AccommodationLevel;
import com.jillliu.safeplate.assess.RestaurantAssessment;
import com.jillliu.safeplate.places.PriceLevel;

public class ResultsFormatter {

    public static String format(List<RestaurantAssessment> assessments) {
        if (assessments.isEmpty()) {
            return "No GF-friendly restaurants found nearby";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("GF-friendly restaurants near you (sorted: GREEN -> YELLOW -> UNKNOWN)\n\n");
        for (int i = 0; i < assessments.size(); i++) {
            String resultForOne = formatOne(assessments.get(i), i + 1);
            sb.append(resultForOne);
        }
        return sb.toString();

    }

    private static String formatOne(RestaurantAssessment ra, int number) {

        String name = ra.restaurant().name();
        PriceLevel priceLevel = ra.restaurant().priceLevel();
        String priceSymbol = priceSymbol(priceLevel);
        String googleUri = ra.restaurant().googleMapsUri();
        AccommodationLevel accommodationLevel = ra.assessment().level();
        int positiveCount = ra.assessment().positiveCount();
        long distance = Math.round(ra.distanceMeters());
        String quote = ra.assessment().quote();
        if (accommodationLevel == AccommodationLevel.UNKNOWN) {
            return "%d. %s  %s  %d m  %s\nNo GF information found.\n%s\n".formatted(number,
                    name,
                    accommodationLevel,
                    distance, priceSymbol, googleUri);
        }
        return "%d. %s  %s  %d positive  %d m  %s\n%s\n%s\n".formatted(number, name, accommodationLevel,
                positiveCount,
                distance, priceSymbol, quote, googleUri);

    }

    static String priceSymbol(PriceLevel p) {
        return switch (p) {
            case INEXPENSIVE -> "$";
            case MODERATE -> "$$";
            case EXPENSIVE -> "$$$";
            case VERY_EXPENSIVE -> "$$$$";
            default -> "";
        };

    }

}
