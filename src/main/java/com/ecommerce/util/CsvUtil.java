package com.ecommerce.util;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

public final class CsvUtil {

    private CsvUtil() {
    }

    public static PrintWriter start(HttpServletResponse resp, String filename) throws IOException {
        resp.setContentType("text/csv;charset=UTF-8");
        resp.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        PrintWriter out = resp.getWriter();
        out.write('﻿'); // BOM so Excel detects UTF-8
        return out;
    }

    public static void row(PrintWriter out, List<?> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(escape(values.get(i)));
        }
        out.print(sb.append("\r\n"));
    }

    static String escape(Object value) {
        String s = value == null ? "" : value.toString();
        // Neutralise spreadsheet formula injection
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
