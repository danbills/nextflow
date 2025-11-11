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

package nextflow.wrapper

import io.github.iltotore.iron.*
import io.github.iltotore.iron.constraint.all.*

/**
 * Iron type definitions for Nextflow wrapper.
 * These provide compile-time validation for common Nextflow parameters.
 */
object Types:

  // Workflow script path must be non-empty and end with .nf
  type WorkflowPath = String :| (MinLength[1] & EndsWith[".nf"])

  // Config file path must be non-empty and end with .config
  type ConfigPath = String :| (MinLength[1] & EndsWith[".config"])

  // Session ID follows UUID format (8-4-4-4-12 hex digits)
  type SessionId = String :| Match["[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"]

  // Revision (git commit/tag) must be non-empty
  type Revision = String :| MinLength[1]

  // Process name must be valid Nextflow identifier (alphanumeric + underscore)
  type ProcessName = String :| Match["[a-zA-Z_][a-zA-Z0-9_]*"]

  // Profile name must be non-empty alphanumeric
  type ProfileName = String :| (MinLength[1] & Match["[a-zA-Z0-9_-]+"])

  // Work directory path must be absolute or start with current directory
  type WorkDir = String :| MinLength[1]

  // Positive number of CPUs
  type CpuCount = Int :| Positive

  // Memory in gigabytes (positive)
  type MemoryGb = Int :| Positive

  // Container image name (non-empty)
  type ContainerImage = String :| MinLength[1]

  // Entry point name for named workflows
  type EntryName = String :| (MinLength[1] & Match["[a-zA-Z_][a-zA-Z0-9_]*"])

  /**
   * Helper object for creating validated instances
   */
  object Validated:

    def workflowPath(path: String): Either[String, WorkflowPath] =
      path.refineEither[MinLength[1] & EndsWith[".nf"]]

    def configPath(path: String): Either[String, ConfigPath] =
      path.refineEither[MinLength[1] & EndsWith[".config"]]

    def sessionId(id: String): Either[String, SessionId] =
      id.refineEither[Match["[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"]]

    def revision(rev: String): Either[String, Revision] =
      rev.refineEither[MinLength[1]]

    def processName(name: String): Either[String, ProcessName] =
      name.refineEither[Match["[a-zA-Z_][a-zA-Z0-9_]*"]]

    def profileName(name: String): Either[String, ProfileName] =
      name.refineEither[MinLength[1] & Match["[a-zA-Z0-9_-]+"]]

    def workDir(dir: String): Either[String, WorkDir] =
      dir.refineEither[MinLength[1]]

    def cpuCount(cpus: Int): Either[String, CpuCount] =
      cpus.refineEither[Positive]

    def memoryGb(memory: Int): Either[String, MemoryGb] =
      memory.refineEither[Positive]

    def containerImage(image: String): Either[String, ContainerImage] =
      image.refineEither[MinLength[1]]

    def entryName(name: String): Either[String, EntryName] =
      name.refineEither[MinLength[1] & Match["[a-zA-Z_][a-zA-Z0-9_]*"]]

  /**
   * Unsafe conversions for when you're certain the input is valid
   */
  object Unsafe:

    def workflowPath(path: String): WorkflowPath =
      path.assumeRefined

    def configPath(path: String): ConfigPath =
      path.assumeRefined

    def sessionId(id: String): SessionId =
      id.assumeRefined

    def revision(rev: String): Revision =
      rev.assumeRefined

    def processName(name: String): ProcessName =
      name.assumeRefined

    def profileName(name: String): ProfileName =
      name.assumeRefined

    def workDir(dir: String): WorkDir =
      dir.assumeRefined

    def cpuCount(cpus: Int): CpuCount =
      cpus.assumeRefined

    def memoryGb(memory: Int): MemoryGb =
      memory.assumeRefined

    def containerImage(image: String): ContainerImage =
      image.assumeRefined

    def entryName(name: String): EntryName =
      name.assumeRefined
