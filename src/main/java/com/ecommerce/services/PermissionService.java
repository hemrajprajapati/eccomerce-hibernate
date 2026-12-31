package com.ecommerce.services;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.ecommerce.dto.auth.PermissionsRequestDto;
import com.ecommerce.dto.auth.UserTypePermissionsResponseDto;
import com.ecommerce.models.auth.Permission;
import com.ecommerce.models.auth.PermissionMatrix;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.repositories.PermissionRepository;
import com.ecommerce.repositories.interfaces.PermissionRepositoryInterface;
import com.ecommerce.services.serviceInterfaces.PermissionServiceInterface;

/** {@link PermissionServiceInterface} using the repositories. */
public class PermissionService implements PermissionServiceInterface {

    private final PermissionRepositoryInterface permissionRepository;

    public PermissionService() {
        this(new PermissionRepository());
    }

    public PermissionService(PermissionRepositoryInterface permissionRepository) {
        this.permissionRepository = permissionRepository;
    }

    @Override
    public void loadOrSeed() {
        if (permissionRepository.isEmpty()) {
            permissionRepository.replaceAll(defaults());
        }
        PermissionMatrix.replace(permissionRepository.findAll());
    }

    @Override
    public List<UserTypePermissionsResponseDto> findStaffPermissions() {
        return UserTypePermissionsResponseDto.ofStaffTypes();
    }

    @Override
    public void save(PermissionsRequestDto _permissionsRequestDto) {
        save(toMatrix(_permissionsRequestDto.grant()));
    }

    private void save(Map<UserType, Set<Permission>> matrix) {
        permissionRepository.replaceAll(matrix);
        PermissionMatrix.replace(permissionRepository.findAll());
    }

    @Override
    public void resetToDefaults() {
        save(defaults());
    }

    /** @param grants entries like "SALES_MANAGER:VIEW_DASHBOARD"; null means none */
    private static Map<UserType, Set<Permission>> toMatrix(List<String> grants) {
        Map<UserType, Set<Permission>> _permissionsByType = new EnumMap<>(UserType.class);
        for (UserType _userType : UserType.staffTypes()) {
            _permissionsByType.put(_userType, EnumSet.noneOf(Permission.class));
        }
        if (grants == null) {
            return _permissionsByType;
        }
        for (String _grant : grants) {
            int _separatorIndex = _grant.indexOf(':');
            if (_separatorIndex < 0) {
                continue;
            }
            try {
                UserType _userType = UserType.valueOf(_grant.substring(0, _separatorIndex));
                Permission _permission = Permission.valueOf(_grant.substring(_separatorIndex + 1));
                if (_userType.isStaff() && _permission != Permission.MANAGE_STAFF) {
                    _permissionsByType.get(_userType).add(_permission);
                }
            } catch (IllegalArgumentException ignored) {
                // unknown value: skip
            }
        }
        return _permissionsByType;
    }

    private static Map<UserType, Set<Permission>> defaults() {
        Map<UserType, Set<Permission>> _permissionsByType = new EnumMap<>(UserType.class);
        for (UserType _userType : UserType.staffTypes()) {
            Set<Permission> _permissions = EnumSet.noneOf(Permission.class);
            _permissions.addAll(_userType.getDefaultPermissions());
            _permissions.remove(Permission.MANAGE_STAFF); // admin only: never stored for a staff type
            _permissionsByType.put(_userType, _permissions);
        }
        return _permissionsByType;
    }
}
