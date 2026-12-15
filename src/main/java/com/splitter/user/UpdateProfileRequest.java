package com.splitter.user;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Every field is optional; null means "leave unchanged". */
public record UpdateProfileRequest(
        @Size(min = 1, max = 100) String name,
        @Pattern(regexp = "^[\\w.\\-]{2,256}@[a-zA-Z]{2,64}$", message = "must look like name@bank") String upiId,
        Boolean emailReminders) {
}
