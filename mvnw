#!/bin/sh
# Maven Wrapper — downloads Apache Maven on first run then delegates to it.

# Save the project directory so we can return to it after any cd operations
PROJECT_DIR="$PWD"

# Locate Java
if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  JAVACMD="$JAVA_HOME/bin/java"
else
  JAVACMD="java"
fi

# Resolve the directory this script lives in (the project root)
SCRIPT_DIR="$(
  cd "$(dirname "$0")" || exit 1
  pwd
)"

WRAPPER_PROPERTIES="$SCRIPT_DIR/.mvn/wrapper/maven-wrapper.properties"

if [ ! -f "$WRAPPER_PROPERTIES" ]; then
  echo "ERROR: $WRAPPER_PROPERTIES not found." >&2
  exit 1
fi

DISTRIBUTION_URL=$(grep 'distributionUrl' "$WRAPPER_PROPERTIES" | sed 's/[^=]*=//' | tr -d ' \r\n')
DISTRIBUTION_FILENAME="${DISTRIBUTION_URL##*/}"
DISTRIBUTION_ID="${DISTRIBUTION_FILENAME%-bin.zip}"

MAVEN_USER_HOME="${MAVEN_USER_HOME:-$HOME/.m2}"
MAVEN_HOME="$MAVEN_USER_HOME/wrapper/dists/$DISTRIBUTION_ID"

# Download and unpack the Maven distribution if it is not already present
if [ ! -d "$MAVEN_HOME/$DISTRIBUTION_ID/bin" ] && [ ! -f "$MAVEN_HOME/bin/mvn" ]; then
  echo "Downloading Maven $DISTRIBUTION_ID ..."
  mkdir -p "$MAVEN_HOME"
  TMP_ZIP="$MAVEN_HOME/$DISTRIBUTION_FILENAME"

  if command -v curl > /dev/null 2>&1; then
    curl -fsSL -o "$TMP_ZIP" "$DISTRIBUTION_URL"
  elif command -v wget > /dev/null 2>&1; then
    wget -q -O "$TMP_ZIP" "$DISTRIBUTION_URL"
  else
    echo "ERROR: Neither curl nor wget is available." >&2
    exit 1
  fi

  # Unpack inside a subshell so the current directory is not changed
  (cd "$MAVEN_HOME" && unzip -q "$TMP_ZIP") || { echo "ERROR: Failed to unpack Maven." >&2; exit 1; }
  rm -f "$TMP_ZIP"
  echo "Maven downloaded to $MAVEN_HOME"
fi

# Locate the mvn binary inside the unpacked distribution
MVN_CMD="$(find "$MAVEN_HOME" -maxdepth 3 -name 'mvn' -type f | head -1)"

if [ -z "$MVN_CMD" ]; then
  echo "ERROR: Could not find mvn binary under $MAVEN_HOME" >&2
  exit 1
fi

# Return to the project directory before running Maven
cd "$PROJECT_DIR" || exit 1

exec "$MVN_CMD" "$@"
