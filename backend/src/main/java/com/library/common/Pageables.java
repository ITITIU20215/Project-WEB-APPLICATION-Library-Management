package com.library.common;

import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Paging helpers for list endpoints that let the caller pick the sort ({@code ?sort=title,asc}). */
public final class Pageables {

    private Pageables() {
    }

    /**
     * The same page with a sort the endpoint allows: the caller's sort when every property is in
     * {@code allowed}, else {@code fallback} when the caller gave none. An id tie-breaker is added so pages do
     * not overlap.
     *
     * @throws ApiException {@code 400 INVALID_SORT} naming the allowed properties for any other property
     */
    public static Pageable withSort(Pageable pageable, List<String> allowed, Sort fallback) {
        Sort sort = pageable.getSort().isSorted() ? pageable.getSort() : fallback;
        for (Sort.Order order : sort) {
            if (!allowed.contains(order.getProperty())) {
                String list = String.join(", ", allowed);
                throw ApiException.badRequest("INVALID_SORT", "sort must be one of " + list,
                        Map.of("allowed", list));
            }
        }
        if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by("id"));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }
}
