package com.library.report.dto;

import com.library.common.PageResponse;

/** {@code GET /reports/active-members} (BR-5): how many members borrowed in the period, and the paged list. */
public record ActiveMembersResponse(long count, PageResponse<Row> members) {

    public record Row(Member member, long loanCount) {}

    public record Member(Long id, String fullName, String email) {}
}
