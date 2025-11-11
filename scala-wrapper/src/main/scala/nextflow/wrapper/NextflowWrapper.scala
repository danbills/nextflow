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

import nextflow.cli.Launcher
import nextflow.script.{ScriptRunner, ScriptFile}
import nextflow.Session
import nextflow.wrapper.Types.*

import java.nio.file.{Path, Paths}
import scala.jdk.CollectionConverters.*
import scala.util.{Try, Success, Failure}
import scala.util.control.NonFatal

/**
 * Errors that can occur when executing Nextflow workflows
 */
enum NextflowError:
  case WorkflowNotFound(path: String)
  case ConfigurationError(message: String)
  case ExecutionError(message: String, cause: Option[Throwable])
  case ScriptCompilationError(message: String)
  case RuntimeError(message: String, cause: Option[Throwable])
  case UnknownError(cause: Throwable)

  def getMessage: String = this match
    case WorkflowNotFound(path) => s"Workflow file not found: $path"
    case ConfigurationError(msg) => s"Configuration error: $msg"
    case ExecutionError(msg, Some(cause)) => s"Execution error: $msg (${cause.getMessage})"
    case ExecutionError(msg, None) => s"Execution error: $msg"
    case ScriptCompilationError(msg) => s"Script compilation error: $msg"
    case RuntimeError(msg, Some(cause)) => s"Runtime error: $msg (${cause.getMessage})"
    case RuntimeError(msg, None) => s"Runtime error: $msg"
    case UnknownError(cause) => s"Unknown error: ${cause.getMessage}"

/**
 * Result of a Nextflow execution
 */
case class NextflowResult(
  exitCode: Int,
  output: Option[Any] = None,
  sessionId: Option[String] = None
):
  def isSuccess: Boolean = exitCode == 0
  def isFailure: Boolean = !isSuccess

/**
 * Type-safe Scala 3 wrapper for Nextflow CLI and programmatic API.
 *
 * This wrapper provides:
 * - Compile-time type safety using iron types
 * - Idiomatic Scala API with Either-based error handling
 * - Proper null safety and Java collection conversions
 * - Support for both CLI and programmatic execution
 */
class NextflowWrapper:

  /**
   * Execute a workflow programmatically using ScriptRunner.
   *
   * This is the recommended approach for embedding Nextflow in Scala applications.
   * It provides full control over configuration and execution.
   *
   * @param config The workflow configuration with iron type validation
   * @return Either a NextflowError or NextflowResult
   */
  def execute(config: WorkflowConfig): Either[NextflowError, NextflowResult] =
    Try {
      // Validate workflow exists
      config.validateWorkflowExists() match
        case Left(error) => return Left(NextflowError.WorkflowNotFound(config.workflowPath))
        case Right(_) => ()

      // Create script runner with configuration
      val sessionConfig = config.toConfigMap
      val runner = new ScriptRunner(sessionConfig)

      // Set the script file
      val scriptPath = Paths.get(config.workflowPath)
      runner.setScript(scriptPath)

      // Execute with parameters
      val args = java.util.Collections.emptyList[String]()
      val cliParams = config.toCliParamsMap
      val configParams = sessionConfig
      val entryName = config.entryName.map(_.toString).orNull

      val result = runner.execute(args, cliParams, configParams, entryName)

      // Extract session information
      val session = runner.getSession
      val sessionId = Option(session).map(_.getUniqueId.toString)

      NextflowResult(
        exitCode = 0,
        output = Option(result),
        sessionId = sessionId
      )
    } match
      case Success(result) => Right(result)
      case Failure(e: nextflow.exception.ScriptCompilationException) =>
        Left(NextflowError.ScriptCompilationError(e.getMessage))
      case Failure(e: nextflow.exception.ScriptRuntimeException) =>
        Left(NextflowError.RuntimeError(e.getMessage, Some(e)))
      case Failure(e: nextflow.exception.ConfigParseException) =>
        Left(NextflowError.ConfigurationError(e.getMessage))
      case Failure(e: nextflow.exception.AbortOperationException) =>
        Left(NextflowError.ExecutionError(e.getMessage, Some(e)))
      case Failure(NonFatal(e)) =>
        Left(NextflowError.UnknownError(e))

  /**
   * Execute Nextflow via CLI launcher.
   *
   * This launches Nextflow as if it were called from the command line.
   * Use this for simple scenarios or when you need full CLI compatibility.
   *
   * @param args Command line arguments
   * @return Either a NextflowError or NextflowResult with exit code
   */
  def executeCLI(args: Array[String]): Either[NextflowError, NextflowResult] =
    Try {
      // Capture original System.exit behavior
      val securityManager = System.getSecurityManager

      try
        // Create launcher and execute
        val launcher = new Launcher()
        val status = launcher.command(args).run()

        NextflowResult(exitCode = status)
      finally
        // Restore security manager
        System.setSecurityManager(securityManager)
    } match
      case Success(result) => Right(result)
      case Failure(e: nextflow.exception.AbortOperationException) =>
        Left(NextflowError.ExecutionError(e.getMessage, Some(e)))
      case Failure(NonFatal(e)) =>
        Left(NextflowError.UnknownError(e))

  /**
   * Execute a workflow with a simplified API (just path and params).
   *
   * @param workflowPath Path to the .nf workflow file
   * @param params Optional parameters map
   * @return Either a NextflowError or NextflowResult
   */
  def run(
    workflowPath: WorkflowPath,
    params: Map[String, String] = Map.empty
  ): Either[NextflowError, NextflowResult] =
    val config = WorkflowConfig(workflowPath, params)
    execute(config)

  /**
   * Resume a previous workflow execution.
   *
   * @param workflowPath Path to the .nf workflow file
   * @param sessionId Session ID to resume (use "last" for most recent)
   * @param params Optional parameters map
   * @return Either a NextflowError or NextflowResult
   */
  def resume(
    workflowPath: WorkflowPath,
    sessionId: SessionId,
    params: Map[String, String] = Map.empty
  ): Either[NextflowError, NextflowResult] =
    val config = WorkflowConfig(
      workflowPath = workflowPath,
      params = params,
      resume = Some(sessionId)
    )
    execute(config)

/**
 * Companion object with factory methods and utilities
 */
object NextflowWrapper:

  /**
   * Create a new NextflowWrapper instance
   */
  def apply(): NextflowWrapper = new NextflowWrapper()

  /**
   * Execute a workflow with a simple API (convenience method)
   */
  def execute(config: WorkflowConfig): Either[NextflowError, NextflowResult] =
    NextflowWrapper().execute(config)

  /**
   * Execute via CLI (convenience method)
   */
  def executeCLI(args: String*): Either[NextflowError, NextflowResult] =
    NextflowWrapper().executeCLI(args.toArray)

  /**
   * Execute a workflow with minimal configuration
   */
  def run(workflowPath: WorkflowPath): Either[NextflowError, NextflowResult] =
    NextflowWrapper().run(workflowPath)

  /**
   * Execute a workflow with parameters
   */
  def run(
    workflowPath: WorkflowPath,
    params: Map[String, String]
  ): Either[NextflowError, NextflowResult] =
    NextflowWrapper().run(workflowPath, params)

  /**
   * Get Nextflow version information
   */
  def version(): String =
    Launcher.getVersion(false)

  /**
   * Get full Nextflow version splash
   */
  def versionFull(): String =
    Launcher.getVersion(true)
