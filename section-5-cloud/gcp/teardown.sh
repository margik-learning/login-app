#!/bin/bash
# Stop every charge from the login app on Google Cloud. The simplest way is the last line: delete the project.
set -euo pipefail
REGION=europe-west1
gcloud run services delete login-app --region="$REGION" --quiet
gcloud sql instances delete login-db --quiet            # also deletes its automatic backups
gcloud artifacts repositories delete apps --location="$REGION" --quiet
gcloud secrets delete db-password --quiet
gcloud iam service-accounts delete "login-app-sa@$(gcloud config get-value project).iam.gserviceaccount.com" --quiet
gcloud compute addresses list                            # any reserved IP left? delete it too
# Or, all at once (the project is shut down now and deleted after 30 days):
# gcloud projects delete "$(gcloud config get-value project)"
