package xyz.zlatanov.frakkintoasters.backend.statistics;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * The whole site's statistics, for anyone logged in. A user's are on his page ({@code ProfileController}).
 */
@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
public class StatisticsController {

    private final StatisticsStore statistics;

    @GetMapping
    public JsonNode site() {
        return statistics.ofSite();
    }
}
