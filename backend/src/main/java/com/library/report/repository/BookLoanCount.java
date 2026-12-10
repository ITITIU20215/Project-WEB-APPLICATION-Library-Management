package com.library.report.repository;

/** A book and how many loans of it were checked out in a period. */
public record BookLoanCount(Long bookId, String title, long loanCount) {}
