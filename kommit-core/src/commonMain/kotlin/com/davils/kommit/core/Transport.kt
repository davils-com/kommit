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

/**
 * A way git reaches a remote, for [GitBuilder.transports]. The `ext` transport, which runs an arbitrary command, is
 * never allowed.
 *
 * @property protocol the name git gives the transport in `protocol.<name>.allow`.
 * @since 1.0.0
 */
public enum class Transport(public val protocol: String) {
    /**
     * HTTP over TLS.
     *
     * @since 1.0.0
     */
    Https("https"),

    /**
     * Plain HTTP, without encryption.
     *
     * @since 1.0.0
     */
    Http("http"),

    /**
     * SSH, through the SSH client of the machine.
     *
     * @since 1.0.0
     */
    Ssh("ssh"),

    /**
     * The git protocol, without encryption or authentication.
     *
     * @since 1.0.0
     */
    Git("git"),

    /**
     * A repository on a local or mounted file system. A submodule may not use it unless the user asked for it.
     *
     * @since 1.0.0
     */
    File("file"),
}
