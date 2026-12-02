package com.smartmart.inventory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.StringReader;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.smartmart.inventory.service.CsvRecords.CsvFormatException;
import com.smartmart.inventory.service.CsvRecords.CsvRecord;

class CsvRecordsTest {

    private static List<CsvRecord> read(String text) throws Exception {
        return CsvRecords.read(new StringReader(text));
    }

    @Test
    void readsPlainRecordsWithTheirLines() throws Exception {
        assertThat(read("a,b\n1,2\n"))
                .containsExactly(new CsvRecord(1, List.of("a", "b")), new CsvRecord(2, List.of("1", "2")));
    }

    @Test
    void acceptsWindowsLineEndingsAByteOrderMarkAndNoFinalNewline() throws Exception {
        assertThat(read("﻿a,b\r\n1,2"))
                .containsExactly(new CsvRecord(1, List.of("a", "b")), new CsvRecord(2, List.of("1", "2")));
    }

    @Test
    void quotedValuesKeepCommasQuotesAndLineBreaks() throws Exception {
        List<CsvRecord> records = read("\"Juice, 250 ml\",\"say \"\"hi\"\"\",\"two\nlines\"\nnext,,\n");

        assertThat(records.get(0).values()).containsExactly("Juice, 250 ml", "say \"hi\"", "two\nlines");
        assertThat(records.get(1)).isEqualTo(new CsvRecord(3, List.of("next", "", "")));
    }

    @Test
    void blankLinesAreBlankRecords() throws Exception {
        assertThat(read("a\n\n,\n")).extracting(CsvRecord::isBlank).containsExactly(false, true, true);
    }

    @Test
    void anUnclosedQuoteIsRefusedWithItsLine() {
        assertThatThrownBy(() -> read("a\n\"open\n"))
                .isInstanceOf(CsvFormatException.class)
                .satisfies(e -> assertThat(((CsvFormatException) e).line()).isEqualTo(2));
    }

    @Test
    void emptyTextHasNoRecords() throws Exception {
        assertThat(read("")).isEmpty();
    }
}
