package com.ecommerce.controllers.admin;

import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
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
import com.ecommerce.dto.auth.UserReportRowResponseDto;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.auth.UserTypeChangeRequestDto;
import com.ecommerce.services.UserService;
import com.ecommerce.services.ValidationException;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.util.CsvUtil;
import com.ecommerce.util.DateParams;

@WebServlet("/admin/reports/users")
public class UserReportController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(UserReportController.class.getName());
    private final UserService userService = new UserService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String search = request.getParameter("q");
        UserType userType = parseUserType(request.getParameter("userType"));
        LocalDate from = DateParams.parse(request.getParameter("from"));
        LocalDate to = DateParams.parse(request.getParameter("to"));

        List<UserReportRowResponseDto> rows = userService.findForReport(search, userType, DateParams.startOf(from), DateParams.endOf(to));

        if ("csv".equals(request.getParameter("format"))) {
            PrintWriter out = CsvUtil.start(response, "user-report-" + LocalDate.now() + ".csv");
            CsvUtil.row(out, List.of("User ID", "Full Name", "Email", "User Type", "Registered", "Orders", "Total Spent"));
            for (UserReportRowResponseDto _userReportRow : rows) {
                CsvUtil.row(out, List.of(_userReportRow.getId(), _userReportRow.getFullName(), _userReportRow.getEmail(),
                        _userReportRow.getUserType().getLabel(),
                        _userReportRow.getCreatedAt(), _userReportRow.getOrderCount(), _userReportRow.getTotalSpent()));
            }
            return;
        }

        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, rows);
            return;
        }
        request.setAttribute("rows", rows);
        request.setAttribute("adminTotal",
                rows.stream().filter(_userReportRow -> _userReportRow.getUserType() == UserType.ADMIN).count());
        request.setAttribute("staffTotal",
                rows.stream().filter(_userReportRow -> _userReportRow.getUserType().isStaff()).count());
        request.setAttribute("endUserTotal",
                rows.stream().filter(_userReportRow -> _userReportRow.getUserType() == UserType.END_USER).count());
        request.setAttribute("buyers",
                rows.stream().filter(_userReportRow -> _userReportRow.getOrderCount() > 0).count());
        request.setAttribute("totalSpent", rows.stream().map(UserReportRowResponseDto::getTotalSpent)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        request.setAttribute("userTypes", UserType.values());
        request.setAttribute("q", search);
        request.setAttribute("userType", userType);
        request.setAttribute("from", from);
        request.setAttribute("to", to);
        request.getRequestDispatcher("/WEB-INF/views/admin/user-report.jsp").forward(request, response);
    }

    /** Admins can switch a user between Admin and End User (but not demote themselves). */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        UserResponseDto _user = (UserResponseDto) request.getSession().getAttribute("user");
        UserTypeChangeRequestDto _userTypeChangeRequestDto = RequestReader.read(request, UserTypeChangeRequestDto.class);
        String back = _userTypeChangeRequestDto.returnQuery();
        String target = "/admin/reports/users";
        if (back != null && !back.isEmpty() && back.matches("[\\w=&%.+-]*")) {
            target += "?" + back;
        }
        try {
            userService.changeUserType(_userTypeChangeRequestDto, _user);
            Responses.done(request, response, "User #" + _userTypeChangeRequestDto.userId() + " is now "
                    + _userTypeChangeRequestDto.newUserType().getLabel() + ".", target);
        } catch (ValidationException _exception) {
            Responses.failed(request, response, HttpServletResponse.SC_BAD_REQUEST, _exception.getMessage(), target);
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Changing a user type failed", _exception);
            Responses.failed(request, response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "The user type could not be changed. Please try again.", target);
        }
    }

    private static UserType parseUserType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UserType.valueOf(value);
        } catch (IllegalArgumentException _exception) {
            return null;
        }
    }
}
