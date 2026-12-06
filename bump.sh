#!/bin/bash
# 自动递增 versionCode 与 versionName 的 patch 位
set -e
f=/root/kt2/gp/island/build.gradle.kts
code=$(( $(grep -oP 'versionCode = \K[0-9]+' "$f") + 1 ))
ver=$(grep -oP 'versionName = "\K[^"]+' "$f")
major=$(echo "$ver" | cut -d. -f1)
minor=$(echo "$ver" | cut -d. -f2)
patch=$(echo "$ver" | cut -d. -f3)
new="$major.$minor.$((patch + 1))"
sed -i "s/versionCode = [0-9]*/versionCode = $code/; s/versionName = \"[^\"]*\"/versionName = \"$new\"/" "$f"
echo "$new $code"
