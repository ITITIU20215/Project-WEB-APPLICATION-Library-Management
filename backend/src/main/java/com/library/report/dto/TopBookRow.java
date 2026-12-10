package com.library.report.dto;

/** A row of {@code GET /reports/top-books} (BR-4), ranked from 1. */
public record TopBookRow(int rank, ReportBook book, long loanCount) {}
