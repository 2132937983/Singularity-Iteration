// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.client.lattice;

import com.miophas.singularity_iteration.common.lattice.view.Detail;
import org.jetbrains.annotations.Nullable;

/** 0.1.11.482: the setting for how much the lattice draws. */
public enum LatticeDetail {
    AUTO(null), PLAIN(Detail.PLAIN), LEAN(Detail.LEAN), NORMAL(Detail.NORMAL), FULL(Detail.FULL);

    /** Null: it goes by how long the pictures take. */
    final @Nullable Detail fixed;

    LatticeDetail(@Nullable Detail fixed) { this.fixed = fixed; }
}
