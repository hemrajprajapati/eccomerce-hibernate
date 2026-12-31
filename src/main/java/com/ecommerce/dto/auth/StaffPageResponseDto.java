package com.ecommerce.dto.auth;

import java.util.List;

/** What the staff page lists. */
public final class StaffPageResponseDto {

    private final List<UserResponseDto> staff;
    private final List<UserResponseDto> salesManagers;

    /** @param salesManagers possible supervisors; empty for users who can't assign one */
    public StaffPageResponseDto(List<UserResponseDto> staff, List<UserResponseDto> salesManagers) {
        this.staff = staff;
        this.salesManagers = salesManagers;
    }

    public List<UserResponseDto> getStaff() { return staff; }
    public List<UserResponseDto> getSalesManagers() { return salesManagers; }
}
