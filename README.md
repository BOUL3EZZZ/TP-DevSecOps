# DevSecOps Release Gate

Democyber has evolved into a small release-readiness dashboard. It reads the latest GitHub Actions run for this repository and shows the release gate, job/step results, and recent runs. The pipeline blocks the gate when tests, the secret scan, or the container scan fail.

## Requirements

- JDK 17 or newer and Apache Maven 3.6.3 or newer to run and test locally.
- Docker Desktop on Windows/macOS, or Docker Engine with the Compose plugin on Linux, to build and run the container or monitoring stack.
- Network access to the GitHub REST API.

For a public repository, the dashboard works without a token. For a private repository, use a fine-grained GitHub token with read-only **Actions** permission (and repository metadata read access). Never commit the token.

## Clone the project

```shell
git clone https://github.com/BOUL3EZZZ/TP-DevSecOps.git
cd TP-DevSecOps
```

Or download the repository ZIP from GitHub, extract it, and open a terminal in the extracted project folder.

## Run locally

Run the tests and package the application:

```shell
mvn -B clean verify
```

Start the dashboard:

```shell
mvn spring-boot:run
```

Open <http://localhost:8080/>. The dashboard reads `BOUL3EZZZ/TP-DevSecOps` and workflow file `ci.yml` by default. It queries GitHub when the page loads or when **Refresh** is clicked.

To select another repository or workflow:

PowerShell:

```powershell
$env:GITHUB_REPOSITORY = "owner/repository"
$env:GITHUB_WORKFLOW_FILE = "ci.yml"
$env:GITHUB_TOKEN = "your-read-only-token"
mvn spring-boot:run
```

macOS/Linux:

```shell
export GITHUB_REPOSITORY="owner/repository"
export GITHUB_WORKFLOW_FILE="ci.yml"
export GITHUB_TOKEN="your-read-only-token"
mvn spring-boot:run
```

For the public default repository, omit `GITHUB_TOKEN`. Stop the application with `Ctrl+C`.

## Run in Docker

Build the image:

```shell
docker build -t devsecops-release-gate:local .
```

Run it:

```shell
docker run --rm --name release-gate -p 8080:8080 devsecops-release-gate:local
```

The container uses the public repository by default and does not need host Java or Maven installed. For a private repository, pass `GITHUB_REPOSITORY` and `GITHUB_TOKEN` as environment variables to the container; do not put tokens in the Dockerfile or image.

## Pipeline and release gate

The GitHub Actions workflow runs separate jobs for:

1. Maven tests and packaging.
2. Gitleaks secret scanning.
3. Building the container once and scanning that image with Trivy.
4. SonarCloud analysis, when its repository secrets are configured.
5. A release-gate job that blocks success if tests, Gitleaks, or Trivy fail.
6. Publishing the same scanned image to Docker Hub after all checks pass on `main`.

To publish images, use your existing Docker Hub repository named `democyber` (under the same account as `DOCKERHUB_USERNAME`) and add these GitHub Actions repository secrets:

- `DOCKERHUB_USERNAME`: your Docker Hub username.
- `DOCKERHUB_TOKEN`: a Docker Hub access token.

The workflow publishes both the commit SHA tag and `latest` only after a push to `main` passes the release gate. Pull requests do not publish images. Configure these repository secrets to enable SonarCloud: `SONAR_ORGANIZATION`, `SONAR_PROJECT_KEY`, and `SONAR_TOKEN`. SonarCloud is optional; the required checks still gate a release when it is not configured. The workflow publishes a container image but does not deploy or run the application.

The dashboard only reads workflow status and job/step names from GitHub; it does not display secret values or scan arbitrary repositories. GitHub’s unauthenticated API rate limit applies when no token is configured.

## Monitoring

Start the application first. Then, from the project root, run:

```shell
docker compose -f Monitoring/docker-compose.yml up -d
```

- Prometheus: <http://localhost:9090/>
- Grafana: <http://localhost:3001/> (demo login: `admin` / `admin`)
- Application health: <http://localhost:8080/actuator/health>
- Prometheus metrics: <http://localhost:8080/actuator/prometheus>

Check **Status → Targets** in Prometheus and confirm the `TP-DevSecOps` target is **UP**. Stop the monitoring services with:

```shell
docker compose -f Monitoring/docker-compose.yml down
```

The default Grafana credentials are for local demonstration only.
