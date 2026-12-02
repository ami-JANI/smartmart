package com.smartmart.inventory.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads comma-separated values as RFC 4180 describes them: fields may be
 * quoted, a quoted field may hold commas, line breaks and doubled quotes, and
 * lines end with LF or CRLF. A byte order mark at the start is ignored.
 */
final class CsvRecords {

    /** One record and the file line it starts on, counted from 1. */
    record CsvRecord(int line, List<String> values) {

        boolean isBlank() {
            return values.stream().allMatch(String::isBlank);
        }
    }

    /** The text is not valid CSV. */
    static final class CsvFormatException extends Exception {

        private final int line;

        CsvFormatException(int line, String message) {
            super(message);
            this.line = line;
        }

        int line() {
            return line;
        }
    }

    private static final char QUOTE = '"';
    private static final char BYTE_ORDER_MARK = '﻿';

    private final BufferedReader in;
    private final List<CsvRecord> records = new ArrayList<>();
    private List<String> values = new ArrayList<>();
    private final StringBuilder field = new StringBuilder();
    private int line = 1;
    private int recordLine = 1;

    private CsvRecords(Reader in) {
        this.in = new BufferedReader(in);
    }

    static List<CsvRecord> read(Reader in) throws IOException, CsvFormatException {
        return new CsvRecords(in).readAll();
    }

    private List<CsvRecord> readAll() throws IOException, CsvFormatException {
        int c = in.read();
        if (c == BYTE_ORDER_MARK) {
            c = in.read();
        }
        boolean pending = false;
        while (c != -1) {
            pending = true;
            if (c == QUOTE && field.isEmpty()) {
                readQuoted();
            } else if (c == ',') {
                endField();
            } else if (c == '\n') {
                endRecord();
                pending = false;
                line++;
                recordLine = line;
            } else if (c != '\r') {
                field.append((char) c);
            }
            c = in.read();
        }
        if (pending) {
            endRecord();
        }
        return records;
    }

    // Reads up to the closing quote; a doubled quote inside stands for one quote.
    private void readQuoted() throws IOException, CsvFormatException {
        int start = line;
        int c = in.read();
        while (true) {
            if (c == -1) {
                throw new CsvFormatException(start, "A quoted value is not closed");
            }
            if (c == QUOTE) {
                in.mark(1);
                int next = in.read();
                if (next != QUOTE) {
                    in.reset();
                    return;
                }
            } else if (c == '\n') {
                line++;
            }
            field.append((char) c);
            c = in.read();
        }
    }

    private void endField() {
        values.add(field.toString());
        field.setLength(0);
    }

    private void endRecord() {
        endField();
        records.add(new CsvRecord(recordLine, List.copyOf(values)));
        values = new ArrayList<>();
    }
}
