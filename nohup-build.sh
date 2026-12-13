#!/bin/bash
cd /workspace/naje-android-build
export JAVA_HOME=/home/box/jdk21 PATH=/home/box/jdk21/bin:$PATH
./gradlew --no-daemon assembleRelease bundleRelease > /workspace/naje-android/dist/build-2.0.0.18-5354c01.log 2>&1 && \
cp app/build/outputs/apk/release/*.apk /workspace/naje-android/dist/naje-2.0.0.18-5354c01-release.apk && \
cp app/build/outputs/bundle/release/*.aab /workspace/naje-android/dist/naje-2.0.0.18-5354c01-release.aab && echo BUILD_OK >> /workspace/naje-android/dist/build-2.0.0.18-5354c01.log || echo BUILD_FAIL >> /workspace/naje-android/dist/build-2.0.0.18-5354c01.log
