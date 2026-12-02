package com.example.releasegate.dashboard;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class GitHubActionsClient {

    private static final int RUN_LIMIT = 5;
    private static final int JOB_LIMIT = 100;

    private final RestClient restClient;
    private final String repository;
    private final String owner;
    private final String repositoryName;
    private final String workflowFile;

    public GitHubActionsClient(
            RestClient.Builder restClientBuilder,
            @Value("${github.api-url}") String apiUrl,
            @Value("${github.repository}") String repository,
            @Value("${github.workflow-file}") String workflowFile,
            @Value("${github.token:}") String token) {
        String[] repositoryParts = repository.split("/", -1);
        if (repositoryParts.length != 2
                || !StringUtils.hasText(repositoryParts[0])
                || !StringUtils.hasText(repositoryParts[1])) {
            throw new IllegalArgumentException("github.repository must use the owner/repository format.");
        }
        if (!StringUtils.hasText(workflowFile) || !workflowFile.matches("[A-Za-z0-9._-]+")) {
            throw new IllegalArgumentException("github.workflow-file must be a workflow filename.");
        }

        this.repository = repository;
        this.owner = repositoryParts[0];
        this.repositoryName = repositoryParts[1];
        this.workflowFile = workflowFile;

        this.restClient = restClientBuilder
                .baseUrl(apiUrl)
                .defaultHeaders(headers -> {
                    headers.set(HttpHeaders.ACCEPT, "application/vnd.github+json");
                    headers.set("X-GitHub-Api-Version", "2022-11-28");
                    if (StringUtils.hasText(token)) {
                        headers.setBearerAuth(token);
                    }
                })
                .build();
    }

    public DashboardData loadDashboard() {
        try {
            WorkflowRunsResponse runsResponse = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .pathSegment("repos", owner, repositoryName, "actions", "workflows", workflowFile, "runs")
                            .queryParam("per_page", RUN_LIMIT)
                            .build())
                    .retrieve()
                    .body(WorkflowRunsResponse.class);
            if (runsResponse == null || runsResponse.workflowRuns() == null) {
                throw new GitHubApiException("GitHub returned an invalid workflow-runs response.");
            }

            List<WorkflowRun> runs = runsResponse.workflowRuns();
            if (runs.isEmpty()) {
                return new DashboardData(repository, workflowFile, null, List.of(), List.of());
            }

            WorkflowRun latestRun = runs.get(0);
            JobsResponse jobsResponse = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .pathSegment("repos", owner, repositoryName, "actions", "runs",
                                    Long.toString(latestRun.id()), "jobs")
                            .queryParam("per_page", JOB_LIMIT)
                            .build())
                    .retrieve()
                    .body(JobsResponse.class);
            if (jobsResponse == null || jobsResponse.jobs() == null) {
                throw new GitHubApiException("GitHub returned an invalid workflow-jobs response.");
            }

            return new DashboardData(
                    repository,
                    workflowFile,
                    toRunSummary(latestRun),
                    runs.stream().map(GitHubActionsClient::toRunSummary).toList(),
                    jobsResponse.jobs().stream().map(GitHubActionsClient::toJobSummary).toList());
        } catch (RestClientResponseException exception) {
            throw new GitHubApiException(
                    "GitHub API returned HTTP " + exception.getStatusCode().value()
                            + ". Check repository access, the read-only token, or the API rate limit.",
                    exception);
        } catch (ResourceAccessException exception) {
            throw new GitHubApiException("Could not reach the GitHub API. Check network connectivity.", exception);
        } catch (RestClientException exception) {
            throw new GitHubApiException("Could not read the GitHub Actions response.", exception);
        }
    }

    private static DashboardData.RunSummary toRunSummary(WorkflowRun run) {
        return new DashboardData.RunSummary(
                run.id(),
                run.runNumber(),
                run.name(),
                run.branch(),
                run.event(),
                run.status(),
                run.conclusion(),
                run.createdAt(),
                run.updatedAt(),
                run.url());
    }

    private static DashboardData.JobSummary toJobSummary(WorkflowJob job) {
        List<DashboardData.StepSummary> steps = Objects.requireNonNullElse(job.steps(), List.<WorkflowStep>of())
                .stream()
                .map(step -> new DashboardData.StepSummary(
                        step.number(),
                        step.name(),
                        step.status(),
                        step.conclusion()))
                .toList();
        return new DashboardData.JobSummary(job.id(), job.name(), job.status(), job.conclusion(), steps);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WorkflowRunsResponse(
            @JsonProperty("workflow_runs") List<WorkflowRun> workflowRuns) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WorkflowRun(
            long id,
            @JsonProperty("run_number") int runNumber,
            String name,
            String event,
            @JsonProperty("head_branch") String branch,
            String status,
            String conclusion,
            @JsonProperty("created_at") String createdAt,
            @JsonProperty("updated_at") String updatedAt,
            @JsonProperty("html_url") String url) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record JobsResponse(List<WorkflowJob> jobs) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WorkflowJob(
            long id,
            String name,
            String status,
            String conclusion,
            List<WorkflowStep> steps) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record WorkflowStep(
            int number,
            String name,
            String status,
            String conclusion) {
    }
}
