package com.interviewprep.library;

import org.springframework.data.jpa.domain.Specification;

/** Optional, case-insensitive "contains" filters, combined with AND. */
final class BookSpecifications {

    private BookSpecifications() {
    }

    static Specification<Book> titleContains(String title) {
        return containsIgnoreCase("title", title);
    }

    static Specification<Book> authorContains(String author) {
        return containsIgnoreCase("author", author);
    }

    private static Specification<Book> containsIgnoreCase(String field, String value) {
        if (value == null || value.isBlank()) {
            return null; // Specification.where/and ignore null -> no filter
        }
        String pattern = "%" + escapeLike(value.trim().toLowerCase()) + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get(field)), pattern, '\\');
    }

    /** Treat user-typed % and _ as literal characters, not wildcards. */
    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
