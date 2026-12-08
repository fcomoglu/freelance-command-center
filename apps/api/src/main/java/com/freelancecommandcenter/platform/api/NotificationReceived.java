package com.freelancecommandcenter.platform.api;

import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.Objects;

/**
 * Published for every platform notification read from an e-mail a workspace forwarded. The same notification can be
 * published again, so handlers must be idempotent.
 */
public record NotificationReceived(PlatformNotification notification, WorkspaceId workspaceId) {

    public NotificationReceived {
        Objects.requireNonNull(notification, "notification");
        Objects.requireNonNull(workspaceId, "workspaceId");
    }
}
