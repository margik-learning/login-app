#!/usr/bin/env bash
# Makes the lab copy of the login app (only the first time) and builds its image, login-lab.
# Run it again after every change you make in lab/backend.
set -euo pipefail
cd "$(dirname "$0")"
if [ ! -d backend ]; then
  cp -r ../../backend backend
  rm -rf backend/target
  "$(command -v python3 || command -v python)" labpatch/apply.py backend
fi
(cd backend && ./mvnw -B -q -DskipTests package)
cp backend/target/login-app.jar labpatch/
docker build -q -t login-lab -f labpatch/Dockerfile.lab labpatch
rm labpatch/login-app.jar
echo "Built the image login-lab."
