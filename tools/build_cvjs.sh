#!/bin/sh
# Bundles the web's src/lib/cvStudio.ts (+ cvToHtml from cvExport.ts) as ES5 for the in-app Rhino engine.
# Needs /tmp/cvjs with @babel/core @babel/cli @babel/preset-env and babel.config.json (targets "ie 11").
set -e; W=/workspace/naje-qv; T=/tmp/cvjs
cat > $T/entry.ts <<EOF
export * from '$W/src/lib/cvStudio';
export { cvToHtml, cvDocxXml, fileBase } from '$W/src/lib/cvExport';
export * as MOTION from '$W/src/lib/motionStudio';
export * as OMNI from '$W/src/lib/omniAd';
export * as SKILLS from '$W/src/lib/skillsPlatform';
export * as DNA from '$W/src/lib/adDnaEngine';
EOF
$W/node_modules/.bin/esbuild $T/entry.ts --bundle --format=iife --global-name=CV --target=es2015 --external:jspdf --external:docx --outfile=$T/in.js
cd $T && npx babel in.js -o /workspace/naje-android/app/src/main/assets/cvStudio.js
