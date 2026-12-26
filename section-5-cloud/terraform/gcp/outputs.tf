output "url" {
  description = "The address Cloud Run gave the app"
  value       = google_cloud_run_v2_service.login_app.uri
}

output "db_connection_name" {
  description = "Used in the JDBC URL: project:region:instance"
  value       = google_sql_database_instance.db.connection_name
}
