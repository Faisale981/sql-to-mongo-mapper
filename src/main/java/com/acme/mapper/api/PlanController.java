package com.acme.mapper.api;

import com.acme.mapper.plan.MappingPlan;
import com.acme.mapper.plan.PlanService;
import com.acme.mapper.plan.StoredPlan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP endpoints for the plan lifecycle. Secure them with Spring Security before exposing the
 * service: use separate roles for analysts, approvers and operators.
 */
@RestController
@RequestMapping("/api/v1")
public class PlanController {

    private final PlanService service;

    /**
     * Creates the controller.
     *
     * @param service plan lifecycle service
     */
    public PlanController(PlanService service) {
        this.service = service;
    }

    /**
     * Request body of {@code POST /analysis}.
     *
     * @param businessNotes optional free text for the AI, such as the screens that matter most
     */
    public record AnalysisRequest(String businessNotes) {
    }

    /**
     * Request body of {@code POST /plans/{id}/approve}.
     *
     * @param approver name of the approving person
     * @param comment  optional comment
     */
    public record ApprovalRequest(@NotBlank String approver, String comment) {
    }

    /**
     * Introspects and profiles the schema, asks the AI for a plan and stores it as a draft.
     *
     * @param request optional business notes
     * @return the stored draft plan
     */
    @PostMapping("/analysis")
    @ResponseStatus(HttpStatus.CREATED)
    public StoredPlan analyze(@RequestBody(required = false) AnalysisRequest request) {
        return service.analyze(request == null ? null : request.businessNotes());
    }

    /**
     * Lists the stored plans of the configured schema, newest version first.
     *
     * @return stored plans
     */
    @GetMapping("/plans")
    public List<StoredPlan> list() {
        return service.list();
    }

    /**
     * Returns one plan with its rationale, validation errors and results.
     *
     * @param id plan id
     * @return the plan
     */
    @GetMapping("/plans/{id}")
    public StoredPlan get(@PathVariable String id) {
        return service.get(id);
    }

    /**
     * Saves an edited plan as a new version.
     *
     * @param id   plan being edited
     * @param plan the edited plan
     * @return the new draft version
     */
    @PutMapping("/plans/{id}")
    public StoredPlan update(@PathVariable String id, @RequestBody MappingPlan plan) {
        return service.update(id, plan);
    }

    /**
     * Submits a draft for review.
     *
     * @param id plan id
     * @return the updated plan
     */
    @PostMapping("/plans/{id}/submit")
    public StoredPlan submit(@PathVariable String id) {
        return service.submit(id);
    }

    /**
     * Approves a plan.
     *
     * @param id      plan id
     * @param request approver and comment
     * @return the approved plan
     */
    @PostMapping("/plans/{id}/approve")
    public StoredPlan approve(@PathVariable String id, @Valid @RequestBody ApprovalRequest request) {
        return service.approve(id, request.approver(), request.comment());
    }

    /**
     * Creates the collections, validators in MongoDB.
     *
     * @param id plan id
     * @return the updated plan
     */
    @PostMapping("/plans/{id}/apply")
    public StoredPlan apply(@PathVariable String id) {
        return service.apply(id);
    }

    /**
     * Copies the data and builds the indexes.
     *
     * @param id plan id
     * @return the updated plan with migration results
     */
    @PostMapping("/plans/{id}/migrate")
    public StoredPlan migrate(@PathVariable String id) {
        return service.migrate(id);
    }

    /**
     * Runs the verification checks.
     *
     * @param id plan id
     * @return the updated plan with verification reports
     */
    @PostMapping("/plans/{id}/verify")
    public StoredPlan verify(@PathVariable String id) {
        return service.verify(id);
    }
}
