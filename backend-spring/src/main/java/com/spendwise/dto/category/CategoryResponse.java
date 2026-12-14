package com.spendwise.dto.category;

/** userId is null for system categories (serialized as JSON null). */
public record CategoryResponse(String id, String userId, String name, String icon, String color) {}
