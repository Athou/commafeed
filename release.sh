#!/bin/bash

# Script to create a new release
# ------------------------------

# exit on error
set -e

# make sure we're on master
BRANCH="$(git rev-parse --abbrev-ref HEAD)"
if [[ "$BRANCH" != "master" ]]; then
  echo "You're on branch '$BRANCH', you should be on 'master'."
  exit
fi

# extract the version from the topmost entry of CHANGELOG.md
VERSION="$(sed -n 's/^## \[\(.*\)\]$/\1/p' CHANGELOG.md | head -n 1)"
if [[ -z "$VERSION" ]]; then
  echo "No version found in CHANGELOG.md (expected '## [x.y.z]')."
  exit 1
fi

# make sure CHANGELOG.md has been updated
if git rev-parse -q --verify "refs/tags/$VERSION" >/dev/null; then
  echo "Version $VERSION has already been released, CHANGELOG.md needs to be updated."
  exit 1
fi

read -r -p "Release version $VERSION? (Y/n) " CONFIRM
case "$CONFIRM" in
n | N) exit ;;
esac

mvn versions:set -DgenerateBackupPoms=false -DnewVersion="$VERSION"
git add .
git commit -am "release $VERSION"
git tag "$VERSION"

read -r -p "Push master and tag $VERSION? (y/N) " CONFIRM
case "$CONFIRM" in
y | Y) git push --atomic origin master "$VERSION" ;;
esac
