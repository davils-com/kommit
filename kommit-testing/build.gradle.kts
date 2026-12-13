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
        description = "Test support for code built on kommit: real temporary repositories with files, commits, " +
            "branches, tags and a bare remote; keep it out of production class paths."
    }
}

dependencies {
    commonMainApi(project(":kommit-core"))
    commonMainApi(libs.knot.process)
    commonMainApi(libs.kotlinx.io.core)
}

val testConfigurations: Set<String> = setOf("commonUnitTestImplementation", "jvmUnitTestImplementation")

configurations.matching { configuration -> configuration.name in testConfigurations }.configureEach {
    dependencies.add(project.dependencies.create(libs.kotlinx.coroutines.test.get()))
}
