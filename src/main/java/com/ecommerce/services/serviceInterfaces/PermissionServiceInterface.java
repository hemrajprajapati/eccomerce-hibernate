package com.ecommerce.services.serviceInterfaces;

import java.util.List;

import com.ecommerce.dto.auth.PermissionsRequestDto;
import com.ecommerce.dto.auth.UserTypePermissionsResponseDto;
import com.ecommerce.models.auth.PermissionMatrix;

/** What each staff type may do. Keeps {@link PermissionMatrix} (the in-memory copy) in step with the database. */
public interface PermissionServiceInterface {

    /** Loads the stored permissions into PermissionMatrix; saves the defaults first if there are none. */
    void loadOrSeed();

    /** Every staff type with its current permissions. */
    List<UserTypePermissionsResponseDto> findStaffPermissions();

    /** Saves the permissions, then applies them. Unknown entries are skipped; MANAGE_STAFF can't be granted. */
    void save(PermissionsRequestDto _permissionsRequestDto);

    void resetToDefaults();
}
