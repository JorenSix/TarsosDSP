#!/usr/bin/env bash
# Runs only on a validated release tag. Never overwrite published artifacts.
set -euo pipefail
: "${REPOSILITE_ACTOR:?Missing release username}" "${REPOSILITE_TOKEN:?Missing release token}"
version=$(sed -n 's/^version=//p' gradle.properties)
tag="v$version"
test "$GITHUB_REF" = "refs/tags/$tag"
repo=be/tarsos/dsp
base=https://mvn.0110.be/releases/$repo
mkdir -p build/verified
pending=()

# Allow a retry after a complete module upload, but never silently overwrite
# a partial publication or a release from another build.
for module in core jvm; do
    count=0
    files=(build/staging/$repo/"$module/$version/"*.{jar,pom,module})
    for file in "${files[@]}"; do
        url="$base/$module/$version/${file##*/}"
        status=$(curl -sS --retry 3 -o build/remote -w '%{http_code}' "$url")
        case "$status" in
            404) ;;
            200) cmp "$file" build/remote; count=$((count+1)) ;;
            *) echo "Unexpected status $status for $url"; exit 1 ;;
        esac
    done
    if [[ $count == 0 ]]; then
        pending+=("$module")
    elif [[ $count != "${#files[@]}" ]]; then
        echo "Partial publication of $module. Inspect the repository before retrying."
        exit 1
    fi
done

if gh release view "$tag" --json isDraft > build/state.json; then
    jq -e '.isDraft' build/state.json
    gh release upload "$tag" build/release/* --clobber
else
    gh release create "$tag" --verify-tag --draft --title "TarsosDSP $version" \
        --notes-file build/notes.md build/release/*
fi
gh release download "$tag" -D build/verified
diff -r build/release build/verified

for module in "${pending[@]}"; do
    ./gradlew ":$module:publishMavenJavaPublicationToReposiliteRepository"
done
for module in core jvm; do
    for file in build/staging/$repo/"$module/$version/"*.{jar,pom,module}; do
        curl -fsS --retry 3 --retry-all-errors "$base/$module/$version/${file##*/}" -o build/remote
        cmp "$file" build/remote
    done
    curl -fsS "$base/$module/maven-metadata.xml" -o build/metadata.xml
    grep -F "<version>$version</version>" build/metadata.xml
done
gh release edit "$tag" --draft=false --latest
