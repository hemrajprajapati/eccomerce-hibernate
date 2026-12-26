package com.ecommerce.dao.interfaces;

import java.util.List;

import com.ecommerce.models.auth.UserTypePermission;

/** Queries on the user_type_permissions table. */
public interface PermissionDao {

    List<UserTypePermission> findAll();

    long count();

    void save(UserTypePermission row);

    void delete(UserTypePermission row);
}
