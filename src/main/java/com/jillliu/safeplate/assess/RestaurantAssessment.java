package com.jillliu.safeplate.assess;

import com.jillliu.safeplate.places.Restaurant;

public record RestaurantAssessment(Restaurant restaurant, Assessment assessment, double distanceMeters) {

}
