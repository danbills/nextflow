# Nextflow Scala 3 Wrapper with Iron Types

A type-safe Scala 3 wrapper for [Nextflow](https://www.nextflow.io/) that provides compile-time validation using [Iron types](https://github.com/Iltotore/iron).

## Features

- ✅ **Type Safety**: Compile-time validation with Iron types
- ✅ **Idiomatic Scala 3**: Modern Scala 3 features (enums, extension methods, etc.)
- ✅ **Either-based Error Handling**: Functional error handling without exceptions
- ✅ **Java Interop**: Seamless integration with Nextflow's Java/Groovy APIs
- ✅ **Multiple APIs**: Support for both CLI and programmatic execution
- ✅ **Builder Pattern**: Fluent configuration DSL
- ✅ **Null Safety**: Proper handling of nullable Java APIs

## Quick Start

### Prerequisites

- Java 17 or later
- Scala 3.3.1 or later
- SBT 1.9.7 or later
- Nextflow compiled (run `make compile` in the root directory)

### Installation

1. **Compile Nextflow modules** (from the project root):
   ```bash
   cd /path/to/nextflow
   make compile
   ```

2. **Build the Scala wrapper**:
   ```bash
   cd scala-wrapper
   sbt compile
   ```

3. **Run examples**:
   ```bash
   sbt "runMain runExamples"
   ```

### Add to Your Project

Add to your `build.sbt`:

```scala
libraryDependencies += "io.nextflow" %% "nextflow-scala-wrapper" % "0.1.0-SNAPSHOT"
```

## Usage Examples

### Basic Usage

```scala
import nextflow.wrapper.*
import nextflow.wrapper.Types.*
import io.github.iltotore.iron.*

// Simple execution with compile-time path validation
val workflowPath: WorkflowPath = "pipeline.nf".assumeRefined
val result = NextflowWrapper.run(workflowPath)

result match
  case Right(result) =>
    println(s"Success! Exit code: ${result.exitCode}")
  case Left(error) =>
    println(s"Failed: ${error.getMessage}")
```

### With Parameters

```scala
val params = Map(
  "input" -> "/data/samples.csv",
  "outdir" -> "/results",
  "threads" -> "8"
)

val result = NextflowWrapper.run(
  workflowPath = "analysis.nf".assumeRefined,
  params = params
)
```

### Using Configuration Builder

```scala
import Types.Unsafe.*

val config = WorkflowConfig.builder("pipeline.nf".assumeRefined)
  .withParam("input", "data/*.fastq")
  .withParam("outdir", "results")
  .withProfile("docker".assumeRefined)
  .withCpus(4.assumeRefined)
  .withMemory(8.assumeRefined)
  .withContainer("biocontainers/pipeline:latest".assumeRefined)
  .build()

val result = NextflowWrapper.execute(config)
```

### Runtime Validation

```scala
// Validate user input at runtime
val userInput = "my_workflow.nf"

val result = for
  validPath <- Types.Validated.workflowPath(userInput)
    .left.map(err => NextflowError.ConfigurationError(err))
  execResult <- NextflowWrapper.run(validPath)
yield execResult
```

### Resume Previous Execution

```scala
val sessionId: SessionId =
  "12345678-1234-1234-1234-123456789abc".assumeRefined

val wrapper = NextflowWrapper()
val result = wrapper.resume(
  workflowPath = "pipeline.nf".assumeRefined,
  sessionId = sessionId
)
```

### Named Workflow Entry Points

```scala
val config = WorkflowConfig(
  workflowPath = "workflows.nf".assumeRefined,
  entryName = Some("preprocessing".assumeRefined),
  params = Map("mode" -> "fast")
)

val result = NextflowWrapper.execute(config)
```

## Iron Types

The wrapper uses Iron types for compile-time validation of common parameters:

| Type | Constraint | Example |
|------|-----------|---------|
| `WorkflowPath` | Non-empty, ends with `.nf` | `"pipeline.nf"` |
| `ConfigPath` | Non-empty, ends with `.config` | `"nextflow.config"` |
| `SessionId` | UUID format | `"12345678-1234-..."` |
| `ProcessName` | Valid identifier | `"my_process"` |
| `ProfileName` | Alphanumeric + dash | `"docker"` |
| `CpuCount` | Positive integer | `8` |
| `MemoryGb` | Positive integer | `16` |
| `ContainerImage` | Non-empty string | `"ubuntu:latest"` |
| `EntryName` | Valid identifier | `"main"` |

### Creating Validated Values

**Compile-time (unsafe, assumes valid)**:
```scala
import Types.Unsafe.*
val path: WorkflowPath = "pipeline.nf".assumeRefined
```

**Runtime validation**:
```scala
import Types.Validated.*
val path: Either[String, WorkflowPath] =
  workflowPath("pipeline.nf")
```

## Advanced Patterns

### Async Execution

```scala
import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

def runAsync(config: WorkflowConfig): Future[NextflowResult] =
  Future {
    NextflowWrapper.execute(config) match
      case Right(result) => result
      case Left(error) => throw new RuntimeException(error.getMessage)
  }
```

### Sequential Pipeline

```scala
val workflows = List(
  "step1.nf".assumeRefined,
  "step2.nf".assumeRefined,
  "step3.nf".assumeRefined
)

val results = workflows.foldLeft(Right(List.empty): Either[NextflowError, List[NextflowResult]]) {
  case (Right(results), workflow) =>
    NextflowWrapper.run(workflow).map(r => results :+ r)
  case (left, _) => left
}
```

### Retry with Backoff

```scala
def retryWithBackoff(
  config: WorkflowConfig,
  maxRetries: Int = 3,
  initialDelay: Int = 1000
): Either[NextflowError, NextflowResult] = {
  def attempt(retries: Int, delay: Int): Either[NextflowError, NextflowResult] =
    NextflowWrapper.execute(config) match
      case Right(result) => Right(result)
      case Left(error) if retries > 0 =>
        Thread.sleep(delay)
        attempt(retries - 1, delay * 2)
      case Left(error) => Left(error)

  attempt(maxRetries, initialDelay)
}
```

### Workflow DSL

```scala
class WorkflowDSL:
  private var steps: List[(String, WorkflowConfig)] = List.empty

  def step(name: String)(config: WorkflowConfig): WorkflowDSL =
    steps = steps :+ (name, config)
    this

  def execute(): Either[NextflowError, Map[String, NextflowResult]] =
    // Execute all steps in sequence
    ???

// Usage
new WorkflowDSL()
  .step("preprocess") { WorkflowConfig("preprocess.nf".assumeRefined) }
  .step("analyze") { WorkflowConfig("analyze.nf".assumeRefined) }
  .step("report") { WorkflowConfig("report.nf".assumeRefined) }
  .execute()
```

### Integration with Cats Effect

```scala
import cats.effect.IO

def runIO(config: WorkflowConfig): IO[NextflowResult] =
  IO.blocking {
    NextflowWrapper.execute(config)
  }.flatMap {
    case Right(result) => IO.pure(result)
    case Left(error) => IO.raiseError(new RuntimeException(error.getMessage))
  }
```

## Error Handling

The wrapper provides typed errors via the `NextflowError` enum:

```scala
enum NextflowError:
  case WorkflowNotFound(path: String)
  case ConfigurationError(message: String)
  case ExecutionError(message: String, cause: Option[Throwable])
  case ScriptCompilationError(message: String)
  case RuntimeError(message: String, cause: Option[Throwable])
  case UnknownError(cause: Throwable)
```

Pattern match on errors for specific handling:

```scala
result match
  case Right(result) =>
    println("Success!")

  case Left(NextflowError.WorkflowNotFound(path)) =>
    println(s"File not found: $path")

  case Left(NextflowError.ScriptCompilationError(msg)) =>
    println(s"Syntax error: $msg")

  case Left(error) =>
    println(s"Error: ${error.getMessage}")
```

## API Reference

### NextflowWrapper

Main API for executing workflows:

- `execute(config: WorkflowConfig): Either[NextflowError, NextflowResult]`
- `run(workflowPath: WorkflowPath, params: Map[String, String]): Either[NextflowError, NextflowResult]`
- `resume(workflowPath: WorkflowPath, sessionId: SessionId, params: Map[String, String]): Either[NextflowError, NextflowResult]`
- `executeCLI(args: Array[String]): Either[NextflowError, NextflowResult]`

### WorkflowConfig

Configuration for workflow execution:

- `workflowPath: WorkflowPath` - Path to .nf file (required)
- `params: Map[String, String]` - Pipeline parameters
- `profiles: List[ProfileName]` - Configuration profiles
- `configFiles: List[ConfigPath]` - Additional config files
- `workDir: Option[WorkDir]` - Working directory
- `resume: Option[SessionId]` - Session to resume
- `entryName: Option[EntryName]` - Named workflow entry
- `containerImage: Option[ContainerImage]` - Container image
- `cpus: Option[CpuCount]` - CPU count
- `memory: Option[MemoryGb]` - Memory in GB
- `revision: Option[Revision]` - Git revision

### NextflowResult

Result of execution:

- `exitCode: Int` - Exit code (0 = success)
- `output: Option[Any]` - Script output
- `sessionId: Option[String]` - Execution session ID
- `isSuccess: Boolean` - True if exit code is 0
- `isFailure: Boolean` - True if exit code is non-zero

## Examples

See the `examples/` directory for complete working examples:

- **BasicUsage.scala**: 10 basic usage patterns
- **AdvancedUsage.scala**: 10 advanced integration patterns

Run examples:
```bash
sbt "runMain runExamples"
sbt "runMain runAdvancedExamples"
```

## Architecture

```
┌─────────────────────────────────┐
│   Your Scala 3 Application     │
│  (with Iron Type Validation)    │
└────────────┬────────────────────┘
             │
             ▼
┌─────────────────────────────────┐
│   NextflowWrapper (Scala 3)     │
│   - Type-safe API               │
│   - Error handling (Either)     │
│   - Java collection conversion  │
└────────────┬────────────────────┘
             │
             ▼
┌─────────────────────────────────┐
│   Nextflow API (Groovy/Java)    │
│   - ScriptRunner                │
│   - Session                     │
│   - Launcher                    │
└─────────────────────────────────┘
```

## Building

```bash
# Compile
sbt compile

# Run tests
sbt test

# Create fat JAR
sbt assembly

# Format code
sbt scalafmt

# Run examples
sbt "runMain runExamples"
```

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests
5. Submit a pull request

## License

Apache License 2.0 - See LICENSE file for details

## Resources

- [Nextflow Documentation](https://www.nextflow.io/docs/latest/)
- [Iron Types Documentation](https://github.com/Iltotore/iron)
- [Scala 3 Documentation](https://docs.scala-lang.org/scala3/)

## Support

- GitHub Issues: [nextflow-io/nextflow](https://github.com/nextflow-io/nextflow/issues)
- Nextflow Slack: [nextflow.io/slack](https://www.nextflow.io/slack.html)
