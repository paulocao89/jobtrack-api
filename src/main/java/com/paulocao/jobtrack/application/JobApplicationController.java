package com.paulocao.jobtrack.application;

import com.paulocao.jobtrack.application.ApplicationDtos.JobApplicationRequest;
import com.paulocao.jobtrack.application.ApplicationDtos.JobApplicationResponse;
import com.paulocao.jobtrack.application.ApplicationDtos.StatsResponse;
import com.paulocao.jobtrack.application.ApplicationDtos.StatusUpdateRequest;
import com.paulocao.jobtrack.common.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

/**
 * REST endpoints for job applications. Every method gets the logged-in user
 * from the JWT ("sub" claim), so users only ever see their own data.
 */
@RestController
@RequestMapping("/api/applications")
@Tag(name = "Applications", description = "Create, track, and analyze your job applications")
@SecurityRequirement(name = "bearerAuth")
public class JobApplicationController {

    private final JobApplicationService service;

    public JobApplicationController(JobApplicationService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List your applications (filter by status/company, paginate with ?page=&size=&sort=)")
    public PageResponse<JobApplicationResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ApplicationStatus status,
            @RequestParam(required = false) @Parameter(description = "Case-insensitive partial match") String company,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.list(jwt.getSubject(), status, company, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one application")
    public JobApplicationResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.get(jwt.getSubject(), id);
    }

    @PostMapping
    @Operation(summary = "Add an application")
    public ResponseEntity<JobApplicationResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                         @Valid @RequestBody JobApplicationRequest request) {
        JobApplicationResponse created = service.create(jwt.getSubject(), request);
        // 201 Created + a Location header pointing at the new resource: standard REST practice.
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Replace an application's details")
    public JobApplicationResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                         @Valid @RequestBody JobApplicationRequest request) {
        return service.update(jwt.getSubject(), id, request);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Move an application to a new stage")
    public JobApplicationResponse updateStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                               @Valid @RequestBody StatusUpdateRequest request) {
        return service.updateStatus(jwt.getSubject(), id, request.status());
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an application")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.delete(jwt.getSubject(), id);
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    @GetMapping("/stats")
    @Operation(summary = "Counts per status plus response and interview rates")
    public StatsResponse stats(@AuthenticationPrincipal Jwt jwt) {
        return service.stats(jwt.getSubject());
    }
}
