package com.jillliu.safeplate.places;

import java.util.List;

public record RestaurantWithReviews(Restaurant restaurant, List<Review> reviews) {

}
