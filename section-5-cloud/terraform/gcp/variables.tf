variable "project_id" {
  description = "Your Google Cloud project ID, for example login-app-123456"
  type        = string
}

variable "region" {
  description = "Where everything runs, for example europe-west1"
  type        = string
  default     = "europe-west1"
}

variable "image" {
  description = "Full image address, for example europe-west1-docker.pkg.dev/PROJECT/apps/login-app:v1"
  type        = string
}

variable "frontend_origin" {
  description = "Where the frontend lives, for example https://my-login.netlify.app. Empty if same origin."
  type        = string
  default     = ""
}

variable "deletion_protection" {
  description = "Stops terraform destroy from deleting the database by accident. Set false before destroying."
  type        = bool
  default     = true
}
