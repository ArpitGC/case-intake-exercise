package dev.caseintake.llm;

/**
 * One model call.
 *
 * @param key          stable name of the call, used to file its recording, e.g. {@code D04.extract}.
 *                     It does not depend on the prompt text, so a catalog change can still replay old recordings.
 * @param systemPrompt the instructions
 * @param userPrompt   the task, including the document wrapped as data
 */
public record LlmRequest(String key, String systemPrompt, String userPrompt) {
}
