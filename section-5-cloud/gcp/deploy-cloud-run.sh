#!/bin/bash
# The login app on Google Cloud Run + Cloud SQL, one command at a time.
# Run the lines one by one the first time, reading what each prints. Replace the three values below.
set -euo pipefail
PROJECT=login-app-123456          # your project ID (not its name)
REGION=europe-west1               # pick one region and use it everywhere
FRONTEND=https://my-login.netlify.app

# 0. Point gcloud at your project and turn on the services this app uses
gcloud config set project "$PROJECT"
gcloud services enable run.googleapis.com artifactregistry.googleapis.com sqladmin.googleapis.com \
  secretmanager.googleapis.com iam.googleapis.com

# 1. A private registry, then build and push the image from the app's backend folder
gcloud artifacts repositories create apps --repository-format=docker --location="$REGION"
gcloud auth configure-docker "$REGION-docker.pkg.dev"
IMAGE="$REGION-docker.pkg.dev/$PROJECT/apps/login-app:v1"
docker build --platform linux/amd64 --build-arg MAVEN_PROFILES=gcp -t "$IMAGE" backend/   # gcp adds the Cloud SQL connector
docker push "$IMAGE"

# 2. The database (about 5 to 10 minutes to create)
gcloud sql instances create login-db --database-version=POSTGRES_17 --edition=ENTERPRISE \
  --tier=db-f1-micro --region="$REGION" --storage-size=10 \
  --backup-start-time=03:00 --enable-point-in-time-recovery
gcloud sql databases create loginapp --instance=login-db
DB_PASS=$(openssl rand -base64 24 | tr -d '/+=')
gcloud sql users create loginapp --instance=login-db --password="$DB_PASS"
CONN=$(gcloud sql instances describe login-db --format='value(connectionName)')   # project:region:instance

# 3. The password goes into Secret Manager, never into the image or the env var list
printf '%s' "$DB_PASS" | gcloud secrets create db-password --data-file=-
unset DB_PASS

# 4. The app's own identity, allowed to do exactly two things
gcloud iam service-accounts create login-app-sa --display-name="Login app"
SA="login-app-sa@$PROJECT.iam.gserviceaccount.com"
gcloud projects add-iam-policy-binding "$PROJECT" --member="serviceAccount:$SA" --role=roles/cloudsql.client
gcloud secrets add-iam-policy-binding db-password --member="serviceAccount:$SA" \
  --role=roles/secretmanager.secretAccessor

# 5. Deploy. max-instances=1 because sessions live in memory (see the Cloud Run topic)
gcloud run deploy login-app --image="$IMAGE" --region="$REGION" \
  --service-account="$SA" --add-cloudsql-instances="$CONN" \
  --set-env-vars="SPRING_PROFILES_ACTIVE=prod,SPRING_DATASOURCE_USERNAME=loginapp,APP_FRONTEND_ORIGIN=$FRONTEND,APP_COOKIE_SAME_SITE=None,SPRING_DATASOURCE_URL=jdbc:postgresql:///loginapp?cloudSqlInstance=$CONN&socketFactory=com.google.cloud.sql.postgres.SocketFactory" \
  --set-secrets="SPRING_DATASOURCE_PASSWORD=db-password:1" \
  --cpu=1 --memory=512Mi --cpu-boost --min-instances=0 --max-instances=1 \
  --allow-unauthenticated

# 6. Look at it
gcloud run services describe login-app --region="$REGION" --format='value(status.url)'
gcloud logging read 'resource.type="cloud_run_revision" AND resource.labels.service_name="login-app"' --limit=20
