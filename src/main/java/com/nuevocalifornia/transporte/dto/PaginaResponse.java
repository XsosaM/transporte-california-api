package com.nuevocalifornia.transporte.dto;

import org.springframework.data.domain.Page;

public record PaginaResponse<T>(
        java.util.List<T> content,
        int totalPages,
        long totalElements,
        int number,
        int size) {

    public static <T> PaginaResponse<T> desde(Page<T> page) {
        return new PaginaResponse<>(
                page.getContent(),
                page.getTotalPages(),
                page.getTotalElements(),
                page.getNumber(),
                page.getSize());
    }
}
