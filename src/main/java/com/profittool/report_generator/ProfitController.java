package com.profittool.report_generator;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

@RestController
public class ProfitController {

    private static final String GUMROAD_PRODUCT_ID = "PqJTr65pghwUXoXFDM8UKw==";

    private boolean isLicenseValid(String licenseKey) {
        if (licenseKey == null || licenseKey.trim().isEmpty()) {
            return false;
        }
        try {
            String form = "product_id=" + URLEncoder.encode(GUMROAD_PRODUCT_ID, StandardCharsets.UTF_8)
                    + "&license_key=" + URLEncoder.encode(licenseKey.trim(), StandardCharsets.UTF_8);

            String verifyUrl = "https:api//gumroad.com" + "/v2/licenses/verify";

            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(verifyUrl))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            String body = response.body();
            return body != null && body.contains("\"success\":true") && !body.contains("\"refunded\":true");
        } catch (Exception e) {
            return false;
        }
    }

    @GetMapping("/generate-pdf")
    public ResponseEntity<byte[]> generateSinglePdf(
            @RequestParam String itemName,
            @RequestParam double revenue,
            @RequestParam double cost,
            @RequestParam(defaultValue = "US") String market) {

        try {
            String symbol = "$";
            double taxRate = 0.08;
            String marketLabel = "United States (8% Sales Tax)";

            if ("DE".equalsIgnoreCase(market)) {
                symbol = "€";
                taxRate = 0.19;
                marketLabel = "Germany (19% MwSt)";
            } else if ("UK".equalsIgnoreCase(market)) {
                symbol = "£";
                taxRate = 0.20;
                marketLabel = "United Kingdom (20% VAT)";
            }

            double grossProfit = revenue - cost;
            double taxAmount = grossProfit > 0 ? grossProfit * taxRate : 0;
            double netProfit = grossProfit - taxAmount;

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document();
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12);
            Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 12);

            document.add(new Paragraph("Profit & Tax Financial Report", titleFont));
            document.add(new Paragraph("Market Region: " + marketLabel, normalFont));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            table.addCell(new Paragraph("Item / Project Name", boldFont));
            table.addCell(new Paragraph(itemName, normalFont));
            table.addCell(new Paragraph("Total Revenue", boldFont));
            table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", revenue), normalFont));
            table.addCell(new Paragraph("Total Expenses", boldFont));
            table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", cost), normalFont));
            table.addCell(new Paragraph("Gross Profit", boldFont));
            table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", grossProfit), normalFont));
            table.addCell(new Paragraph("Estimated Tax", boldFont));
            table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", taxAmount), normalFont));
            table.addCell(new Paragraph("Net Profit", boldFont));
            table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", netProfit), boldFont));

            document.add(table);
            document.close();

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Profit_Report.pdf")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(out.toByteArray());

        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @PostMapping("/upload-csv")
    public ResponseEntity<byte[]> generateBulkCsvPdf(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "US") String market,
            @RequestParam(defaultValue = "") String licenseKey) {

        if (!isLicenseValid(licenseKey)) {
            return ResponseEntity.status(403)
                    .contentType(MediaType.TEXT_PLAIN)
                    .body("Invalid or missing Pro License Key. Get your key at https://gumroad.com".getBytes(StandardCharsets.UTF_8));
        }

        try {
            String symbol = "$";
            double taxRate = 0.08;
            String marketLabel = "United States (8% Sales Tax)";

            if ("DE".equalsIgnoreCase(market)) {
                symbol = "€";
                taxRate = 0.19;
                marketLabel = "Germany (19% MwSt)";
            } else if ("UK".equalsIgnoreCase(market)) {
                symbol = "£";
                taxRate = 0.20;
                marketLabel = "United Kingdom (20% VAT)";
            }

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Document document = new Document();
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
            Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 11);

            document.add(new Paragraph("Bulk CSV Profit & Tax Report (PRO)", titleFont));
            document.add(new Paragraph("Market Region: " + marketLabel, normalFont));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100);
            table.addCell(new Paragraph("Item", boldFont));
            table.addCell(new Paragraph("Revenue", boldFont));
            table.addCell(new Paragraph("Cost", boldFont));
            table.addCell(new Paragraph("Tax", boldFont));
            table.addCell(new Paragraph("Net Profit", boldFont));

            double totalRev = 0, totalCost = 0, totalTax = 0, totalNet = 0;

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                boolean firstLine = true;
                while ((line = reader.readLine()) != null) {
                    if (line.trim().isEmpty()) continue;
                    if (firstLine && line.toLowerCase().contains("revenue")) {
                        firstLine = false;
                        continue;
                    }
                    firstLine = false;
                    String[] parts = line.split(",");
                    if (parts.length >= 3) {
                        String name = parts[0].trim();
                        double rev = Double.parseDouble(parts[1].trim());
                        double cost = Double.parseDouble(parts[2].trim());
                        double gross = rev - cost;
                        double tax = gross > 0 ? gross * taxRate : 0;
                        double net = gross - tax;

                        totalRev += rev;
                        totalCost += cost;
                        totalTax += tax;
                        totalNet += net;

                        table.addCell(new Paragraph(name, normalFont));
                        table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", rev), normalFont));
                        table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", cost), normalFont));
                        table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", tax), normalFont));
                        table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", net), normalFont));
                    }
                }
            }

            table.addCell(new Paragraph("TOTAL", boldFont));
            table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", totalRev), boldFont));
            table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", totalCost), boldFont));
            table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", totalTax), boldFont));
            table.addCell(new Paragraph(symbol + String.format(Locale.US, "%.2f", totalNet), boldFont));

            document.add(table);
            document.close();

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=Bulk_Profit_Report.pdf")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(out.toByteArray());

        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}
