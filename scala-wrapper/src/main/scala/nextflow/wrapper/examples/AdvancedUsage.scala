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
import scala.concurrent.{Future, ExecutionContext}
import scala.util.{Try, Success, Failure}

/**
 * Advanced usage patterns for the Nextflow Scala wrapper
 */
object AdvancedUsage:

  /**
   * Example 1: Async execution with Futures
   */
  def example1_AsyncExecution()(using ec: ExecutionContext): Future[NextflowResult] =
    println("=== Example 1: Async Execution ===")

    Future {
      val workflowPath: WorkflowPath = "pipeline.nf".assumeRefined
      val wrapper = NextflowWrapper()

      wrapper.run(workflowPath) match
        case Right(result) =>
          println(s"✓ Async execution completed: ${result.exitCode}")
          result
        case Left(error) =>
          throw new RuntimeException(error.getMessage)
    }

  /**
   * Example 2: Pipeline orchestration - run multiple workflows in sequence
   */
  def example2_SequentialPipeline(): Either[NextflowError, List[NextflowResult]] =
    println("\n=== Example 2: Sequential Pipeline ===")

    val workflows = List(
      "preprocessing.nf".assumeRefined[WorkflowPath],
      "analysis.nf".assumeRefined[WorkflowPath],
      "reporting.nf".assumeRefined[WorkflowPath]
    )

    val wrapper = NextflowWrapper()

    // Execute each workflow in sequence, stopping on first error
    workflows.foldLeft(Right(List.empty[NextflowResult]): Either[NextflowError, List[NextflowResult]]) {
      case (Right(results), workflowPath) =>
        println(s"Executing: $workflowPath")
        wrapper.run(workflowPath) match
          case Right(result) =>
            println(s"  ✓ Completed: ${result.exitCode}")
            Right(results :+ result)
          case Left(error) =>
            println(s"  ✗ Failed: ${error.getMessage}")
            Left(error)

      case (left @ Left(_), _) =>
        left  // Stop on first error
    }

  /**
   * Example 3: Parallel execution with different configs
   */
  def example3_ParallelExecution()(using ec: ExecutionContext): Future[List[NextflowResult]] =
    println("\n=== Example 3: Parallel Execution ===")

    val configs = List(
      WorkflowConfig("sample1.nf".assumeRefined, Map("sample" -> "A")),
      WorkflowConfig("sample2.nf".assumeRefined, Map("sample" -> "B")),
      WorkflowConfig("sample3.nf".assumeRefined, Map("sample" -> "C"))
    )

    val wrapper = NextflowWrapper()

    // Execute all configs in parallel
    val futures = configs.map { config =>
      Future {
        wrapper.execute(config) match
          case Right(result) =>
            println(s"✓ ${config.workflowPath} completed")
            result
          case Left(error) =>
            throw new RuntimeException(s"${config.workflowPath}: ${error.getMessage}")
      }
    }

    Future.sequence(futures)

  /**
   * Example 4: Retry logic with exponential backoff
   */
  def example4_RetryWithBackoff(
    config: WorkflowConfig,
    maxRetries: Int = 3,
    initialDelay: Int = 1000
  ): Either[NextflowError, NextflowResult] =
    println("\n=== Example 4: Retry with Backoff ===")

    def attempt(retries: Int, delay: Int): Either[NextflowError, NextflowResult] =
      val wrapper = NextflowWrapper()
      wrapper.execute(config) match
        case right @ Right(result) =>
          println(s"✓ Success after ${maxRetries - retries + 1} attempts")
          right

        case Left(error) if retries > 0 =>
          println(s"✗ Attempt failed: ${error.getMessage}")
          println(s"  Retrying in ${delay}ms (${retries} retries left)...")
          Thread.sleep(delay)
          attempt(retries - 1, delay * 2)

        case left @ Left(error) =>
          println(s"✗ All retries exhausted: ${error.getMessage}")
          left

    attempt(maxRetries, initialDelay)

  /**
   * Example 5: Workflow factory pattern
   */
  trait WorkflowFactory:
    def create(params: Map[String, String]): WorkflowConfig

  case class BioinformaticsPipeline(
    reference: String,
    threads: CpuCount
  ) extends WorkflowFactory:

    def create(params: Map[String, String]): WorkflowConfig =
      WorkflowConfig.builder("bioinformatics.nf".assumeRefined)
        .withParams(params)
        .withParam("reference", reference)
        .withCpus(threads)
        .withProfile("docker".assumeRefined)
        .withContainer("biocontainers/pipeline:latest".assumeRefined)
        .build()

  def example5_FactoryPattern(): Unit =
    println("\n=== Example 5: Factory Pattern ===")

    val pipeline = BioinformaticsPipeline(
      reference = "/data/reference.fa",
      threads = 8.assumeRefined
    )

    val config = pipeline.create(Map(
      "input" -> "/data/samples/*.fastq",
      "outdir" -> "/results"
    ))

    val result = NextflowWrapper.execute(config)

    result match
      case Right(result) =>
        println(s"✓ Bioinformatics pipeline completed!")
        println(s"  Exit code: ${result.exitCode}")

      case Left(error) =>
        println(s"✗ Pipeline failed: ${error.getMessage}")

  /**
   * Example 6: DSL for workflow composition
   */
  class WorkflowDSL:
    private var steps: List[(String, WorkflowConfig)] = List.empty

    def step(name: String)(config: WorkflowConfig): WorkflowDSL =
      steps = steps :+ (name, config)
      this

    def execute(): Either[NextflowError, Map[String, NextflowResult]] =
      val wrapper = NextflowWrapper()
      val results = scala.collection.mutable.Map.empty[String, NextflowResult]

      steps.foldLeft(Right(()): Either[NextflowError, Unit]) {
        case (Right(_), (name, config)) =>
          println(s"Executing step: $name")
          wrapper.execute(config) match
            case Right(result) =>
              results += (name -> result)
              println(s"  ✓ $name completed")
              Right(())
            case Left(error) =>
              println(s"  ✗ $name failed: ${error.getMessage}")
              Left(error)

        case (left @ Left(_), _) =>
          left
      }.map(_ => results.toMap)

  def example6_DSL(): Unit =
    println("\n=== Example 6: Workflow DSL ===")

    val result = new WorkflowDSL()
      .step("Download data") {
        WorkflowConfig("download.nf".assumeRefined, Map("source" -> "s3://bucket/data"))
      }
      .step("Quality control") {
        WorkflowConfig("qc.nf".assumeRefined, Map("threads" -> "4"))
      }
      .step("Analysis") {
        WorkflowConfig.builder("analysis.nf".assumeRefined)
          .withProfile("cluster".assumeRefined)
          .withCpus(16.assumeRefined)
          .withMemory(32.assumeRefined)
          .build()
      }
      .execute()

    result match
      case Right(results) =>
        println(s"✓ All ${results.size} steps completed!")
        results.foreach { case (name, result) =>
          println(s"  - $name: exit code ${result.exitCode}")
        }

      case Left(error) =>
        println(s"✗ Workflow failed: ${error.getMessage}")

  /**
   * Example 7: Integration with cats-effect IO
   */
  import cats.effect.IO

  def example7_CatsEffectIO(config: WorkflowConfig): IO[NextflowResult] =
    println("\n=== Example 7: Cats Effect IO ===")

    IO.blocking {
      val wrapper = NextflowWrapper()
      wrapper.execute(config)
    }.flatMap {
      case Right(result) =>
        IO.println(s"✓ Workflow completed: ${result.exitCode}").as(result)
      case Left(error) =>
        IO.raiseError(new RuntimeException(error.getMessage))
    }

  /**
   * Example 8: Type-safe parameter validation
   */
  case class PipelineParams(
    inputPath: String,
    outputPath: String,
    threads: Int,
    memory: Int
  ):
    def validate(): Either[String, ValidatedPipelineParams] =
      for
        validThreads <- Types.Validated.cpuCount(threads)
        validMemory <- Types.Validated.memoryGb(memory)
      yield ValidatedPipelineParams(inputPath, outputPath, validThreads, validMemory)

  case class ValidatedPipelineParams(
    inputPath: String,
    outputPath: String,
    threads: CpuCount,
    memory: MemoryGb
  ):
    def toConfig(workflowPath: WorkflowPath): WorkflowConfig =
      WorkflowConfig.builder(workflowPath)
        .withParam("input", inputPath)
        .withParam("outdir", outputPath)
        .withCpus(threads)
        .withMemory(memory)
        .build()

  def example8_ParameterValidation(): Unit =
    println("\n=== Example 8: Parameter Validation ===")

    val params = PipelineParams(
      inputPath = "/data/input",
      outputPath = "/data/output",
      threads = 8,
      memory = 16
    )

    val result = for
      validated <- params.validate()
        .left.map(err => NextflowError.ConfigurationError(err))
      config = validated.toConfig("pipeline.nf".assumeRefined)
      execResult <- NextflowWrapper.execute(config)
    yield execResult

    result match
      case Right(result) =>
        println(s"✓ Validated and executed: ${result.exitCode}")
      case Left(error) =>
        println(s"✗ Failed: ${error.getMessage}")

  /**
   * Example 9: Custom error recovery
   */
  def example9_ErrorRecovery(config: WorkflowConfig): NextflowResult =
    println("\n=== Example 9: Error Recovery ===")

    val wrapper = NextflowWrapper()
    wrapper.execute(config) match
      case Right(result) =>
        result

      case Left(NextflowError.ExecutionError(msg, _)) =>
        println(s"⚠ Execution error, attempting recovery: $msg")
        // Try with reduced resources
        val reducedConfig = config.copy(
          cpus = config.cpus.map(_ => 2.assumeRefined),
          memory = config.memory.map(_ => 4.assumeRefined)
        )
        wrapper.execute(reducedConfig) match
          case Right(result) =>
            println("✓ Recovery successful with reduced resources")
            result
          case Left(error) =>
            println(s"✗ Recovery failed: ${error.getMessage}")
            throw new RuntimeException(error.getMessage)

      case Left(error) =>
        throw new RuntimeException(error.getMessage)

  /**
   * Example 10: Monitoring and logging
   */
  trait WorkflowMonitor:
    def onStart(config: WorkflowConfig): Unit
    def onComplete(result: NextflowResult): Unit
    def onError(error: NextflowError): Unit

  class LoggingMonitor extends WorkflowMonitor:
    def onStart(config: WorkflowConfig): Unit =
      println(s"[MONITOR] Starting workflow: ${config.workflowPath}")
      println(s"[MONITOR] Parameters: ${config.params}")

    def onComplete(result: NextflowResult): Unit =
      println(s"[MONITOR] Workflow completed: exit code ${result.exitCode}")
      result.sessionId.foreach(id => println(s"[MONITOR] Session ID: $id"))

    def onError(error: NextflowError): Unit =
      println(s"[MONITOR] Workflow failed: ${error.getMessage}")

  def example10_Monitoring(config: WorkflowConfig, monitor: WorkflowMonitor): Either[NextflowError, NextflowResult] =
    println("\n=== Example 10: Monitoring ===")

    monitor.onStart(config)

    val wrapper = NextflowWrapper()
    val result = wrapper.execute(config)

    result match
      case Right(result) =>
        monitor.onComplete(result)
      case Left(error) =>
        monitor.onError(error)

    result

/**
 * Main entry point for advanced examples
 */
@main def runAdvancedExamples(): Unit =
  println("Nextflow Scala Wrapper - Advanced Examples")
  println("=" * 50)

  import scala.concurrent.ExecutionContext.Implicits.global

  // Example 2: Sequential pipeline
  AdvancedUsage.example2_SequentialPipeline()

  // Example 4: Retry logic
  val config = WorkflowConfig("test.nf".assumeRefined)
  AdvancedUsage.example4_RetryWithBackoff(config)

  // Example 5: Factory pattern
  AdvancedUsage.example5_FactoryPattern()

  // Example 6: DSL
  AdvancedUsage.example6_DSL()

  // Example 8: Parameter validation
  AdvancedUsage.example8_ParameterValidation()

  // Example 10: Monitoring
  val monitor = new AdvancedUsage.LoggingMonitor()
  AdvancedUsage.example10_Monitoring(config, monitor)

  println("\n" + "=" * 50)
  println("Advanced examples completed!")
