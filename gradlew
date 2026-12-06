#!/bin/sh

# Gradle wrapper launcher.

APP_HOME=$(cd -P -- "$(dirname -- "$0")" >/dev/null 2>&1 && pwd -P)
CLASSPATH=$APP_HOME/gradle/wrapper/gradle-wrapper.jar

if [ -n "$JAVA_HOME" ] ; then
    JAVACMD=$JAVA_HOME/bin/java
    if [ ! -x "$JAVACMD" ] ; then
        JAVACMD=$JAVA_HOME/jre/bin/java
    fi
else
    JAVACMD=java
fi

if ! command -v "$JAVACMD" >/dev/null 2>&1 ; then
    echo "ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH." >&2
    echo "Install a JDK 17 or newer and try again." >&2
    exit 1
fi

exec "$JAVACMD" "-Xmx64m" "-Xms64m" "-Dorg.gradle.appname=gradlew" -classpath "$CLASSPATH" org.gradle.wrapper.GradleWrapperMain "$@"
