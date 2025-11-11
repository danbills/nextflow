# Architecture

This document describes the architecture of the Nextflow Scala 3 wrapper.

## Overview

The wrapper provides a type-safe Scala 3 API for invoking Nextflow workflows, using Iron types for compile-time validation and functional error handling.

```
┌──────────────────────────────────────────────────────┐
│              User Scala Application                  │
│         (Business Logic, Orchestration)              │
└────────────────────┬─────────────────────────────────┘
                     │
                     │ Type-safe API with Iron constraints
                     │
┌────────────────────▼─────────────────────────────────┐
│           Nextflow Scala Wrapper Layer               │
│                                                       │
│  ┌─────────────┐  ┌──────────────┐  ┌────────────┐ │
│  │   Types     │  │    Config    │  │  Wrapper   │ │
│  │ (Iron defs) │  │   Builder    │  │    API     │ │
│  └─────────────┘  └──────────────┘  └────────────┘ │
│                                                       │
│  - Compile-time validation (Iron)                    │
│  - Either-based error handling                       │
│  - Java collection conversions                       │
│  - Null safety wrappers                              │
└────────────────────┬─────────────────────────────────┘
                     │
                     │ JVM Interop
                     │
┌────────────────────▼─────────────────────────────────┐
│         Nextflow Core (Groovy/Java)                  │
│                                                       │
│  ┌─────────────┐  ┌──────────────┐  ┌────────────┐ │
│  │  Launcher   │  │ScriptRunner  │  │  Session   │ │
│  │   (CLI)     │  │ (Programmatic)│  │  (State)   │ │
│  └─────────────┘  └──────────────┘  └────────────┘ │
│                                                       │
│  - Script parsing & compilation                      │
│  - Workflow execution engine                         │
│  - Process scheduling                                │
│  - Executor integration                              │
└──────────────────────────────────────────────────────┘
```

## Component Breakdown

### 1. Types Layer (`Types.scala`)

Defines refined types using Iron for compile-time validation:

```scala
type WorkflowPath = String :| (MinLength[1] & EndsWith[".nf"])
type CpuCount = Int :| Positive
type SessionId = String :| Match["[0-9a-f]{8}-..."]
```

**Responsibilities:**
- Define type constraints
- Provide validation helpers (Validated)
- Provide unsafe constructors (Unsafe)

**Key Design Decisions:**
- Use Iron's refinement types for zero-cost abstractions
- Provide both compile-time and runtime validation paths
- Keep constraints focused on format, not existence

### 2. Config Layer (`Config.scala`)

Provides type-safe configuration for workflow execution:

```scala
case class WorkflowConfig(
  workflowPath: WorkflowPath,
  params: Map[String, String],
  profiles: List[ProfileName],
  // ... other options
)
```

**Responsibilities:**
- Hold validated configuration
- Convert to Java types for Nextflow
- Provide builder API
- Validate file existence

**Key Design Decisions:**
- Immutable case class for thread safety
- Builder pattern for ergonomics
- Separate validation from construction
- Convert to Java collections only at boundary

### 3. Wrapper Layer (`NextflowWrapper.scala`)

Main API for executing workflows:

```scala
class NextflowWrapper:
  def execute(config: WorkflowConfig): Either[NextflowError, NextflowResult]
  def run(workflowPath: WorkflowPath, params: Map[String, String]): Either[NextflowError, NextflowResult]
  def resume(workflowPath: WorkflowPath, sessionId: SessionId, params: Map[String, String]): Either[NextflowError, NextflowResult]
  def executeCLI(args: Array[String]): Either[NextflowError, NextflowResult]
```

**Responsibilities:**
- Wrap Nextflow's Java/Groovy APIs
- Handle null safety
- Convert Java exceptions to typed errors
- Manage Java collection conversions
- Provide simplified API surface

**Key Design Decisions:**
- Either for error handling (no exceptions in API)
- Multiple API levels (simple → advanced)
- Companion object for static methods
- Explicit handling of each Nextflow exception type

### 4. Error Handling

```scala
enum NextflowError:
  case WorkflowNotFound(path: String)
  case ConfigurationError(message: String)
  case ExecutionError(message: String, cause: Option[Throwable])
  case ScriptCompilationError(message: String)
  case RuntimeError(message: String, cause: Option[Throwable])
  case UnknownError(cause: Throwable)
```

**Responsibilities:**
- Model all possible failure modes
- Preserve error information
- Enable pattern matching
- Provide human-readable messages

**Key Design Decisions:**
- Scala 3 enum for exhaustive matching
- Optional cause for debugging
- Map Nextflow exceptions to domain errors
- getMessage method for convenience

### 5. Result Modeling

