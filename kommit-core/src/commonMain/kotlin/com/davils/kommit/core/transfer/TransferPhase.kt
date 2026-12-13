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

package com.davils.kommit.core.transfer

/**
 * The step of a transfer that a [TransferProgress] reports, named as git writes it.
 *
 * @since 1.0.0
 */
public enum class TransferPhase(internal val label: String) {
    /**
     * Finding the objects to send.
     *
     * @since 1.0.0
     */
    Enumerating("Enumerating objects"),

    /**
     * Counting the objects to send.
     *
     * @since 1.0.0
     */
    Counting("Counting objects"),

    /**
     * Compressing the objects to send.
     *
     * @since 1.0.0
     */
    Compressing("Compressing objects"),

    /**
     * Receiving objects over the network.
     *
     * @since 1.0.0
     */
    Receiving("Receiving objects"),

    /**
     * Unpacking received objects one by one.
     *
     * @since 1.0.0
     */
    Unpacking("Unpacking objects"),

    /**
     * Resolving the deltas of received objects.
     *
     * @since 1.0.0
     */
    Resolving("Resolving deltas"),

    /**
     * Writing objects to the remote.
     *
     * @since 1.0.0
     */
    Writing("Writing objects"),

    /**
     * Writing the files of the working tree.
     *
     * @since 1.0.0
     */
    Updating("Updating files"),
}
