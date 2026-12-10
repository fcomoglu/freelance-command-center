package com.freelancecommandcenter.ai.api;

import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.Objects;

/**
 * One request to the language model.
 *
 * @param workspace whose usage the call counts toward
 * @param task names the kind of work, for usage records and the configured effort ({@code fcc.ai.efforts.<task>})
 * @param instructions what the model does; the same for every call of a task, so it is cached
 * @param context stable input placed after the instructions and cached with them, such as the user's profile
 * @param input what changes from call to call
 * @param answer the type the answer is parsed into; its JSON schema is derived from the type
 */
public record Prompt<T>(
        WorkspaceId workspace, String task, String instructions, String context, String input, Class<T> answer) {

    public Prompt {
        Objects.requireNonNull(workspace, "workspace");
        Objects.requireNonNull(task, "task");
        Objects.requireNonNull(instructions, "instructions");
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(answer, "answer");
    }
}
