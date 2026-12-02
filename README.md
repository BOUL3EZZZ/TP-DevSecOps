# Democyber Release Gate Dashboard

## What this project does

This project is a small dashboard for the `BOUL3EZZZ/TP-DevSecOps` GitHub repository. It shows recent GitHub Actions runs, the latest run, and the status of its jobs and steps.

The Spring Boot application reads this information from the GitHub REST API. GitHub Actions runs the checks: Maven tests, Gitleaks secret scanning, and a Trivy container scan. The release gate blocks publishing if a required check fails. After a successful push to `main`, the workflow publishes the same scanned image to Docker Hub as `democyber`.

Tools used: Java, Spring Boot, Maven, GitHub Actions, Gitleaks, Trivy, Docker, and Docker Hub. SonarCloud is optional. Prometheus and Grafana are available for optional monitoring.

## Open the project

You need Git, JDK 17 or newer, Maven 3.6.3 or newer, and internet access. Docker is needed only for the optional Docker and monitoring steps.

Clone the repository and enter its folder:

```shell
git clone https://github.com/BOUL3EZZZ/TP-DevSecOps.git
cd TP-DevSecOps
```

Run the tests:

```shell
mvn -B clean verify
```

Start the dashboard:

```shell
mvn spring-boot:run
```

Open <http://localhost:8080/> in your browser. The default configuration uses this public GitHub repository, so no GitHub token is needed. Stop the application with `Ctrl+C`.

## Optional: run with Docker

Stop the Maven application first if it is using port 8080. Build and run the local image:

```shell
docker build -t democyber:local .
docker run --rm -p 8080:8080 democyber:local
```

Open <http://localhost:8080/>. To run the image published on Docker Hub, replace `YOUR_DOCKERHUB_USERNAME` with your Docker Hub username:

```shell
docker pull YOUR_DOCKERHUB_USERNAME/democyber:latest
docker run --rm -p 8080:8080 YOUR_DOCKERHUB_USERNAME/democyber:latest
```

## Optional: monitoring

Keep the application running. In another terminal, start Prometheus and Grafana:

```shell
docker compose -f Monitoring/docker-compose.yml up -d
```

- Prometheus: <http://localhost:9090/>
- Grafana: <http://localhost:3001/> (demo login: `admin` / `admin`)
- Application health: <http://localhost:8080/actuator/health>
- Application metrics: <http://localhost:8080/actuator/prometheus>

Stop the monitoring services:

```shell
docker compose -f Monitoring/docker-compose.yml down
```

## What to show during the presentation

1. **Dashboard:** Open <http://localhost:8080/> and show the latest run and its jobs.
   - Say: "The dashboard gets live workflow information from the GitHub API."
2. **GitHub Actions:** Open the successful workflow run and show the tests, secret scan, image scan, and release gate.
   - Say: "The release gate allows publishing only when the required checks pass."
3. **Docker Hub:** Show the `democyber` repository and its `latest` and commit-SHA tags.
   - Say: "The workflow publishes the same container image that passed the Trivy scan, after a successful push to `main`."
4. **Optional monitoring:** Show the Prometheus target and Grafana dashboard.
   - Say: "Prometheus collects application metrics, and Grafana displays them."

Docker Hub publishing requires the GitHub Actions secrets `DOCKERHUB_USERNAME` and `DOCKERHUB_TOKEN`. SonarCloud can be enabled with `SONAR_ORGANIZATION`, `SONAR_PROJECT_KEY`, and `SONAR_TOKEN`; it is optional.
