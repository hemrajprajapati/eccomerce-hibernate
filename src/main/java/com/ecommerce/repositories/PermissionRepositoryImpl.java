package com.ecommerce.repositories;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import com.ecommerce.dao.PermissionDaoImpl;
import com.ecommerce.dao.interfaces.PermissionDao;
import com.ecommerce.models.auth.Permission;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.models.auth.UserTypePermission;
import com.ecommerce.repositories.interfaces.PermissionRepository;
import com.ecommerce.util.Transactions;

/** {@link PermissionRepository} backed by {@link PermissionDao}, which has the queries. */
public class PermissionRepositoryImpl implements PermissionRepository {

    private final PermissionDao permissionDao = new PermissionDaoImpl();

    @Override
    public boolean isEmpty() {
        return permissionDao.count() == 0;
    }

    @Override
    public Map<UserType, Set<Permission>> findAll() {
        Map<UserType, Set<Permission>> _permissionsByType = new EnumMap<>(UserType.class);
        for (UserType _userType : UserType.staffTypes()) {
            _permissionsByType.put(_userType, EnumSet.noneOf(Permission.class));
        }
        for (UserTypePermission row : permissionDao.findAll()) {
            if (_permissionsByType.containsKey(row.getUserType())) {
                _permissionsByType.get(row.getUserType()).add(row.getPermission());
            }
        }
        return _permissionsByType;
    }

    @Override
    public void replaceAll(Map<UserType, Set<Permission>> matrix) {
        Transactions.run(() -> {
            Map<UserType, Set<Permission>> stored = new EnumMap<>(UserType.class);
            for (UserTypePermission row : permissionDao.findAll()) {
                if (row.getPermission() != Permission.MANAGE_STAFF
                        && matrix.getOrDefault(row.getUserType(), Set.of()).contains(row.getPermission())) {
                    stored.computeIfAbsent(row.getUserType(), _userType -> EnumSet.noneOf(Permission.class)).add(row.getPermission());
                } else {
                    permissionDao.delete(row);
                }
            }
            for (UserType _userType : UserType.staffTypes()) {
                for (Permission _permission : matrix.getOrDefault(_userType, Set.of())) {
                    if (_permission != Permission.MANAGE_STAFF && !stored.getOrDefault(_userType, Set.of()).contains(_permission)) {
                        permissionDao.save(new UserTypePermission(_userType, _permission));
                    }
                }
            }
            return null;
        });
    }
}
