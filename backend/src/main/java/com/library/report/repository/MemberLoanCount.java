package com.library.report.repository;

/** A member and how many loans they checked out in a period. */
public record MemberLoanCount(Long memberId, String fullName, String email, long loanCount) {}
