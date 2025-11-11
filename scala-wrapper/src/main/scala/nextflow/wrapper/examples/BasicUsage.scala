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

package nextflow.wrapper.examples

import nextflow.wrapper.*
import nextflow.wrapper.Types.*
import io.github.iltotore.iron.*

/**
 * Basic examples of using the Nextflow Scala wrapper
 */
object BasicUsage:

  /**
   * Example 1: Execute a simple workflow with compile-time validated path
   */
  def example1_SimpleExecution(): Unit =
    println("=== Example 1: Simple Execution ===")

    // Iron type ensures at compile-time that the path ends with .nf
    val workflowPath: WorkflowPath = "examples/hello.nf".assumeRefined

    // Execute the workflow
    val result = NextflowWrapper.run(workflowPath)

    result match
      case Right(result) =>
        println(s"✓ Workflow executed successfully!")
        println(s"  Exit code: ${result.exitCode}")
        result.sessionId.foreach(id => println(s"  Session ID: $id"))

      case Left(error) =>
        println(s"✗ Workflow failed: ${error.getMessage}")

  /**
   * Example 2: Execute with parameters
   */
  def example2_WithParameters(): Unit =
    println("\n=== Example 2: With Parameters ===")

    val workflowPath: WorkflowPath = "examples/params.nf".assumeRefined

    val params = Map(
      "input" -> "/data/samples.csv",
      "outdir" -> "/results",
      "threads" -> "8"
    )

    val result = NextflowWrapper.run(workflowPath, params)

    result match
      case Right(result) =>
        println(s"✓ Workflow with parameters executed!")
        println(s"  Parameters: $params")
        println(s"  Exit code: ${result.exitCode}")

      case Left(error) =>
        println(s"✗ Failed: ${error.getMessage}")

  /**
   * Example 3: Using WorkflowConfig builder with type safety
   */
  def example3_ConfigBuilder(): Unit =
    println("\n=== Example 3: Config Builder ===")

    import Types.Unsafe.*  // or use Types.Validated for runtime validation

    val config = WorkflowConfig.builder("pipeline.nf".assumeRefined)
      .withParam("input", "data/*.fastq")
      .withParam("outdir", "results")
      .withProfile("docker".assumeRefined)
      .withCpus(4.assumeRefined)
      .withMemory(8.assumeRefined)
      .withWorkDir("work".assumeRefined)
      .withContainer("biocontainers/fastqc:latest".assumeRefined)
      .build()

    val wrapper = NextflowWrapper()
    val result = wrapper.execute(config)

    result match
      case Right(result) =>
        println(s"✓ Workflow with full config executed!")
        println(s"  Profiles: ${config.profiles}")
        println(s"  CPUs: ${config.cpus}")
        println(s"  Memory: ${config.memory}")

      case Left(error) =>
        println(s"✗ Failed: ${error.getMessage}")

  /**
   * Example 4: Runtime validation with Either
   */
  def example4_RuntimeValidation(): Unit =
    println("\n=== Example 4: Runtime Validation ===")

    // User input that needs validation
    val userInput = "my_workflow.nf"

    val result = for
      // Validate the workflow path
      validatedPath <- Types.Validated.workflowPath(userInput)
        .left.map(err => NextflowError.ConfigurationError(s"Invalid workflow path: $err"))

      // Execute if validation succeeds
      execResult <- NextflowWrapper.run(validatedPath)
    yield execResult

    result match
      case Right(result) =>
        println(s"✓ Validated and executed!")
        println(s"  Input: $userInput")
        println(s"  Exit code: ${result.exitCode}")

      case Left(error) =>
        println(s"✗ Validation or execution failed: ${error.getMessage}")

  /**
   * Example 5: Resume a previous execution
   */
  def example5_Resume(): Unit =
    println("\n=== Example 5: Resume Execution ===")

    val workflowPath: WorkflowPath = "pipeline.nf".assumeRefined

    // Use "last" to resume the most recent execution
    // Or use a specific UUID session ID
    val sessionId: SessionId = "12345678-1234-1234-1234-123456789abc".assumeRefined

    val wrapper = NextflowWrapper()
    val result = wrapper.resume(workflowPath, sessionId)

    result match
      case Right(result) =>
        println(s"✓ Workflow resumed!")
        println(s"  Session ID: $sessionId")
        println(s"  Exit code: ${result.exitCode}")

      case Left(error) =>
        println(s"✗ Resume failed: ${error.getMessage}")

  /**
   * Example 6: Named workflow entry points
   */
  def example6_NamedWorkflow(): Unit =
    println("\n=== Example 6: Named Workflow Entry ===")

    val workflowPath: WorkflowPath = "workflows.nf".assumeRefined
    val entryName: EntryName = "preprocessing".assumeRefined

    val config = WorkflowConfig(
      workflowPath = workflowPath,
      entryName = Some(entryName),
      params = Map("mode" -> "fast")
    )

    val result = NextflowWrapper.execute(config)

    result match
      case Right(result) =>
        println(s"✓ Named workflow executed!")
        println(s"  Entry: $entryName")
        println(s"  Exit code: ${result.exitCode}")

      case Left(error) =>
        println(s"✗ Failed: ${error.getMessage}")

  /**
   * Example 7: CLI-style execution
   */
  def example7_CLIExecution(): Unit =
    println("\n=== Example 7: CLI Execution ===")

    val args = Array(
      "run",
      "hello.nf",
      "--greeting",
      "Hello from Scala!"
    )

    val result = NextflowWrapper.executeCLI(args*)

    result match
      case Right(result) =>
        println(s"✓ CLI execution completed!")
        println(s"  Exit code: ${result.exitCode}")

      case Left(error) =>
        println(s"✗ CLI execution failed: ${error.getMessage}")

  /**
   * Example 8: Version information
   */
  def example8_Version(): Unit =
    println("\n=== Example 8: Version Information ===")

    val version = NextflowWrapper.version()
    println(s"Nextflow version: $version")

    println("\nFull version info:")
    val fullVersion = NextflowWrapper.versionFull()
    println(fullVersion)

  /**
   * Example 9: Error handling patterns
   */
  def example9_ErrorHandling(): Unit =
    println("\n=== Example 9: Error Handling ===")

    val workflowPath: WorkflowPath = "nonexistent.nf".assumeRefined

    val result = NextflowWrapper.run(workflowPath)

    result match
      case Right(result) =>
        println(s"✓ Success: ${result.exitCode}")

      case Left(NextflowError.WorkflowNotFound(path)) =>
        println(s"✗ Workflow file not found: $path")
        println("  → Check the file path and try again")

      case Left(NextflowError.ScriptCompilationError(msg)) =>
        println(s"✗ Script compilation failed: $msg")
        println("  → Fix syntax errors in your workflow")

      case Left(NextflowError.ExecutionError(msg, cause)) =>
        println(s"✗ Execution error: $msg")
        cause.foreach(c => println(s"  Caused by: ${c.getMessage}"))

      case Left(error) =>
        println(s"✗ Error: ${error.getMessage}")

  /**
   * Example 10: Multiple profiles with type safety
   */
  def example10_MultipleProfiles(): Unit =
    println("\n=== Example 10: Multiple Profiles ===")

    import Types.Unsafe.*

    val profiles = List(
      "docker".assumeRefined[ProfileName],
      "test".assumeRefined[ProfileName],
      "aws".assumeRefined[ProfileName]
    )

    val config = WorkflowConfig(
      workflowPath = "pipeline.nf".assumeRefined,
      profiles = profiles,
      params = Map("environment" -> "testing")
    )

    println(s"Profiles: ${config.profilesString.getOrElse("none")}")

    val result = NextflowWrapper.execute(config)

    result match
      case Right(result) =>
        println(s"✓ Multi-profile execution completed!")
        println(s"  Exit code: ${result.exitCode}")

      case Left(error) =>
        println(s"✗ Failed: ${error.getMessage}")

/**
 * Main entry point for running examples
 */
@main def runExamples(): Unit =
  println("Nextflow Scala Wrapper Examples")
  println("=" * 50)

  // Run all examples
  BasicUsage.example1_SimpleExecution()
  BasicUsage.example2_WithParameters()
  BasicUsage.example3_ConfigBuilder()
  BasicUsage.example4_RuntimeValidation()
  BasicUsage.example5_Resume()
  BasicUsage.example6_NamedWorkflow()
  BasicUsage.example7_CLIExecution()
  BasicUsage.example8_Version()
  BasicUsage.example9_ErrorHandling()
  BasicUsage.example10_MultipleProfiles()

  println("\n" + "=" * 50)
  println("Examples completed!")
