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

echo "octocat: Pushing to GitHub (low-mem, squash-history mode)..."

# --- low-mem git config for 7GB box: avoid 2GB RSS on binary deltas ---
git config pack.windowMemory 64m >/dev/null 2>&1 || true
git config pack.packSizeLimit 64m >/dev/null 2>&1 || true
git config pack.deltaCacheSize 64m >/dev/null 2>&1 || true
git config pack.threads 1 >/dev/null 2>&1 || true
git config core.compression 1 >/dev/null 2>&1 || true
git config core.bigFileThreshold 10m >/dev/null 2>&1 || true

git remote set-url origin git@github.com:3DBarath/GCESJAR.git 2>/dev/null || true

# Squash to single commit so remote stays ~150M not 11GB.
# Previous flow appended 136M per deploy -> 87 commits -> 11GB loose objects -> git pack OOM.
# Orphan + force push keeps Render working (Dockerfile cats chunk_*) while history stays 1 commit.
if git rev-parse --verify HEAD >/dev/null 2>&1; then
  git checkout --orphan _tmp-deploy >/dev/null 2>&1
  git reset >/dev/null 2>&1 || true
  git add chunk_* Dockerfile .gitattributes .github 2>/dev/null || git add chunk_* Dockerfile .github
  git commit -m "$COMMIT_MSG"
  git branch -M main
else
  git add chunk_* Dockerfile .gitattributes .github 2>/dev/null || git add chunk_* Dockerfile .github
  git commit -m "$COMMIT_MSG"
  git branch -M main 2>/dev/null || true
fi

# --no-thin avoids server-side delta recompute that spikes RAM
git -c pack.windowMemory=64m -c pack.packSizeLimit=64m -c pack.threads=1 -c pack.deltaCacheSize=64m -c core.compression=1 push -f --no-thin origin main

echo "Deployment pushed! Render should start building soon."

# Best-effort local prune (background-ish, don't fail deploy if OOM)
git reflog expire --expire=now --all >/dev/null 2>&1 || true
git -c pack.windowMemory=64m -c pack.threads=1 -c pack.deltaCacheSize=64m gc --prune=now --keep-largest-pack >/dev/null 2>&1 || echo "note: low-mem gc skipped - run manually: git -C /home/barath/IdeaProjects/GCESJAR gc --prune=now"