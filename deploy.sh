#!/bin/bash

MODULE_NAME="server"
JAR_SOURCE_DIR="$MODULE_NAME/build/libs"

COMMIT_MSG="${1:-Deploy: Update split JARs for Render}"

echo "Starting Deployment Script..."

echo "Building JAR with Gradle (low-mem mode for 7GB box)..."
# Free Gradle/Kotlin daemons on exit so bootJar doesn't hold ~2.5GB resident
trap "./gradlew --stop >/dev/null 2>&1 || true" EXIT
if [ -z "$MODULE_NAME" ]; then
    ./gradlew bootJar -x test --no-daemon --max-workers=1 --no-parallel --no-configuration-cache \
        -Dorg.gradle.caching=true \
        -Dorg.gradle.jvmargs="-Xmx1024m -Xms256m -XX:MaxMetaspaceSize=384m -Dfile.encoding=UTF-8" \
        -Dkotlin.daemon.jvmargs="-Xmx512m -XX:TieredStopAtLevel=1"
else
    ./gradlew :$MODULE_NAME:bootJar -x test --no-daemon --max-workers=1 --no-parallel --no-configuration-cache \
        -Dorg.gradle.caching=true \
        -Dorg.gradle.jvmargs="-Xmx1024m -Xms256m -XX:MaxMetaspaceSize=384m -Dfile.encoding=UTF-8" \
        -Dkotlin.daemon.jvmargs="-Xmx512m -XX:TieredStopAtLevel=1"
fi

if [ $? -ne 0 ]; then
    echo "Build Failed! Stopping."
    exit 1
fi

VERSION=$(grep "^appVersion=" gradle.properties | cut -d'=' -f2)
JAR_FILE="$JAR_SOURCE_DIR/$MODULE_NAME-$VERSION.jar"

if [ ! -f "$JAR_FILE" ]; then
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