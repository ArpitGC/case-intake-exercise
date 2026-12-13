package dev.caseintake.pipeline;

/** A document could not be processed. The pipeline reports it and exits non-zero; it never writes a made-up output. */
public class ExtractionException extends RuntimeException {

    public ExtractionException(String message) {
        super(message);
    }
}
