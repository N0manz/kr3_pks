package ru.mirea.legalcrm.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mirea.legalcrm.dto.AnalyticsDtos.AnalyticsResponse;
import ru.mirea.legalcrm.service.AnalyticsService;

@RestController
@RequestMapping("/api/analytics")
@Tag(name = "Аналитика")
public class AnalyticsController {
    private final AnalyticsService analytics;

    public AnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('VIEWER','MANAGER','ADMIN')")
    public AnalyticsResponse summary() {
        return analytics.summary();
    }
}
