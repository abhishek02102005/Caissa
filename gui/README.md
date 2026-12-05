# Caissa GUI

PySide6 desktop front end for the Caissa chess engine.

## Prerequisites

Build the engine JAR first:

    cd ../engine
    ./gradlew fatJar

## Setup

    cd gui
    python -m venv .venv
    source .venv/Scripts/activate   # Git Bash on Windows
    pip install -r requirements-dev.txt

## Run the tests

    pytest

The engine tests launch the real JAR and are skipped automatically when Java
or the JAR is unavailable.
