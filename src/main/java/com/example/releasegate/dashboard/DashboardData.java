package com.example.releasegate.dashboard;

import java.util.List;

public record DashboardData(
        String repository,
        String workflowFile,
        RunSummary latestRun,
        List<RunSummary> recentRuns,
        List<JobSummary> jobs) {

    public DashboardData {
        recentRuns = List.copyOf(recentRuns);
        jobs = List.copyOf(jobs);
    }

    public record RunSummary(
            long id,
            int runNumber,
            String name,
            String branch,
            String event,
            String status,
            String conclusion,
            String createdAt,
            String updatedAt,
            String url) {
    }

    public record JobSummary(
            long id,
            String name,
            String status,
            String conclusion,
            List<StepSummary> steps) {

        public JobSummary {
            steps = List.copyOf(steps);
        }
    }

    public record StepSummary(
            int number,
            String name,
            String status,
            String conclusion) {
    }
}
