package com.jillliu.safeplate.web;

import java.io.IOException;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.jillliu.safeplate.pipeline.Orchestrator;
import com.jillliu.safeplate.pipeline.RestaurantsAssessmentWithFailedCount;
import com.jillliu.safeplate.places.LatLng;

@RestController
public class SearchController {
    private static final String QUERY = "gluten free food";
    private static final double RADIUS_METERS = 1000;

    private final Orchestrator orchestrator;

    public SearchController(Orchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @GetMapping("/api/search")
    public RestaurantsAssessmentWithFailedCount search(@RequestParam("lat") double lat, @RequestParam("lng") double lng)
            throws IOException, InterruptedException {
        return orchestrator.search(QUERY, new LatLng(lat, lng), RADIUS_METERS);
    }

}
