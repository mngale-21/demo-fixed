package com.amatuer3.demo.service;

import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Small dependency-free PDF writer for printable school reports. */
@Service
public class PdfReportService {
    public byte[] create(String title, List<String> lines) {
        List<String> safeLines = new ArrayList<>();
        safeLines.add(title == null ? "School report" : title);
        if (lines != null) safeLines.addAll(lines);
        List<List<String>> pages = new ArrayList<>();
        for (int i = 0; i < safeLines.size(); i += 46) {
            pages.add(safeLines.subList(i, Math.min(i + 46, safeLines.size())));
        }
        if (pages.isEmpty()) pages.add(List.of("No data"));

        int pageCount = pages.size();
        int objectCount = 3 + (pageCount * 2);
        StringBuilder pdf = new StringBuilder("%PDF-1.4\n");
        List<Integer> offsets = new ArrayList<>();
        offsets.add(0);
        appendObject(pdf, offsets, 1, "<< /Type /Catalog /Pages 2 0 R >>");
        StringBuilder kids = new StringBuilder("[");
        for (int i = 0; i < pageCount; i++) kids.append(4 + (i * 2)).append(" 0 R ");
        kids.append("]");
        appendObject(pdf, offsets, 2, "<< /Type /Pages /Kids " + kids + " /Count " + pageCount + " >>");
        appendObject(pdf, offsets, 3, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>");
        for (int i = 0; i < pageCount; i++) {
            int pageObject = 4 + (i * 2);
            int contentObject = pageObject + 1;
            appendObject(pdf, offsets, pageObject,
                    "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] " +
                    "/Resources << /Font << /F1 3 0 R >> >> /Contents " + contentObject + " 0 R >>");
            StringBuilder stream = new StringBuilder("BT\n/F1 10 Tf\n");
            int line = 0;
            for (String value : pages.get(i)) {
                String text = value == null ? "" : value;
                if (text.length() > 112) text = text.substring(0, 112);
                stream.append("1 0 0 1 42 ").append(748 - (line * 15)).append(" Tm (")
                        .append(escape(text)).append(") Tj\n");
                line++;
            }
            stream.append("ET\n");
            String streamValue = stream.toString();
            appendObject(pdf, offsets, contentObject,
                    "<< /Length " + streamValue.getBytes(StandardCharsets.ISO_8859_1).length + " >>\nstream\n" +
                    streamValue + "endstream");
        }
        int xref = pdf.length();
        pdf.append("xref\n0 ").append(objectCount + 1).append("\n0000000000 65535 f \n");
        for (int i = 1; i <= objectCount; i++) {
            pdf.append(String.format("%010d 00000 n \n", offsets.get(i)));
        }
        pdf.append("trailer\n<< /Size ").append(objectCount + 1).append(" /Root 1 0 R >>\nstartxref\n")
                .append(xref).append("\n%%EOF");
        return pdf.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    private void appendObject(StringBuilder pdf, List<Integer> offsets, int number, String body) {
        offsets.add(pdf.length());
        pdf.append(number).append(" 0 obj\n").append(body).append("\nendobj\n");
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
                .replace("\r", " ").replace("\n", " ");
    }
}
