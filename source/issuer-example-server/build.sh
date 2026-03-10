#!/bin/bash

# Exit on error
set -e

# Project Directories
# script_dir is /source/issuer-example-server
SCRIPT_DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" && pwd )"
PROJECT_ROOT="$SCRIPT_DIR"
# release_dir is /source/release
RELEASE_DIR="$(cd "$SCRIPT_DIR/.." && pwd)/release"

# Function to print usage
usage() {
    echo "=========================================================="
    echo "Usage: ./build.sh [all | module-name]"
    echo "----------------------------------------------------------"
    echo "Example:"
    echo "  ./build.sh all                             - Build all modules"
    echo "  ./build.sh did-oid4vci-sdk-server          - Build specific module"
    echo "  ./build.sh did-oid4vc-authorization-sdk-server"
    echo "=========================================================="
    exit 1
}

# Check if arguments are provided
if [ $# -eq 0 ]; then
    usage
fi

TARGET=$1

# Function to build and copy a module
build_module() {
    local MODULE_NAME=$1
    echo "----------------------------------------------------------"
    echo "Building module: $MODULE_NAME"
    echo "----------------------------------------------------------"
    
    # Run gradle build from the project root
    cd "$PROJECT_ROOT"
    ./gradlew :$MODULE_NAME:clean :$MODULE_NAME:build -x test
    
    # Find JAR file in the module's build directory
    # Expected path: /source/issuer-example-server/did-oid4vci-sdk-server/build/libs/*.jar
    JAR_PATH=$(find "$PROJECT_ROOT/$MODULE_NAME/build/libs" -name "*.jar" ! -name "*-plain.jar" | head -n 1)
    
    if [ -n "$JAR_PATH" ]; then
        cp "$JAR_PATH" "$RELEASE_DIR/"
        echo "  + Successfully copied: $(basename "$JAR_PATH") to $RELEASE_DIR/"
    else
        echo "  ! Error: $MODULE_NAME JAR not found in $PROJECT_ROOT/$MODULE_NAME/build/libs"
        exit 1
    fi
}

# Create release directory if it doesn't exist
mkdir -p "$RELEASE_DIR"

case $TARGET in
    "all")
        echo "=========================================================="
        echo "Starting Full Build Process"
        echo "Release Dir: $RELEASE_DIR"
        echo "=========================================================="
        # Clean existing release directory for full build
        rm -rf "$RELEASE_DIR"/*
        build_module "did-oid4vci-sdk-server"
        build_module "did-oid4vc-authorization-sdk-server"
        ;;
    "did-oid4vci-sdk-server" | "did-oid4vc-authorization-sdk-server")
        build_module "$TARGET"
        ;;
    *)
        echo "Unknown target: $TARGET"
        usage
        ;;
esac

echo "=========================================================="
echo "Build Process Completed!"
ls -lh "$RELEASE_DIR"
echo "=========================================================="
