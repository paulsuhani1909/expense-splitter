package com.splitter.user;

public record UserDto(Long id, String name, String email, String upiId, boolean emailReminders) {
    public static UserDto from(User u) {
        return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getUpiId(), u.isEmailReminders());
    }
}
