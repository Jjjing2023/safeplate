package com.jillliu.safeplate.places;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.core.JsonProcessingException;

public class PlacesJsonParserTest {

    @Test
    void parseAllFiledsOfAFullRestaurant() throws IOException {
        String json = Files.readString(Path.of("src/test/resources/search-response.json"));
        PlacesJsonParser parser = new PlacesJsonParser();
        List<Restaurant> restaurants = parser.parseRestaurants(json);
        assertEquals(2, restaurants.size());
        Restaurant full = restaurants.get(0);
        assertEquals("Full Restaurant", full.name());
        assertEquals("1 Test St, New York, NY", full.address());
        assertEquals(new LatLng(40.7, -73.9), full.location());
        assertEquals(PriceLevel.MODERATE, full.priceLevel());
        assertEquals(List.of("thai_restaurant", "restaurant"), full.types());
        assertEquals(4.5, full.rating());
        assertEquals(100, full.userRatingCount());
        assertEquals("https://example.com", full.websiteUri());
        assertEquals("https://maps.google.com/?cid=1", full.googleMapsUri());
    }

    @Test
    void missingFieldsBecomeNull() throws IOException {
        String json = Files.readString(Path.of("src/test/resources/search-response.json"));
        PlacesJsonParser parser = new PlacesJsonParser();
        List<Restaurant> restaurants = parser.parseRestaurants(json);
        Restaurant NewPlace = restaurants.get(1);
        assertEquals(PriceLevel.UNSPECIFIED, NewPlace.priceLevel());
        assertNull(NewPlace.rating());
        assertNull(NewPlace.userRatingCount());
        assertNull(NewPlace.websiteUri());
    }

    @Test
    void pairsEachPlaceWithItsOwnReviews() throws IOException {
        String json = Files.readString(Path.of("src/test/resources/search-with-reviews.json"));
        PlacesJsonParser parser = new PlacesJsonParser();
        List<RestaurantWithReviews> result = parser.parseRestaurantsWithReviews(json);
        assertEquals(2, result.size());
        assertEquals("A", result.get(0).restaurant().name());
        assertEquals("review for place 0", result.get(0).reviews().get(0).text());
        assertEquals("B", result.get(1).restaurant().name());
        assertEquals("review for place 1", result.get(1).reviews().get(0).text());
    }

    @Test
    void dedupesReviewsAppearingInBothReviewsAndJustifications() throws IOException {
        String json = Files.readString(Path.of("src/test/resources/search-with-reviews.json"));
        PlacesJsonParser parser = new PlacesJsonParser();
        List<RestaurantWithReviews> result = parser.parseRestaurantsWithReviews(json);
        List<Review> reviews = result.get(0).reviews();
        assertEquals(1, reviews.size());
        assertEquals("places/0", reviews.get(0).name());
        assertEquals("review for place 0", reviews.get(0).text());
    }

    @Test
    void includeReviewsOnlyFoundInJustification() throws IOException {
        String json = Files.readString(Path.of("src/test/resources/search-with-reviews.json"));
        PlacesJsonParser parser = new PlacesJsonParser();
        List<RestaurantWithReviews> result = parser.parseRestaurantsWithReviews(json);
        List<Review> reviews = result.get(1).reviews();
        assertEquals(2, reviews.size());
        assertEquals("places/1", reviews.get(0).name());
        assertEquals("review for place 1", reviews.get(0).text());
        assertEquals("places/1-j", reviews.get(1).name());
        assertEquals("justification only for place 1", reviews.get(1).text());
    }

    @Test
    void dropsReviewsWithoutTextOrName() throws IOException {
        String json = """
                    {
                    "places": [{"id": "p0", "displayName": {"text": "A"}}],
                    "contextualContents": [
                        {
                        "reviews": [{"name": "places/0-notext"}, {"text": {"text": "review without a name"}}]
                        }
                    ]
                    }
                """;
        PlacesJsonParser parser = new PlacesJsonParser();
        List<RestaurantWithReviews> result = parser.parseRestaurantsWithReviews(json);
        assertTrue(result.get(0).reviews().isEmpty());
    }

    @Test
    void placeWithoutContextualContentsGetsEmptyReviews() throws JsonProcessingException {
        String json = """
                {
                "places": [{ "id": "p0", "displayName": { "text": "A" } }, { "id": "p1", "displayName": { "text": "B" } }],
                "contextualContents": [
                  { "reviews": [{ "name": "places/0", "text": { "text": "review for place 0" } }]}
                ]
                }
                """;
        PlacesJsonParser parser = new PlacesJsonParser();
        List<RestaurantWithReviews> result = parser.parseRestaurantsWithReviews(json);
        assertEquals(2, result.size());
        assertTrue(result.get(1).reviews().isEmpty());
    }

}
