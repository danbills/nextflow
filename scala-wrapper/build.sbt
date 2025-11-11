/*
 * Copyright 2013-2024, Seqera Labs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

ThisBuild / organization := "io.nextflow"
ThisBuild / version := "0.1.0-SNAPSHOT"
ThisBuild / scalaVersion := "3.3.1"

// Compiler options for Scala 3
ThisBuild / scalacOptions ++= Seq(
  "-encoding", "utf8",
  "-feature",
  "-unchecked",
  "-deprecation",
  "-Xfatal-warnings",
  "-language:implicitConversions",
  "-language:existentials",
  "-source:future"
)

lazy val nextflowVersion = {
  val versionFile = baseDirectory.value / ".." / "VERSION"
  if (versionFile.exists()) {
    scala.io.Source.fromFile(versionFile).mkString.trim
  } else {
    "25.04.0" // fallback version
  }
}

lazy val root = (project in file("."))
  .settings(
    name := "nextflow-scala-wrapper",

    // Custom resolvers for Nextflow dependencies
    resolvers ++= Seq(
      "Maven Central" at "https://repo1.maven.org/maven2/",
      "Seqera Releases" at "https://s3-eu-west-1.amazonaws.com/maven.seqera.io/releases",
      "Seqera Snapshots" at "https://s3-eu-west-1.amazonaws.com/maven.seqera.io/snapshots",
      "Eclipse Releases" at "https://repo.eclipse.org/content/groups/releases",
      "Sonatype Snapshots" at "https://oss.sonatype.org/content/repositories/snapshots"
    ),

    // Dependencies
    libraryDependencies ++= Seq(
      // Iron types for compile-time validation
      "io.github.iltotore" %% "iron" % "2.3.0",

      // Groovy (required by Nextflow)
      "org.apache.groovy" % "groovy" % "4.0.29",
      "org.apache.groovy" % "groovy-templates" % "4.0.29",
      "org.apache.groovy" % "groovy-nio" % "4.0.29",

      // Nextflow core modules (use local build or published artifacts)
      // Note: These should reference your local Nextflow build
      // For now, we'll use provided scope and reference the modules directly

      // JCommander (for CLI parsing)
      "com.beust" % "jcommander" % "1.82",

      // SLF4J for logging
      "org.slf4j" % "slf4j-api" % "2.0.9",
      "ch.qos.logback" % "logback-classic" % "1.4.11" % Runtime,

      // Cats Effect (optional, for advanced examples)
      "org.typelevel" %% "cats-effect" % "3.5.2",

      // Testing
      "org.scalatest" %% "scalatest" % "3.2.17" % Test,
      "org.scalameta" %% "munit" % "0.7.29" % Test
    ),

    // Unmanaged dependencies - point to local Nextflow build
    Compile / unmanagedClasspath ++= {
      val nextflowBase = baseDirectory.value / ".."
      val nextflowModules = nextflowBase / "modules" / "nextflow" / "build" / "libs"
      val nfCommons = nextflowBase / "modules" / "nf-commons" / "build" / "libs"

      Seq(
        Attributed.blank(nextflowModules / s"nextflow-${nextflowVersion}.jar"),
        Attributed.blank(nfCommons / s"nf-commons-${nextflowVersion}.jar")
      ).filter(_.data.exists())
    },

    // Java compatibility
    javacOptions ++= Seq("-source", "17", "-target", "17"),

    // Assembly settings (for creating fat JAR)
    assembly / assemblyJarName := s"nextflow-scala-wrapper-${version.value}.jar",
    assembly / assemblyMergeStrategy := {
      case PathList("META-INF", xs @ _*) => MergeStrategy.discard
      case "module-info.class" => MergeStrategy.discard
      case x => MergeStrategy.first
    },

    // Run settings
    run / fork := true,
    run / javaOptions ++= Seq(
      "--add-opens=java.base/java.lang=ALL-UNNAMED",
      "--add-opens=java.base/java.io=ALL-UNNAMED",
      "--add-opens=java.base/java.nio=ALL-UNNAMED",
      "--add-opens=java.base/java.util=ALL-UNNAMED"
    )
  )

// Task to compile Nextflow modules first
lazy val compileNextflow = taskKey[Unit]("Compile Nextflow modules")
compileNextflow := {
  import scala.sys.process._
  val nextflowBase = baseDirectory.value / ".."
  val exitCode = Process(Seq("make", "compile"), nextflowBase).!
  if (exitCode != 0) {
    throw new RuntimeException(s"Nextflow compilation failed with exit code $exitCode")
  }
}

// Make compilation depend on Nextflow being compiled
Compile / compile := (Compile / compile).dependsOn(compileNextflow).value
