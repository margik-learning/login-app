// Railway Infrastructure as Code for the login app (pathway section 4).
// Railway reads .railway/railway.ts. Preview with `railway config plan`, apply with `railway config apply`.
// Reference: https://docs.railway.com/infrastructure-as-code/reference  (checked 2026-12-17; TypeScript is
// generally available, Python and Go are beta). The older railway.json / railway.toml files ("Config as Code")
// are deprecated, and Railway stops reading them on 2027-01-01.
import { defineRailway, project, service, postgres } from "railway/iac";

export default defineRailway(() => {
  const db = postgres("postgres");

  // Values like ${{postgres.PGHOST}} are Railway variable references, filled in at deploy time. Check them with
  // `railway config plan`; if your CLI version rejects them, set these three variables in the dashboard instead.
  const shared = {
    SPRING_PROFILES_ACTIVE: "prod",
    // Railway's Postgres gives postgresql://user:pass@host:port/db; the JDBC driver needs the parts separately.
    SPRING_DATASOURCE_URL: "jdbc:postgresql://${{postgres.PGHOST}}:${{postgres.PGPORT}}/${{postgres.PGDATABASE}}",
    SPRING_DATASOURCE_USERNAME: "${{postgres.PGUSER}}",
    SPRING_DATASOURCE_PASSWORD: "${{postgres.PGPASSWORD}}",
  };

  const api = service("login-app-api", {
    build: { builder: "DOCKERFILE", dockerfilePath: "backend/Dockerfile", watchPatterns: ["backend/**"] },
    healthcheck: "/actuator/health/readiness",
    healthcheckTimeout: 120,
    env: { ...shared },
  });

  const worker = service("login-app-worker", {
    build: { builder: "DOCKERFILE", dockerfilePath: "backend/Dockerfile", watchPatterns: ["backend/**"] },
    env: { ...shared, APP_ROLE: "worker" },
  });

  // The nightly cleanup job: create it like the worker with APP_ROLE=cleanup, then set
  // Settings > Cron Schedule to "0 3 * * *" (UTC). The IaC reference does not list a cron option yet.
  const cleanup = service("login-app-cleanup", {
    build: { builder: "DOCKERFILE", dockerfilePath: "backend/Dockerfile", watchPatterns: ["backend/**"] },
    env: { ...shared, APP_ROLE: "cleanup" },
  });

  return project("login-app", { resources: [db, api, worker, cleanup] });
});
