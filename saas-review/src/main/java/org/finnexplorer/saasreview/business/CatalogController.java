package org.finnexplorer.saasreview.business;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Public reads of the subscription plans. Ratings are added with reviews. */
@RestController
@RequiredArgsConstructor
public class CatalogController {

    private final BusinessRepository businesses;

    record PlanSummary(UUID id, String name) {}

    record ServiceResponse(String name, List<PlanSummary> plans) {}

    record PlanResponse(UUID id, String service, String name, List<String> attributes) {}

    @GetMapping("/services")
    List<ServiceResponse> services() {
        // LinkedHashMap keeps the order of the query.
        Map<String, List<PlanSummary>> plansByService =
                businesses.findAllPlans().stream()
                        .collect(
                                Collectors.groupingBy(
                                        plan -> plan.getBrand().getName(),
                                        LinkedHashMap::new,
                                        Collectors.mapping(
                                                plan ->
                                                        new PlanSummary(
                                                                plan.getId(), plan.getName()),
                                                Collectors.toList())));
        return plansByService.entrySet().stream()
                .map(entry -> new ServiceResponse(entry.getKey(), entry.getValue()))
                .toList();
    }

    @GetMapping("/plans/{id}")
    PlanResponse plan(@PathVariable UUID id) {
        Business plan =
                businesses
                        .findPlan(id)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        List<String> attributes =
                plan.getBusinessType().getAttributes().stream()
                        .map(BusinessAttribute::getAttributeName)
                        .sorted()
                        .toList();
        return new PlanResponse(
                plan.getId(), plan.getBrand().getName(), plan.getName(), attributes);
    }
}
