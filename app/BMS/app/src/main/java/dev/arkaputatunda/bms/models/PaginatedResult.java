package dev.arkaputatunda.bms.models;

import java.util.List;

public class PaginatedResult<T> {
    private List<T> data;
    private Pagination pagination;

    public List<T> getData() {
        return data;
    }

    public Pagination getPagination() {
        return pagination;
    }

    public static class Pagination {
        private int totalItems;
        private int totalPages;
        private int currentPage;

        public int getTotalItems() {
            return totalItems;
        }

        public int getTotalPages() {
            return totalPages;
        }

        public int getCurrentPage() {
            return currentPage;
        }
    }
}
