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

package com.davils.kommit.core

import com.davils.knot.environment.Environment
import com.davils.knot.environment.environment
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.fixture.settings
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val ALLOW: String = "protocol.allow"
private const val HOOKS_PATH: String = "core.hooksPath"
private const val COMMIT_SIGNING: String = "commit.gpgsign"
private const val NEVER: String = "never"
private const val NO_EDITOR: String = ":"
private const val FALSE: String = "false"
private const val ALWAYS: String = "always"
private const val HTTPS: String = "protocol.https.allow"
private const val DRIVE: String = "=C:"

private fun withDrive(base: Environment): Environment = object : Environment {
    override val names: Set<String> get() = base.names + DRIVE

    override fun variable(name: String): String? = "C:\\".takeIf { name == DRIVE } ?: base.variable(name)
}

class HardeningTest : FunSpec({
    test("git never waits for an editor, a password or a passphrase") {
        val launcher = scripted()
        launcher.repository {
            environment = environment {
                variable(name = "GIT_EDITOR", value = "vim")
                variable(name = "SSH_ASKPASS", value = "/usr/bin/ksshaskpass")
                variable(name = "GIT_ALLOW_PROTOCOL", value = "ext")
            }
        }

        val variables = launcher.commands.last().environment
        variables.variable("GIT_EDITOR") shouldBe NO_EDITOR
        variables.variable("GIT_SEQUENCE_EDITOR") shouldBe NO_EDITOR
        variables.variable("GIT_MERGE_AUTOEDIT") shouldBe "no"
        variables.variable("SSH_ASKPASS") shouldBe FALSE
        variables.variable("SSH_ASKPASS_REQUIRE") shouldBe "force"
        variables.variable("GIT_ALLOW_PROTOCOL") shouldBe null
        launcher.settings()["core.editor"] shouldBe NO_EDITOR
    }

    test("hidden variables of Windows never reach git") {
        val launcher = scripted()
        launcher.repository {
            environment = withDrive(environment { variable(name = "HOME", value = "/home/ada") })
        }

        val variables = launcher.commands.last().environment
        variables.names.contains(DRIVE) shouldBe false
        variables.variable(DRIVE) shouldBe null
        variables.variable("HOME") shouldBe "/home/ada"
    }

    test("hooks and signing follow the user by default") {
        val launcher = scripted()
        launcher.repository()

        val settings = launcher.settings()
        settings.containsKey(HOOKS_PATH) shouldBe false
        settings.containsKey(COMMIT_SIGNING) shouldBe false
        settings[ALLOW] shouldBe NEVER
        settings["protocol.ext.allow"] shouldBe NEVER
        settings[HTTPS] shouldBe ALWAYS
        settings["protocol.file.allow"] shouldBe "user"
    }

    test("hooks, signing and transports can be turned off") {
        val launcher = scripted()
        launcher.repository {
            hooks = Hooks.Disabled
            signing = Signing.Disabled
            transports = setOf(Transport.Https)
        }

        val settings = launcher.settings()
        settings[HOOKS_PATH] shouldBe "/dev/null"
        settings[COMMIT_SIGNING] shouldBe FALSE
        settings["tag.gpgsign"] shouldBe FALSE
        settings[ALLOW] shouldBe NEVER
        settings[HTTPS] shouldBe ALWAYS
        settings.containsKey("protocol.ssh.allow") shouldBe false
        settings.containsKey("protocol.file.allow") shouldBe false
    }

    test("the settings are part of the configuration") {
        val configuration = git(scripted()) {
            hooks = Hooks.Disabled
            transports = setOf(Transport.Ssh, Transport.Https)
        }.configuration

        configuration.hooks shouldBe Hooks.Disabled
        configuration.signing shouldBe Signing.User
        configuration.transports shouldBe setOf(Transport.Https, Transport.Ssh)
        Transport.File.protocol shouldBe "file"
        configuration.toString().contains("transports=[Https, Ssh]") shouldBe true
    }
})
