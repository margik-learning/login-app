#!/bin/sh
# Used by Dockerfile.3: copy it into the backend folder before building.
echo "starting login app"
java org.springframework.boot.loader.launch.JarLauncher
