#!/usr/bin/env nextflow

/*
 * Simple Hello World workflow for testing the Scala wrapper
 */

params.greeting = 'Hello'
params.name = 'World'

println "${params.greeting}, ${params.name}!"

workflow {
    Channel.of('Nextflow', 'Scala 3', 'Iron Types')
        | map { it -> "${params.greeting}, ${it}!" }
        | view
}
