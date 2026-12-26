package com.ecommerce.repositories.interfaces;

import java.util.Map;
import java.util.Set;

import com.ecommerce.models.auth.Permission;
import com.ecommerce.models.auth.UserType;

/** The stored permissions as a map of staff type to permissions. */
public interface PermissionRepository {

    boolean isEmpty();

    /** Every staff type is a key, with an empty set if it has no permissions. */
    Map<UserType, Set<Permission>> findAll();

    /** Makes the table match the given matrix. Unchanged rows keep their created_at. MANAGE_STAFF is never stored. */
    void replaceAll(Map<UserType, Set<Permission>> matrix);
}
