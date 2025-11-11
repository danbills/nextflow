# Quick Start Guide

Get started with the Nextflow Scala 3 wrapper in 5 minutes!

## Prerequisites

```bash
# Check Java version (17+ required)
java -version

# Check Scala version (3.3.1+ recommended)
scala -version

# Check SBT version (1.9.7+ recommended)
sbt --version
```

## Step 1: Compile Nextflow

From the Nextflow project root:

```bash
cd /path/to/nextflow
make compile
```

This compiles the Nextflow modules that the Scala wrapper depends on.

## Step 2: Setup Scala Project

```bash
cd scala-wrapper
sbt compile
```

## Step 3: Your First Workflow

Create `hello.nf`:

```groovy
#!/usr/bin/env nextflow

params.greeting = "Hello"
params.name = "World"

println "${params.greeting}, ${params.name}!"
```

Create `FirstWorkflow.scala`:

```scala
import nextflow.wrapper.*
import nextflow.wrapper.Types.*
import io.github.iltotore.iron.*

@main def firstWorkflow(): Unit =
  // Type-safe workflow path (validated at compile time)
  val workflow: WorkflowPath = "hello.nf".assumeRefined

  // Execute with parameters
  val result = NextflowWrapper.run(
    workflowPath = workflow,
    params = Map(
      "greeting" -> "Hello from Scala 3",
      "name" -> "Iron Types"
    )
  )

  // Handle result with Either
  result match
    case Right(result) =>
      println(s"✓ Success! Exit code: ${result.exitCode}")
      result.sessionId.foreach(id => println(s"Session: $id"))

    case Left(error) =>
      println(s"✗ Failed: ${error.getMessage}")
```

Run it:

```bash
sbt "runMain firstWorkflow"
```

## Step 4: Add Type Safety

The wrapper uses Iron types for compile-time validation:

```scala
import nextflow.wrapper.Types.*

// ✓ Valid - compiles
val validPath: WorkflowPath = "pipeline.nf".assumeRefined

// ✗ Invalid - won't compile!
// val invalidPath: WorkflowPath = "pipeline.txt".assumeRefined
//                                 ^^^ compile error!

// ✓ Valid positive integer
val cpus: CpuCount = 8.assumeRefined

// ✗ Invalid - won't compile!
// val invalidCpus: CpuCount = -1.assumeRefined
//                             ^^ compile error!
```

## Step 5: Runtime Validation

For user input, use runtime validation:

```scala
import nextflow.wrapper.Types.Validated.*

val userInput = scala.io.StdIn.readLine("Enter workflow path: ")

val result = for
  // Validate path
  validPath <- workflowPath(userInput)
    .left.map(err => NextflowError.ConfigurationError(err))

  // Execute if valid
  execResult <- NextflowWrapper.run(validPath)
yield execResult

result match
  case Right(r) => println(s"Success: ${r.exitCode}")
  case Left(e) => println(s"Error: ${e.getMessage}")
```

## Step 6: Use Configuration Builder

For complex workflows:

```scala
val config = WorkflowConfig.builder("pipeline.nf".assumeRefined)
  .withParam("input", "/data/*.fastq")
  .withParam("outdir", "results")
  .withProfile("docker".assumeRefined)
  .withCpus(4.assumeRefined)
  .withMemory(8.assumeRefined)
  .withContainer("ubuntu:latest".assumeRefined)
  .build()

val result = NextflowWrapper.execute(config)
```

## Step 7: Error Handling

Pattern match on specific errors:

```scala
result match
  case Right(result) =>
    println("Success!")

  case Left(NextflowError.WorkflowNotFound(path)) =>
    println(s"File not found: $path")
    println("Check the path and try again")

  case Left(NextflowError.ScriptCompilationError(msg)) =>
    println(s"Syntax error in workflow: $msg")

  case Left(NextflowError.ExecutionError(msg, cause)) =>
    println(s"Execution failed: $msg")
    cause.foreach(println)

  case Left(error) =>
    println(s"Unknown error: ${error.getMessage}")
```

## Common Patterns

### Pattern 1: Simple Execution

```scala
NextflowWrapper.run("pipeline.nf".assumeRefined)
```

### Pattern 2: With Parameters

```scala
NextflowWrapper.run(
  "pipeline.nf".assumeRefined,
  Map("input" -> "data.csv")
)
```

### Pattern 3: Resume Previous Run

```scala
val wrapper = NextflowWrapper()
wrapper.resume(
  "pipeline.nf".assumeRefined,
  "12345678-1234-1234-1234-123456789abc".assumeRefined
)
```

### Pattern 4: Named Entry Point

```scala
val config = WorkflowConfig(
  workflowPath = "workflows.nf".assumeRefined,
  entryName = Some("preprocessing".assumeRefined)
)
NextflowWrapper.execute(config)
```

### Pattern 5: CLI Mode

```scala
NextflowWrapper.executeCLI("run", "pipeline.nf", "-profile", "docker")
```

## Next Steps

1. **Explore Examples**: See `examples/BasicUsage.scala` for 10 basic patterns
2. **Advanced Patterns**: Check `examples/AdvancedUsage.scala` for async, DSL, etc.
3. **Read the API Docs**: See `README.md` for full API reference
4. **Run Tests**: `sbt test` to run the test suite

## Common Issues

### Issue: "Class not found"

**Solution**: Make sure Nextflow is compiled first:
```bash
cd .. && make compile && cd scala-wrapper
```

### Issue: "Compile-time refinement failed"

**Solution**: Use `.assumeRefined` carefully or use runtime validation:
```scala
// Runtime validation (safe)
Types.Validated.workflowPath(userInput)

// Compile-time (only for literals you control)
"pipeline.nf".assumeRefined
```

### Issue: "Java version mismatch"

**Solution**: Ensure Java 17+ is active:
```bash
java -version  # should show 17 or higher
export JAVA_HOME=/path/to/java17
```

## Getting Help

- Check the [README](README.md) for detailed documentation
- See [examples/](src/main/scala/nextflow/wrapper/examples/) for working code
- Open an issue on GitHub
- Join the Nextflow Slack

## What's Next?

- Learn about [Iron Types](https://github.com/Iltotore/iron)
- Explore [Nextflow DSL2](https://www.nextflow.io/docs/latest/dsl2.html)
- Build your own workflow orchestration layer
- Contribute improvements back to the project!

Happy workflow building! 🚀
