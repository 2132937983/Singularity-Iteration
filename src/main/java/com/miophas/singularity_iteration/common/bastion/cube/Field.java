// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.cube;

/** 0.1.11.488 (BASTION IV): the blocks around, as {@link Cell}s. The world is one of these, a blueprint another, and so are the offline pictures and the tests. */
@FunctionalInterface
public interface Field {
    int at(int x, int y, int z);
}
