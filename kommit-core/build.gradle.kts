/*
 * Copyright 2026 Davils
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

plugins {
    id("kommit.host-library")
}

kreate {
    project {
        description = "Git for Kotlin on the JVM and Kotlin/Native: repositories, status, history, diffs, branches, tags, remotes, " +
            "fetch, pull and push over the installed git, with typed results, bounded output and no shell."
    }
}

dependencies {
    commonMainApi(libs.kore.core)
    commonMainApi(libs.kore.kheck)
    commonMainApi(libs.knot.process)
    commonMainApi(libs.knot.environment)
    commonMainApi(libs.kollect.core)
    commonMainApi(libs.kotlinx.coroutines.core)
    commonMainApi(libs.kotlinx.io.bytestring)
    commonMainImplementation(libs.kotlinx.io.core)
}

val testConfigurations: Set<String> = setOf("commonUnitTestImplementation", "nativeTestImplementation", "jvmIntegrationTestImplementation")

configurations.matching { configuration -> configuration.name in testConfigurations }.configureEach {
    dependencies.add(project.dependencies.project(mapOf("path" to ":kommit-testing")))
    dependencies.add(project.dependencies.create(libs.kotlinx.coroutines.test.get()))
    dependencies.add(project.dependencies.create(libs.knot.testing.get()))
}
