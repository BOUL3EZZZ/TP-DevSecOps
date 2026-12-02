const refreshButton = document.querySelector("#refresh-button");
const notice = document.querySelector("#notice");
const gateIndicator = document.querySelector("#gate-indicator");
const gateStatus = document.querySelector("#gate-status");
const gateDetail = document.querySelector("#gate-detail");
const checksList = document.querySelector("#checks-list");
const historyBody = document.querySelector("#history-body");

function getStatus(status, conclusion) {
  return (conclusion || status || "unknown").toLowerCase();
}

function statusClass(status) {
  if (status === "success") return "success";
  if (["failure", "cancelled", "timed_out", "action_required"].includes(status)) return "failure";
  if (["queued", "in_progress", "waiting", "pending"].includes(status)) return "running";
  return "pending";
}

function statusLabel(status, conclusion) {
  const value = getStatus(status, conclusion);
  return value.replaceAll("_", " ");
}

function formatTime(value) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? "—" : date.toLocaleString();
}

function setNotice(message, isError = false) {
  notice.textContent = message;
  notice.classList.toggle("error", isError);
}

function setGate(run) {
  const result = getStatus(run.status, run.conclusion);
  const stateClass = statusClass(result);
  gateIndicator.className = `status-indicator ${stateClass}`;

  if (result === "success") {
    gateStatus.textContent = "READY";
    gateDetail.textContent = "All required release checks passed.";
  } else if (stateClass === "failure") {
    gateStatus.textContent = "BLOCKED";
    gateDetail.textContent = "One or more release checks did not pass.";
  } else {
    gateStatus.textContent = "IN PROGRESS";
    gateDetail.textContent = "The latest workflow run has not completed.";
  }

  document.querySelector("#run-number").textContent = `#${run.runNumber}`;
  document.querySelector("#run-meta").textContent = `${run.name} · ${run.branch} · ${run.event}`;
  document.querySelector("#last-updated").textContent = `Updated ${formatTime(run.updatedAt)}`;
}

function createCheckRow(name, status, conclusion) {
  const row = document.createElement("div");
  row.className = "check-row";

  const checkName = document.createElement("span");
  checkName.className = "check-name";
  checkName.textContent = name;

  const checkStatus = document.createElement("span");
  const value = getStatus(status, conclusion);
  checkStatus.className = `check-status ${statusClass(value)}`;
  checkStatus.textContent = statusLabel(status, conclusion);

  row.append(checkName, checkStatus);
  return row;
}

function renderChecks(jobs) {
  checksList.replaceChildren();
  document.querySelector("#check-count").textContent = `${jobs.length} checks`;

  if (jobs.length === 0) {
    const empty = document.createElement("p");
    empty.className = "muted";
    empty.textContent = "No job details are available for this run.";
    checksList.append(empty);
    return;
  }

  for (const job of jobs) {
    checksList.append(createCheckRow(job.name, job.status, job.conclusion));
    for (const step of job.steps || []) {
      checksList.append(createCheckRow(`↳ ${step.name}`, step.status, step.conclusion));
    }
  }
}

function runLink(run, repository) {
  const link = document.createElement("a");
  link.className = "run-link";
  link.textContent = `#${run.runNumber} ${run.name}`;

  const parts = repository.split("/");
  if (parts.length === 2 && Number.isInteger(Number(run.id))) {
    link.href = `https://github.com/${encodeURIComponent(parts[0])}/${encodeURIComponent(parts[1])}/actions/runs/${encodeURIComponent(run.id)}`;
    link.target = "_blank";
    link.rel = "noopener noreferrer";
  } else {
    link.removeAttribute("href");
  }

  return link;
}

function renderHistory(runs, repository) {
  historyBody.replaceChildren();
  if (runs.length === 0) {
    const row = document.createElement("tr");
    const cell = document.createElement("td");
    cell.className = "empty-row";
    cell.colSpan = 5;
    cell.textContent = "No workflow runs found yet.";
    row.append(cell);
    historyBody.append(row);
    return;
  }

  for (const run of runs) {
    const row = document.createElement("tr");
    const runCell = document.createElement("td");
    runCell.append(runLink(run, repository));

    const branchCell = document.createElement("td");
    branchCell.textContent = run.branch || "—";

    const eventCell = document.createElement("td");
    eventCell.textContent = run.event || "—";

    const statusCell = document.createElement("td");
    const value = getStatus(run.status, run.conclusion);
    const status = document.createElement("span");
    status.className = `run-status ${statusClass(value)}`;
    status.textContent = statusLabel(run.status, run.conclusion);
    statusCell.append(status);

    const createdCell = document.createElement("td");
    createdCell.textContent = formatTime(run.createdAt);

    row.append(runCell, branchCell, eventCell, statusCell, createdCell);
    historyBody.append(row);
  }
}

async function loadDashboard() {
  refreshButton.disabled = true;
  setNotice("Connecting to GitHub Actions…");

  try {
    const response = await fetch("/api/dashboard", {
      headers: { Accept: "application/json" },
      cache: "no-store",
    });
    const data = await response.json();

    if (!response.ok) {
      throw new Error(data.detail || "Could not load workflow data.");
    }

    document.querySelector("#repository").textContent = data.repository;
    renderHistory(data.recentRuns, data.repository);

    if (!data.latestRun) {
      gateIndicator.className = "status-indicator pending";
      gateStatus.textContent = "NO RUNS";
      gateDetail.textContent = `Run ${data.workflowFile} on GitHub Actions to populate this dashboard.`;
      document.querySelector("#run-number").textContent = "—";
      document.querySelector("#run-meta").textContent = "No workflow runs found";
      document.querySelector("#last-updated").textContent = "Last updated: —";
      renderChecks([]);
    } else {
      setGate(data.latestRun);
      renderChecks(data.jobs);
    }

    setNotice(`Connected to ${data.repository} · workflow ${data.workflowFile}`);
  } catch (error) {
    setNotice(error.message, true);
    gateIndicator.className = "status-indicator failure";
    gateStatus.textContent = "DATA UNAVAILABLE";
    gateDetail.textContent = "The dashboard could not retrieve workflow status.";
  } finally {
    refreshButton.disabled = false;
  }
}

refreshButton.addEventListener("click", loadDashboard);
loadDashboard();
