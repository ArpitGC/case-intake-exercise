package dev.caseintake.extraction;

import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;

/** Pretty JSON with "\n" line endings on every OS, so files written on Windows match the committed ones byte for byte. */
public final class PrettyJson {
    private static final DefaultPrettyPrinter PRINTER = new DefaultPrettyPrinter()
            .withObjectIndenter(new DefaultIndenter("  ", "\n"));

    private PrettyJson() {
    }

    public static ObjectWriter writer(ObjectMapper mapper) {
        return mapper.writer(PRINTER);
    }
}
