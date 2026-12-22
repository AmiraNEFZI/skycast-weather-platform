package com.ms1.ms1.dto;

import java.util.List;

/** Result of validating one candidate city. */
public record ValidationResult(int index, boolean valid, List<String> errors) {
}
