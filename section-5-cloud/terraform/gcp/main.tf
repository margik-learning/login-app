# The login app on Google Cloud Run with Cloud SQL, as code. Run: terraform init, terraform plan, terraform apply.
# Destroy everything with: terraform destroy (deletion_protection must be set to false first).

terraform {
  required_version = ">= 1.9"
  required_providers {
    google = { source = "hashicorp/google", version = "~> 8.12" }
    random = { source = "hashicorp/random", version = "~> 3.9" }
  }
}

provider "google" {
  project = var.project_id
  region  = var.region
}

# 1. Turn on the services (APIs) this project uses.
resource "google_project_service" "apis" {
  for_each = toset(["run.googleapis.com", "artifactregistry.googleapis.com", "sqladmin.googleapis.com",
  "secretmanager.googleapis.com", "iam.googleapis.com"])
  service            = each.key
  disable_on_destroy = false
}

# 2. A private registry for the app's container image.
resource "google_artifact_registry_repository" "apps" {
  repository_id = "apps"
  location      = var.region
  format        = "DOCKER"
  depends_on    = [google_project_service.apis]
}

# 3. The app's own identity, with only the two permissions it needs.
resource "google_service_account" "login_app" {
  account_id   = "login-app-sa"
  display_name = "Login app (Cloud Run)"
}

resource "google_project_iam_member" "sql_client" {
  project = var.project_id
  role    = "roles/cloudsql.client"
  member  = "serviceAccount:${google_service_account.login_app.email}"
}

# 4. The database: the smallest shared-core Postgres, with daily backups.
resource "google_sql_database_instance" "db" {
  name                = "login-db"
  database_version    = "POSTGRES_17"
  region              = var.region
  deletion_protection = var.deletion_protection
  settings {
    edition           = "ENTERPRISE"
    tier              = "db-f1-micro"
    availability_type = "ZONAL"
    disk_size         = 10
    backup_configuration {
      enabled                        = true
      start_time                     = "03:00"
      point_in_time_recovery_enabled = true
    }
  }
  depends_on = [google_project_service.apis]
}

resource "google_sql_database" "app" {
  name     = "loginapp"
  instance = google_sql_database_instance.db.name
}

resource "random_password" "db" {
  length  = 32
  special = false
}

resource "google_sql_user" "app" {
  name     = "loginapp"
  instance = google_sql_database_instance.db.name
  password = random_password.db.result
}

# 5. The password lives in Secret Manager, and only the app's identity may read it.
resource "google_secret_manager_secret" "db_password" {
  secret_id = "db-password"
  replication {
    auto {}
  }
  depends_on = [google_project_service.apis]
}

resource "google_secret_manager_secret_version" "db_password" {
  secret      = google_secret_manager_secret.db_password.id
  secret_data = random_password.db.result
}

resource "google_secret_manager_secret_iam_member" "app_reads_password" {
  secret_id = google_secret_manager_secret.db_password.id
  role      = "roles/secretmanager.secretAccessor"
  member    = "serviceAccount:${google_service_account.login_app.email}"
}

# 6. The Cloud Run service itself.
resource "google_cloud_run_v2_service" "login_app" {
  name                = "login-app"
  location            = var.region
  deletion_protection = false
  ingress             = "INGRESS_TRAFFIC_ALL"

  template {
    service_account = google_service_account.login_app.email
    scaling {
      min_instance_count = 0
      max_instance_count = 1 # sessions live in memory: one instance until sessions move to the database
    }
    volumes {
      name = "cloudsql"
      cloud_sql_instance {
        instances = [google_sql_database_instance.db.connection_name]
      }
    }
    containers {
      image = var.image
      ports {
        container_port = 8080
      }
      resources {
        limits            = { cpu = "1", memory = "512Mi" }
        startup_cpu_boost = true
      }
      env {
        name  = "SPRING_PROFILES_ACTIVE"
        value = "prod"
      }
      env {
        name  = "SPRING_DATASOURCE_URL"
        value = "jdbc:postgresql:///loginapp?cloudSqlInstance=${google_sql_database_instance.db.connection_name}&socketFactory=com.google.cloud.sql.postgres.SocketFactory"
      }
      env {
        name  = "SPRING_DATASOURCE_USERNAME"
        value = google_sql_user.app.name
      }
      env {
        name = "SPRING_DATASOURCE_PASSWORD"
        value_source {
          secret_key_ref {
            secret  = google_secret_manager_secret.db_password.secret_id
            version = google_secret_manager_secret_version.db_password.version
          }
        }
      }
      env {
        name  = "APP_FRONTEND_ORIGIN"
        value = var.frontend_origin
      }
      env {
        name  = "APP_COOKIE_SAME_SITE"
        value = var.frontend_origin == "" ? "Lax" : "None"
      }
      volume_mounts {
        name       = "cloudsql"
        mount_path = "/cloudsql"
      }
      startup_probe {
        http_get {
          path = "/actuator/health/readiness"
        }
        initial_delay_seconds = 5
        period_seconds        = 5
        failure_threshold     = 24
      }
    }
  }
  depends_on = [google_secret_manager_secret_iam_member.app_reads_password, google_project_iam_member.sql_client]
}

# 7. A public website: anyone may call it. Login is checked by the app itself.
resource "google_cloud_run_v2_service_iam_member" "public" {
  name     = google_cloud_run_v2_service.login_app.name
  location = var.region
  role     = "roles/run.invoker"
  member   = "allUsers"
}
