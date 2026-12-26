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
import com.ecommerce.dto.auth.StaffCreateRequestDto;
import com.ecommerce.dto.auth.StaffUpdateRequestDto;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.common.ActionRequestDto;
import com.ecommerce.services.UserService;
import com.ecommerce.services.ValidationException;
import com.ecommerce.models.auth.Permission;
import com.ecommerce.models.auth.UserType;

/**
 * Staff management at /admin/staff (AdminFilter requires MANAGE_TEAM).
 * <ul>
 *   <li>Admin (MANAGE_STAFF): sees all staff, creates any staff type, changes user types,
 *       assigns an Employee's supervisor, deactivates / reactivates anyone.</li>
 *   <li>Sales Manager (MANAGE_TEAM only): "My Team". Creates Employees only, who get them as
 *       supervisor; sees and deactivates / reactivates only their own Employees.</li>
 * </ul>
 * UserService checks all of this.
 */
@WebServlet("/admin/staff")
public class StaffController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(StaffController.class.getName());
    private static final String VIEW = "/WEB-INF/views/admin/staff.jsp";

    private final UserService userService = new UserService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        render(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        UserResponseDto _user = (UserResponseDto) request.getSession().getAttribute("user"); // refreshed by AdminFilter
        String action = RequestReader.read(request, ActionRequestDto.class).action();
        try {
            if ("create".equals(action)) {
                create(request, response, _user);
                return;
            }
            StaffUpdateRequestDto _staffUpdateRequestDto = RequestReader.read(request, StaffUpdateRequestDto.class);
            switch (action) {
                case "type" -> {
                    UserResponseDto _staffMember = userService.changeStaffType(_staffUpdateRequestDto, _user);
                    updated(request, response, _staffMember,
                            _staffMember.getFullName() + " is now " + _staffMember.getUserType().getLabel() + ".");
                }
                case "supervisor" -> {
                    UserResponseDto _staffMember = userService.changeSupervisor(_staffUpdateRequestDto, _user);
                    if (_staffMember.getSupervisorId() == null) {
                        updated(request, response, _staffMember, _staffMember.getFullName() + " has no supervisor now.");
                    } else {
                        updated(request, response, _staffMember, _staffMember.getFullName() + " now reports to "
                                + _staffMember.getSupervisorName() + ".");
                    }
                }
                case "active" -> {
                    UserResponseDto _staffMember = userService.changeActive(_staffUpdateRequestDto, _user);
                    if (_staffMember.isActive()) {
                        updated(request, response, _staffMember, _staffMember.getFullName() + " was reactivated.");
                    } else {
                        updated(request, response, _staffMember,
                                _staffMember.getFullName() + " was deactivated and can no longer sign in.");
                    }
                }
                default -> Responses.failed(request, response, HttpServletResponse.SC_BAD_REQUEST,
                        "Unknown action.", "/admin/staff");
            }
        } catch (ValidationException _exception) {
            Responses.failed(request, response, HttpServletResponse.SC_FORBIDDEN, _exception.getMessage(), "/admin/staff");
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Staff action failed", _exception);
            Responses.failed(request, response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "That change could not be saved. Please try again.", "/admin/staff");
        }
    }

    private void create(HttpServletRequest request, HttpServletResponse response, UserResponseDto _user)
            throws ServletException, IOException {
        StaffCreateRequestDto _staffCreateRequestDto = RequestReader.read(request, StaffCreateRequestDto.class);
        UserResponseDto _staffMember;
        try {
            _staffMember = userService.createStaff(_staffCreateRequestDto, _user);
        } catch (ValidationException _exception) {
            if (Responses.wantsJson(request)) {
                Responses.sendInvalid(response, HttpServletResponse.SC_BAD_REQUEST, _exception);
                return;
            }
            // Show the form again with the error and what was typed (never the password).
            request.setAttribute("error", _exception.getMessage());
            request.setAttribute("fullName", _staffCreateRequestDto.fullName());
            request.setAttribute("email", _staffCreateRequestDto.email());
            request.setAttribute("selectedType", _staffCreateRequestDto.userType());
            request.setAttribute("selectedSupervisor", _staffCreateRequestDto.supervisorId());
            render(request, response);
            return;
        }
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_CREATED, _staffMember);
            return;
        }
        String message = _staffMember.getFullName() + " was added as " + _staffMember.getUserType().getLabel();
        if (_staffMember.getSupervisorId() != null) {
            message += " (supervisor: " + _staffMember.getSupervisorName() + ")";
        }
        message += ". Share the temporary password with them securely.";
        Responses.done(request, response, message, "/admin/staff");
    }

    /** JSON clients get the changed staff member, browsers the message on the staff page. */
    private static void updated(HttpServletRequest request, HttpServletResponse response, UserResponseDto _staffMember,
                                String message) throws IOException {
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, _staffMember);
        } else {
            Responses.done(request, response, message, "/admin/staff");
        }
    }

    private void render(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        UserResponseDto _user = (UserResponseDto) request.getSession().getAttribute("user");
        boolean admin = _user.can(Permission.MANAGE_STAFF);
        List<UserResponseDto> staff;
        List<UserResponseDto> salesManagers;
        if (admin) {
            staff = userService.findStaff();
            salesManagers = userService.findSalesManagers();
        } else {
            staff = userService.findTeam(_user.getId());
            salesManagers = List.of();
        }
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, staff);
            return;
        }
        request.setAttribute("staff", staff);
        request.setAttribute("isStaffAdmin", admin);
        request.setAttribute("creatableTypes", _user.getUserType().creatableTypes());
        request.setAttribute("staffTypes", UserType.staffTypes());
        request.setAttribute("salesManagers", salesManagers);
        request.getRequestDispatcher(VIEW).forward(request, response);
    }
}
