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

import nextflow.wrapper.Types.*
import scala.jdk.CollectionConverters.*

/**
 * Configuration for Nextflow workflow execution.
 *
 * This is a type-safe wrapper around Nextflow configuration options,
 * using iron types for compile-time validation.
 */
case class WorkflowConfig(
  workflowPath: WorkflowPath,
  params: Map[String, String] = Map.empty,
  profiles: List[ProfileName] = List.empty,
  configFiles: List[ConfigPath] = List.empty,
  workDir: Option[WorkDir] = None,
  resume: Option[SessionId] = None,
  entryName: Option[EntryName] = None,
  containerImage: Option[ContainerImage] = None,
  cpus: Option[CpuCount] = None,
  memory: Option[MemoryGb] = None,
  revision: Option[Revision] = None
):

  /**
   * Convert to Java Map for Nextflow CLI parameters
   */
  def toCliParamsMap: java.util.Map[String, AnyRef] =
    params.asJava

  /**
   * Convert to Java Map for Nextflow config parameters
   */
  def toConfigMap: java.util.Map[String, AnyRef] =
    val configMap = scala.collection.mutable.Map.empty[String, AnyRef]

    workDir.foreach(dir => configMap += ("workDir" -> dir))
    resume.foreach(id => configMap += ("resume" -> id))
    containerImage.foreach(img => configMap += ("container" -> img))
    cpus.foreach(c => configMap += ("cpus" -> Integer.valueOf(c)))
    memory.foreach(m => configMap += ("memory" -> s"${m}GB"))

    configMap.toMap.asJava

  /**
   * Convert profiles to comma-separated string
   */
  def profilesString: Option[String] =
    if profiles.isEmpty then None
    else Some(profiles.mkString(","))

  /**
   * Validate that the workflow file exists
   */
  def validateWorkflowExists(): Either[String, Unit] =
    import java.nio.file.{Files, Paths}
    val path = Paths.get(workflowPath)
    if Files.exists(path) then Right(())
    else Left(s"Workflow file does not exist: $workflowPath")

/**
 * Companion object with builder methods
 */
object WorkflowConfig:

  /**
   * Create a minimal config with just a workflow path
   */
  def apply(workflowPath: WorkflowPath): WorkflowConfig =
    new WorkflowConfig(workflowPath)

  /**
   * Builder pattern for creating configs
   */
  class Builder(workflowPath: WorkflowPath):
    private var params: Map[String, String] = Map.empty
    private var profiles: List[ProfileName] = List.empty
    private var configFiles: List[ConfigPath] = List.empty
    private var workDir: Option[WorkDir] = None
    private var resume: Option[SessionId] = None
    private var entryName: Option[EntryName] = None
    private var containerImage: Option[ContainerImage] = None
    private var cpus: Option[CpuCount] = None
    private var memory: Option[MemoryGb] = None
    private var revision: Option[Revision] = None

    def withParam(key: String, value: String): Builder =
      params += (key -> value)
      this

    def withParams(newParams: Map[String, String]): Builder =
      params ++= newParams
      this

    def withProfile(profile: ProfileName): Builder =
      profiles :+= profile
      this

    def withProfiles(newProfiles: List[ProfileName]): Builder =
      profiles ++= newProfiles
      this

    def withConfigFile(config: ConfigPath): Builder =
      configFiles :+= config
      this

    def withWorkDir(dir: WorkDir): Builder =
      workDir = Some(dir)
      this

    def withResume(sessionId: SessionId): Builder =
      resume = Some(sessionId)
      this

    def withEntryName(name: EntryName): Builder =
      entryName = Some(name)
      this

    def withContainer(image: ContainerImage): Builder =
      containerImage = Some(image)
      this

    def withCpus(count: CpuCount): Builder =
      cpus = Some(count)
      this

    def withMemory(gb: MemoryGb): Builder =
      memory = Some(gb)
      this

    def withRevision(rev: Revision): Builder =
      revision = Some(rev)
      this

    def build(): WorkflowConfig =
      WorkflowConfig(
        workflowPath = workflowPath,
        params = params,
        profiles = profiles,
        configFiles = configFiles,
        workDir = workDir,
        resume = resume,
        entryName = entryName,
        containerImage = containerImage,
        cpus = cpus,
        memory = memory,
        revision = revision
      )

  def builder(workflowPath: WorkflowPath): Builder =
    new Builder(workflowPath)
