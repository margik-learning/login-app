#!/usr/bin/env bash
# Stops the lab and deletes its database. The next start.sh begins again with fresh data.
docker rm -f -v lab-app lab-pg >/dev/null 2>&1
docker network rm labnet >/dev/null 2>&1
echo "The lab is gone."
