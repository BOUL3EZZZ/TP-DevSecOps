package com.example.releasegate.dashboard;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {

    private final GitHubActionsClient githubActionsClient;

    public DashboardController(GitHubActionsClient githubActionsClient) {
        this.githubActionsClient = githubActionsClient;
    }

    @GetMapping("/api/dashboard")
    public DashboardData dashboard() {
        return githubActionsClient.loadDashboard();
    }

    @ExceptionHandler(GitHubApiException.class)
    public ResponseEntity<ProblemDetail> handleGitHubApiException(GitHubApiException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, exception.getMessage());
        problem.setTitle("GitHub Actions unavailable");
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(problem);
    }
}
