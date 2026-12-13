package dev.caseintake.llm;

/** A language model behind one method. Providers, recording and replay are all implementations of this. */
public interface LlmClient {

    LlmResponse complete(LlmRequest request);

    /** provider/model, as written into each output file. */
    String modelId();
}
