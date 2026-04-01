#!/bin/bash

MODULE_NAME="server"
JAR_SOURCE_DIR="$MODULE_NAME/build/libs"

COMMIT_MSG="${1:-Deploy: Update split JARs for Render}"

echo "Starting Deployment Script..."

echo "Building JAR with Gradle..."
if [ -z "$MODULE_NAME" ]; then
    ./gradlew bootJar -x test
else
    ./gradlew :$MODULE_NAME:bootJar -x test
fi

if [ $? -ne 0 ]; then
    echo "Build Failed! Stopping."
    exit 1
fi

JAR_FILE=$(find "$JAR_SOURCE_DIR" -maxdepth 1 -name "*.jar" ! -name "*-plain.jar" | head -n 1)

if [ -z "$JAR_FILE" ]; then
    echo "Error: Could not find the JAR file in $JAR_SOURCE_DIR"
    exit 1
fi

echo "Found JAR: $JAR_FILE"

mkdir -p "/home/barath/IdeaProjects/GCESJAR/"

cp "$JAR_FILE" "/home/barath/IdeaProjects/GCESJAR/app.jar"
cd "/home/barath/IdeaProjects/GCESJAR/" || exit 1

rm -f chunk_*

echo "Splitting JAR into chunks..."
split -b 60M app.jar chunk_

echo "Cleaning up..."
rm app.jar

echo "octocat: Pushing to GitHub..."

git add chunk_* Dockerfile

git commit -m "$COMMIT_MSG"
git remote set-url origin git@github.com:3DBarath/GCESJAR.git
git push -u origin main

echo "Deployment pushed! Render should start building soon."