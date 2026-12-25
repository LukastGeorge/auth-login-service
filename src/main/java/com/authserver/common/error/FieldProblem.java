package com.authserver.common.error;

/** Một trường sai trong mảng {@code errors} của lỗi {@code VALIDATION_ERROR}. */
public record FieldProblem(String field, String message) {}
