package com.example.releasegate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.releasegate.dashboard.DashboardData;
import com.example.releasegate.dashboard.GitHubActionsClient;
import com.example.releasegate.dashboard.GitHubApiException;

@SpringBootTest
@AutoConfigureMockMvc
class ReleaseGateApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GitHubActionsClient githubActionsClient;

    @Test
    void homePageForwardsToTheStaticDashboard() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("index.html"));
    }

    @Test
    void staticDashboardResourceLoads() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("DevSecOps Release Gate")));
    }

    @Test
    void healthEndpointReportsApplicationIsUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")));
    }

    @Test
    void dashboardEndpointReturnsLiveRunSummary() throws Exception {
        DashboardData.RunSummary latestRun = new DashboardData.RunSummary(
                42,
                7,
                "DevSecOps Release Gate",
                "main",
                "push",
                "completed",
                "success",
                "2026-12-01T10:00:00Z",
                "2026-12-01T10:01:00Z",
                "https://github.com/BOUL3EZZZ/TP-DevSecOps/actions/runs/42");
        DashboardData data = new DashboardData(
                "BOUL3EZZZ/TP-DevSecOps",
                "ci.yml",
                latestRun,
                java.util.List.of(latestRun),
                java.util.List.of(new DashboardData.JobSummary(
                        9,
                        "Tests",
                        "completed",
                        "success",
                        java.util.List.of())));
        when(githubActionsClient.loadDashboard()).thenReturn(data);

        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.repository", is("BOUL3EZZZ/TP-DevSecOps")))
                .andExpect(jsonPath("$.latestRun.conclusion", is("success")))
                .andExpect(jsonPath("$.jobs[0].name", is("Tests")));
    }

    @Test
    void dashboardEndpointSurfacesGitHubApiErrors() throws Exception {
        when(githubActionsClient.loadDashboard())
                .thenThrow(new GitHubApiException("GitHub API request failed."));

        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.title", is("GitHub Actions unavailable")))
                .andExpect(jsonPath("$.detail", is("GitHub API request failed.")));
    }
}
