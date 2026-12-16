# Tuber Next Fixes

- [ ] 2026-12-13 17:50:39Z — tuber-lock.gradle writes local :common (com.barath:common:common.jar) into tuber.lock/tuber.release.lock; tuber validation then misses it in Gradle cache, and seeding cache makes R8 fail duplicate class vs app/.tuber/local-modules/common.jar. Workaround: drop com.barath:common lines from both locks, multimodule builds common from source.
