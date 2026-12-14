package com.spendwise.dto.category;

/** All fields nullable — null means "leave unchanged". */
public record CategoryUpdateRequest(String name, String icon, String color) {}
