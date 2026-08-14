package com.familyos.ai;

import java.util.function.Supplier;

/**
 * One structured AI call: which prompt, what context, what to parse into, and
 * the canned model response used when fake mode is on.
 *
 * @param operation  usage-log operation name, e.g. "task-draft"
 * @param promptName prompt template name, resolved by {@link PromptLoader#load(String)}
 * @param context    domain context built by the calling service; lazy so that
 *                   fake mode and the cloud-off guard never pay for gathering it
 * @param outputType BeanOutputConverter target type
 * @param fakeJson   canned model response for fake mode; it still goes through
 *                   the real extract/parse path, so fake mode exercises the
 *                   same pipeline as a real provider
 */
public record AiCallRequest<T>(
        String operation,
        String promptName,
        Supplier<String> context,
        Class<T> outputType,
        Supplier<String> fakeJson) {}
