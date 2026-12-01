package com.jillliu.safeplate.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.jillliu.safeplate.assess.AccommodationLevel;
import com.jillliu.safeplate.assess.Assessment;
import com.jillliu.safeplate.assess.RestaurantAssessment;
import com.jillliu.safeplate.places.PriceLevel;
import com.jillliu.safeplate.places.Restaurant;

public class ResultsFormatterTest {

    private static RestaurantAssessment ra(String name, PriceLevel priceLevel, String googleMapsUri,
            AccommodationLevel level, int positiveCount, int negativeCount, String quote, double distanceMetersTo) {
        Restaurant r = new Restaurant(null, name, null, null, priceLevel, List.of(), null, null, null, googleMapsUri);
        Assessment a = new Assessment(level, positiveCount, negativeCount, quote);
        return new RestaurantAssessment(r, a, distanceMetersTo);
    }

    @Test
    void emptyListShowsNoResultMessage() {
        String result = ResultsFormatter.format(List.of());
        assertEquals("No GF-friendly restaurants found nearby", result);
    }

    @Test
    void greenRestaurantShowsAllFields() {
        RestaurantAssessment r = ra("Thai Villa", PriceLevel.EXPENSIVE,
                "www.thaivilla.com", AccommodationLevel.GREEN,
                3, 0, "GF menu available!", 160.9);
        String result = ResultsFormatter.format(List.of(r));
        assertTrue(result.contains("1. Thai Villa"), result);
        assertTrue(result.contains("GREEN"), result);
        assertTrue(result.contains("3 positive"), result);
        assertTrue(result.contains("161 m"), result);
        assertTrue(result.contains("GF menu available!"), result);
        assertTrue(result.contains("www.thaivilla.com"), result);
    }

    @Test
    void unknownRestaurantShowCallAheadMessage() {
        RestaurantAssessment r = ra("Pasta House", PriceLevel.MODERATE, "www.pastahouse.com",
                AccommodationLevel.UNKNOWN,
                0, 0, "", 100);
        String result = ResultsFormatter.format(List.of(r));
        assertTrue(result.contains("1. Pasta House"), result);
        assertTrue(result.contains("UNKNOWN"), result);
        assertTrue(result.contains("100 m"), result);
        assertTrue(result.contains("$$"), result);
        assertTrue(result.contains("No GF information found"), result);
        assertTrue(result.contains("www.pastahouse.com"), result);
    }

    @Test
    void unspecifiedPriceIsLeftBlank() {
        RestaurantAssessment r = ra("C", PriceLevel.UNSPECIFIED, "cc", AccommodationLevel.GREEN, 2, 0, "GF menu", 100);
        String result = ResultsFormatter.format(List.of(r));
        assertTrue(result.contains("1. C"), result);
        assertTrue(result.contains("GREEN"), result);
        assertTrue(result.contains("100 m"), result);
        assertFalse(result.contains("$"), result);
    }

    @Test
    void priceLevelsMapToDollarSigns() {
        assertEquals("$", ResultsFormatter.priceSymbol(PriceLevel.INEXPENSIVE));
        assertEquals("$$", ResultsFormatter.priceSymbol(PriceLevel.MODERATE));
        assertEquals("$$$", ResultsFormatter.priceSymbol(PriceLevel.EXPENSIVE));
        assertEquals("$$$$", ResultsFormatter.priceSymbol(PriceLevel.VERY_EXPENSIVE));
        assertEquals("", ResultsFormatter.priceSymbol(PriceLevel.UNSPECIFIED));
    }

    @Test
    void restaurantsAreNumberedInInputOrder() {
        RestaurantAssessment a = ra("A", PriceLevel.MODERATE, "aa", AccommodationLevel.GREEN, 2, 0, "GF safe!", 100);
        RestaurantAssessment b = ra("B", PriceLevel.EXPENSIVE, "bb", AccommodationLevel.YELLOW, 1, 0, "", 50);
        String result = ResultsFormatter.format(List.of(a, b));
        assertTrue(result.contains("1. A"), result);
        assertTrue(result.contains("2. B"), result);
        assertTrue(result.indexOf("1. A") < result.indexOf("2. B"));
    }

}
