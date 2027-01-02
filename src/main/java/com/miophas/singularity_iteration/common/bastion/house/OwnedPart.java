// SPDX-License-Identifier: Apache-2.0
package com.miophas.singularity_iteration.common.bastion.house;

import java.util.UUID;

/**
 * 0.1.11.483 (BASTION III): a part of a base that belongs to somebody. Who puts it down by hand owns it; a machine that places blocks owns nothing. The Blueprint Builder works for
 * somebody, and says for whom: what it builds is connected when it stands, as if he had put it there himself.
 */
public interface OwnedPart {
    /** It was built for {@code owner}. Does nothing when it is somebody's already. */
    void builtFor(UUID owner, String name);
}
