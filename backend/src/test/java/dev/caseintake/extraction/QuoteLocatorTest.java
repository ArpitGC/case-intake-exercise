package dev.caseintake.extraction;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class QuoteLocatorTest {

    @Test
    void findsExactQuoteWithCodePointOffsets() {
        String text = "Dear Colleague,\nMrs M.K., a 54-year-old woman";
        QuoteLocator.Span span = new QuoteLocator(text).locate("54-year-old woman").orElseThrow();
        assertThat(text.substring(span.start(), span.end())).isEqualTo("54-year-old woman");
        assertThat(span.page()).isNull();
    }

    @Test
    void ignoresCaseWhitespaceRunsAndTrailingFullStop() {
        String text = "The rash   and the facial\n swelling resolved.";
        QuoteLocator.Span span = new QuoteLocator(text).locate("RASH and the facial swelling resolved.").orElseThrow();
        assertThat(span.quote()).isEqualTo("rash   and the facial\n swelling resolved");
        assertThat(text.substring(span.start(), span.end())).isEqualTo(span.quote());
    }

    @Test
    void treatsDashVariantsAndCurlyApostropheAsEqual() {
        String text = "piperacillin–tazobactam and the patient’s dose";
        QuoteLocator locator = new QuoteLocator(text);
        assertThat(locator.locate("piperacillin-tazobactam")).isPresent();
        assertThat(locator.locate("patient's dose")).isPresent();
    }

    @Test
    void countsCodePointsNotUtf16Units() {
        String text = "😀 emoji then rash";
        QuoteLocator.Span span = new QuoteLocator(text).locate("rash").orElseThrow();
        assertThat(span.start()).isEqualTo(text.codePointCount(0, text.indexOf("rash")));
    }

    @Test
    void rejectsMissingAndTooShortQuotes() {
        QuoteLocator locator = new QuoteLocator("Sex: Male");
        assertThat(locator.locate("female")).isEmpty();
        assertThat(locator.locate("M")).isEmpty();
        assertThat(locator.locate(null)).isEmpty();
    }

    @Test
    void reportsPageFromPageMarkers() {
        String text = "Header\n  Page 1 of 2\nfirst page text\n  Page 2 of 2\nsecond page text";
        QuoteLocator locator = new QuoteLocator(text);
        assertThat(locator.locate("first page text").orElseThrow().page()).isEqualTo(1);
        assertThat(locator.locate("second page text").orElseThrow().page()).isEqualTo(2);
        assertThat(locator.locate("Header").orElseThrow().page()).isEqualTo(1);
    }
}