```scala
case class NextflowResult(
  exitCode: Int,
  output: Option[Any],
  sessionId: Option[String]
):
  def isSuccess: Boolean
  def isFailure: Boolean
```

**Responsibilities:**
- Model successful execution
- Provide exit code
- Capture session information
- Wrap optional output

**Key Design Decisions:**
- Separate success/failure (Either vs Result)
- Option for nullable fields
- Convenience predicates

## Data Flow

### Programmatic Execution

```
User Code
    │
    ├─> Validate types (compile-time with Iron)
    │
    ├─> Build WorkflowConfig
    │
    ├─> Call NextflowWrapper.execute(config)
    │       │
    │       ├─> Validate workflow exists
    │       ├─> Create Nextflow ScriptRunner
    │       ├─> Convert params to Java Maps
    │       ├─> Set script path
    │       ├─> Execute workflow
    │       │       │
    │       │       ├─> Parse script
    │       │       ├─> Initialize session
    │       │       ├─> Run dataflow
    │       │       └─> Wait for completion
    │       │
    │       ├─> Extract result
    │       └─> Handle exceptions → NextflowError
    │
    └─> Pattern match on Either[NextflowError, NextflowResult]
```

### CLI Execution

```
User Code
    │
    ├─> Build CLI arguments array
    │
    ├─> Call NextflowWrapper.executeCLI(args)
    │       │
    │       ├─> Create Launcher
    │       ├─> Parse command
    │       ├─> Execute command
    │       │       │
    │       │       ├─> Dispatch to CmdRun/CmdLaunch/etc
    │       │       ├─> Create ScriptRunner
    │       │       └─> Execute workflow
    │       │
    │       ├─> Get exit code
    │       └─> Handle exceptions → NextflowError
    │
    └─> Pattern match on Either[NextflowError, NextflowResult]
```

## Thread Safety

### Wrapper Instances
- `NextflowWrapper` instances are stateless
- Safe to share across threads
- Can create multiple instances

### Nextflow Session
- `Session` is stateful (managed by Nextflow)
- One session per execution
- Created and destroyed per workflow run

### Configuration
- `WorkflowConfig` is immutable
- Safe to share and reuse

## Type Safety Guarantees

### Compile-Time
1. **Path validation**: `.nf` extension required
2. **Numeric constraints**: Positive CPUs, memory
3. **Format validation**: Session IDs, process names
4. **Profile names**: Valid characters only

### Runtime
1. **File existence**: Validated before execution
2. **Parameter types**: Checked when possible
3. **Collection conversions**: Type-safe Java interop
4. **Null handling**: Wrapped in Option

## Extension Points

### 1. Custom Error Types
Add new error cases to `NextflowError` enum

### 2. Additional Config Options
Extend `WorkflowConfig` with new fields

### 3. New Iron Types
Define in `Types.scala` for new constraints

### 4. Execution Strategies
Create wrapper classes with custom execution logic

### 5. Monitoring & Observability
Implement `WorkflowMonitor` trait (see AdvancedUsage)

## Performance Considerations

### Zero-Cost Abstractions
- Iron types compile to base types (no runtime overhead)
- Case classes are efficient value types
- Either is stack-allocated

### JVM Interop
- Collection conversions happen at boundaries only
- No unnecessary copying
- Lazy evaluation where possible

### Thread Pools
- Nextflow manages its own thread pools
- Wrapper is lightweight (no additional threads)
- Use Scala Futures/IO for async orchestration

## Design Principles

1. **Type Safety First**: Use compile-time checks when possible
2. **Functional Core**: Pure functions, immutable data
3. **Imperative Shell**: Side effects at boundaries only
4. **Explicit Errors**: No exceptions in API surface
5. **Zero Cost**: No runtime overhead for abstractions
6. **Interop Friendly**: Clean boundaries with Java/Groovy
7. **Composable**: Small, focused components
8. **Testable**: Pure functions, dependency injection

## Future Enhancements

### Short Term
- [ ] Add more Iron type constraints
- [ ] Comprehensive test suite
- [ ] Better documentation
- [ ] Error message improvements

### Medium Term
- [ ] Streaming results API
- [ ] Progress monitoring callbacks
- [ ] Better async support (fs2, ZIO)
- [ ] Metrics and observability

### Long Term
- [ ] Typed workflow DSL
- [ ] Static analysis tools
- [ ] IDE integration
- [ ] Code generation

## References

- [Iron Types](https://github.com/Iltotore/iron)
- [Nextflow Architecture](https://www.nextflow.io/docs/latest/developer/architecture.html)
- [Scala 3 Reference](https://docs.scala-lang.org/scala3/reference/)
