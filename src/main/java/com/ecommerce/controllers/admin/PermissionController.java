package com.ecommerce.controllers.admin;

import java.io.IOException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.RequestReader;
import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.auth.PermissionsRequestDto;
import com.ecommerce.dto.auth.UserTypePermissionsResponseDto;
import com.ecommerce.models.auth.Permission;
import com.ecommerce.services.PermissionService;
import com.ecommerce.services.serviceInterfaces.PermissionServiceInterface;

/**
 * Admin-only page (AdminFilter: MANAGE_STAFF) to choose which permissions each staff user type has.
 * Checkbox values look like "SALES_MANAGER:VIEW_DASHBOARD".
 */
@WebServlet("/admin/permissions")
public class PermissionController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(PermissionController.class.getName());
    private final PermissionServiceInterface permissionService = new PermissionService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        List<UserTypePermissionsResponseDto> staffTypes = permissionService.findStaffPermissions();
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, staffTypes);
            return;
        }
        request.setAttribute("staffTypes", staffTypes);
        request.setAttribute("permissions", Permission.values());
        request.getRequestDispatcher("/WEB-INF/views/admin/permissions.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        PermissionsRequestDto _permissionsRequestDto = RequestReader.read(request, PermissionsRequestDto.class);
        String message;
        try {
            if (_permissionsRequestDto.isReset()) {
                permissionService.resetToDefaults();
                message = "Permissions were reset to the defaults.";
            } else {
                permissionService.save(_permissionsRequestDto);
                message = "Permissions saved. They apply immediately to everyone.";
            }
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Saving permissions failed", _exception);
            Responses.failed(request, response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Permissions could not be saved. Please try again.", "/admin/permissions");
            return;
        }
        Responses.done(request, response, message, "/admin/permissions");
    }
}
