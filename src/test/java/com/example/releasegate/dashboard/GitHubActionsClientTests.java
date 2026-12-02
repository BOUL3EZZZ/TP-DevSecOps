package com.example.releasegate.dashboard;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GitHubActionsClientTests {

    private static final String RUNS_URL =
            "https://api.github.test/repos/BOUL3EZZZ/TP-DevSecOps/actions/workflows/ci.yml/runs?per_page=5";
    private static final String JOBS_URL =
            "https://api.github.test/repos/BOUL3EZZZ/TP-DevSecOps/actions/runs/42/jobs?per_page=100";

    @Test
    void loadsLatestWorkflowRunAndItsJobStatuses() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GitHubActionsClient client = new GitHubActionsClient(
                builder,
                "https://api.github.test",
                "BOUL3EZZZ/TP-DevSecOps",
                "ci.yml",
                "read-only-token");

        server.expect(requestTo(RUNS_URL))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer read-only-token"))
                .andRespond(withSuccess("""
                        {
                          "workflow_runs": [{
                            "id": 42,
                            "run_number": 7,
                            "name": "DevSecOps Release Gate",
                            "event": "push",
                            "head_branch": "main",
                            "status": "completed",
                            "conclusion": "success",
                            "created_at": "2026-12-01T10:00:00Z",
                            "updated_at": "2026-12-01T10:01:00Z",
                            "html_url": "https://github.com/BOUL3EZZZ/TP-DevSecOps/actions/runs/42"
                          }]
                        }
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo(JOBS_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {
                          "jobs": [{
                            "id": 9,
                            "name": "Tests",
                            "status": "completed",
                            "conclusion": "success",
                            "steps": [{
                              "number": 1,
                              "name": "Run tests",
                              "status": "completed",
                              "conclusion": "success"
                            }]
                          }]
                        }
                        """, MediaType.APPLICATION_JSON));

        DashboardData dashboard = client.loadDashboard();

        assertEquals("BOUL3EZZZ/TP-DevSecOps", dashboard.repository());
        assertEquals(7, dashboard.latestRun().runNumber());
        assertEquals("success", dashboard.latestRun().conclusion());
        assertEquals("Tests", dashboard.jobs().get(0).name());
        assertEquals("Run tests", dashboard.jobs().get(0).steps().get(0).name());
        server.verify();
    }

    @Test
    void returnsAnEmptyDashboardWhenTheWorkflowHasNoRuns() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GitHubActionsClient client = new GitHubActionsClient(
                builder, "https://api.github.test", "BOUL3EZZZ/TP-DevSecOps", "ci.yml", "");
        server.expect(requestTo(RUNS_URL))
                .andRespond(withSuccess("{\"workflow_runs\":[]}", MediaType.APPLICATION_JSON));

        DashboardData dashboard = client.loadDashboard();

        assertNull(dashboard.latestRun());
        assertEquals(0, dashboard.recentRuns().size());
        assertEquals(0, dashboard.jobs().size());
        server.verify();
    }

    @Test
    void reportsGitHubAuthorizationOrRateLimitErrors() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GitHubActionsClient client = new GitHubActionsClient(
                builder, "https://api.github.test", "BOUL3EZZZ/TP-DevSecOps", "ci.yml", "");
        server.expect(requestTo(RUNS_URL))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        GitHubApiException exception = assertThrows(GitHubApiException.class, client::loadDashboard);

        assertEquals(
                "GitHub API returned HTTP 403. Check repository access, the read-only token, or the API rate limit.",
                exception.getMessage());
        server.verify();
    }
}
