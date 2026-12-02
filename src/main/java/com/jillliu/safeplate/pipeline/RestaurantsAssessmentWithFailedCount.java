package com.jillliu.safeplate.pipeline;

import java.util.List;

import com.jillliu.safeplate.assess.RestaurantAssessment;

public record RestaurantsAssessmentWithFailedCount(List<RestaurantAssessment> ranked, int failedCount) {

}
