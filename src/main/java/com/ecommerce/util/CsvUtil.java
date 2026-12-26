package com.ecommerce.util;

import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

import jakarta.servlet.http.HttpServletResponse;

public final class CsvUtil {

    private CsvUtil() {
    }

    public static PrintWriter start(HttpServletResponse _response, String filename) throws IOException {
        _response.setContentType("text/csv;charset=UTF-8");
        _response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        PrintWriter out = _response.getWriter();
        out.write('﻿'); // BOM so Excel detects UTF-8
        return out;
    }

    public static void row(PrintWriter out, List<?> values) {
        StringBuilder _builder = new StringBuilder();
        for (int _index = 0; _index < values.size(); _index++) {
            if (_index > 0) _builder.append(',');
            _builder.append(escape(values.get(_index)));
        }
        out.print(_builder.append("\r\n"));
    }

    static String escape(Object value) {
        String _text = value == null ? "" : value.toString();
        // Neutralise spreadsheet formula injection
        if (!_text.isEmpty() && "=+-@\t\r".indexOf(_text.charAt(0)) >= 0) {
            _text = "'" + _text;
        }
        if (_text.contains(",") || _text.contains("\"") || _text.contains("\n") || _text.contains("\r")) {
            _text = "\"" + _text.replace("\"", "\"\"") + "\"";
        }
        return _text;
    }
}
