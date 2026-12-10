package com.freelancecommandcenter.ai.application.port.out;

import com.freelancecommandcenter.ai.application.port.out.ModelClient.TokenUsage;
import com.freelancecommandcenter.shared.id.WorkspaceId;

/** Keeps the tokens of every call, so that cost can be reported and limited per workspace. */
public interface UsageLog {

    void record(WorkspaceId workspace, String task, String model, TokenUsage usage);
}
