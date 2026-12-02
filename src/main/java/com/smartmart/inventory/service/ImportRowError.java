package com.smartmart.inventory.service;

/**
 * One problem in an import file, written for the person who uploaded it.
 *
 * @param line   the file line, counted from 1 with the header as line 1
 * @param column the column name, or null when the problem is with the whole row or file
 */
public record ImportRowError(int line, String column, String message) {
}
