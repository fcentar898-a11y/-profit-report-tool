package com.profittool.report_generator;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class ProfitController {

    private String getSymbol(String currency) {
        if ("EUR".equals(currency)) return "€";
        if ("GBP".equals(currency)) return "£";
        return "$";
    }

    @GetMapping("/calculate")
    public String calculateProfit(
            @RequestParam(defaultValue = "My Business") String company,
            @RequestParam(defaultValue = "USD") String currency,
            @RequestParam(defaultValue = "1000") double revenue,
            @RequestParam(defaultValue = "350") double expenses,
            @RequestParam(defaultValue = "8") double taxPercent) {

        return buildReportHtml(company, currency, revenue, expenses, taxPercent, "");
    }

    @GetMapping("/sample-csv")
    public ResponseEntity<byte[]> downloadSampleCsv() {
        String csvContent = "Item,Revenue,Expenses\n" +
                            "Order #1001 - Software License,1200.00,150.00\n" +
                            "Order #1002 - Consulting Service,2500.00,400.00\n" +
                            "Order #1003 - Cloud Hosting Plan,850.00,220.00\n" +
                            "Order #1004 - Annual Subscription,1900.00,310.00\n";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=sales_sample.csv")
                .contentType(MediaType.TEXT_PLAIN)
                .body(csvContent.getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping("/upload-csv")
    public String uploadCsv(
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "My Business") String company,
            @RequestParam(defaultValue = "EUR") String currency,
            @RequestParam(defaultValue = "19") double taxPercent) {

        double totalRevenue = 0;
        double totalExpenses = 0;
        String symbol = getSymbol(currency);
        StringBuilder rowsHtml = new StringBuilder();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split("[,;]");
                if (firstLine && parts.length > 1 && parts[1].trim().matches(".*[a-zA-Z]+.*")) {
                    firstLine = false;
                    continue;
                }
                firstLine = false;
                if (parts.length >= 3) {
                    String item = parts[0].trim();
                    double rev = Double.parseDouble(parts[1].trim());
                    double exp = Double.parseDouble(parts[2].trim());
                    totalRevenue += rev;
                    totalExpenses += exp;
                    rowsHtml.append(String.format(
                        "<tr><td>%s</td><td>%s%.2f</td><td>%s%.2f</td><td><b>%s%.2f</b></td></tr>",
                        item, symbol, rev, symbol, exp, symbol, (rev - exp)
                    ));
                }
            }
        } catch (Exception e) {
            return "<h2>Error reading CSV file: " + e.getMessage() + "</h2><a href='/'>Go Back</a>";
        }

        String tableSection = "<table style='width:100%; border-collapse:collapse; margin-top:20px; font-size:13px;'>" +
                "<tr style='background:#f1f5f9; text-align:left;'><th style='padding:8px;'>Item</th><th style='padding:8px;'>Revenue</th><th style='padding:8px;'>Expenses</th><th style='padding:8px;'>Net</th></tr>" +
                rowsHtml.toString() + "</table>";

        return buildReportHtml(company, currency, totalRevenue, totalExpenses, taxPercent, tableSection);
    }

    private String buildReportHtml(String company, String currency, double revenue, double expenses, double taxPercent, String extraTable) {
        String symbol = getSymbol(currency);
        double profitBeforeTax = revenue - expenses;
        double taxAmount = profitBeforeTax > 0 ? profitBeforeTax * (taxPercent / 100) : 0;
        double netProfit = profitBeforeTax - taxAmount;
        double profitMargin = revenue > 0 ? (netProfit / revenue) * 100 : 0;

        return String.format(
            "<!DOCTYPE html>" +
            "<html lang='en'><head><meta charset='UTF-8'><title>Profit Report - %s</title>" +
            "<style>" +
            "body { font-family: Arial, sans-serif; background: #f4f6f9; display: flex; justify-content: center; padding-top: 40px; }" +
            ".report { background: white; padding: 35px; border-radius: 10px; box-shadow: 0 4px 12px rgba(0,0,0,0.1); width: 520px; }" +
            ".header { border-bottom: 2px solid #e2e8f0; padding-bottom: 12px; margin-bottom: 15px; }" +
            "h1 { margin: 0; color: #1e293b; font-size: 22px; }" +
            ".meta { color: #64748b; font-size: 13px; margin-top: 5px; }" +
            ".row { display: flex; justify-content: space-between; padding: 10px 0; border-bottom: 1px solid #f1f5f9; color: #334155; }" +
            ".total { display: flex; justify-content: space-between; padding: 15px 0; margin-top: 10px; font-size: 20px; font-weight: bold; color: #16a34a; border-top: 2px solid #cbd5e1; }" +
            "td { padding: 8px; border-bottom: 1px solid #f1f5f9; }" +
            ".buttons { display: flex; gap: 10px; margin-top: 25px; }" +
            "button, a { flex: 1; padding: 12px; text-align: center; border-radius: 6px; font-size: 14px; font-weight: bold; text-decoration: none; cursor: pointer; border: none; }" +
            ".btn-pdf { background: #2563eb; color: white; }" +
            ".btn-back { background: #e2e8f0; color: #1e293b; }" +
            "@media print { .buttons { display: none; } body { background: white; padding: 0; } .report { box-shadow: none; width: 100%%; } }" +
            "</style></head><body>" +
            "<div class='report'>" +
            "<div class='header'><h1>Financial Profit Statement</h1>" +
            "<div class='meta'><b>Client:</b> %s &nbsp;|&nbsp; <b>Date:</b> %s &nbsp;|&nbsp; <b>Currency:</b> %s</div></div>" +
            "<div class='row'><span>Total Revenue:</span><b>%s%.2f</b></div>" +
            "<div class='row'><span>Total Expenses:</span><b>-%s%.2f</b></div>" +
            "<div class='row'><span>Profit Before Tax:</span><b>%s%.2f</b></div>" +
            "<div class='row'><span>Estimated Tax (%.1f%%):</span><b>-%s%.2f</b></div>" +
            "<div class='row'><span>Net Profit Margin:</span><b>%.1f%%</b></div>" +
            "<div class='total'><span>Net Profit:</span><span>%s%.2f</span></div>" +
            "%s" +
            "<div class='buttons'>" +
            "<button class='btn-pdf' onclick='window.print()'>Save as PDF / Print</button>" +
            "<a class='btn-back' href='/'>New Calculation</a>" +
            "</div>" +
            "</div></body></html>",
            company, company, LocalDate.now(), currency,
            symbol, revenue, symbol, expenses, symbol, profitBeforeTax,
            taxPercent, symbol, taxAmount, profitMargin, symbol, netProfit, extraTable
        );
    }
}
