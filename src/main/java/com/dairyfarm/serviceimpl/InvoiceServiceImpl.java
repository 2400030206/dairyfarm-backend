package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.exception.ApiException;
import com.dairyfarm.repository.*;
import com.dairyfarm.service.*;

import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class InvoiceServiceImpl implements InvoiceService {
    @Autowired private OrderService orders;

    @Autowired private OrderWorkflow workflow;

    @Autowired private InvoiceRepository invoices;

    @Autowired private Clock clock;

    @Value("${app.invoice.font:}")
    private String fontPath;

    @Override
    public byte[] downloadInvoice(Long id) {
        Order order = workflow.lock(id);
        OrderResponse details = orders.invoiceDetails(id);
        Invoice invoice =
                invoices.findByOrder(order)
                        .orElseGet(
                                () ->
                                        invoices.save(
                                                new Invoice(
                                                        null,
                                                        order,
                                                        "INV-" + order.getOrderNumber(),
                                                        clock.instant())));
        List<String> lines = new ArrayList<>();
        lines.add("Invoice: " + invoice.getInvoiceNumber());
        lines.add("Issued: " + invoice.getIssuedAt().atZone(clock.getZone()).toLocalDate());
        lines.add("Order: " + details.getOrderNumber());
        lines.add("Customer: " + details.getCustomerName() + " / " + details.getCustomerEmail());
        lines.add("Deliver to: " + details.getDeliveryAddress());
        lines.add(
                "Delivery: "
                        + details.getExpectedDeliveryDate()
                        + "  "
                        + details.getDeliverySlot());
        lines.add("Payment: " + details.getPaymentMethod() + "  " + details.getPaymentStatus());
        lines.add("Order status: " + details.getOrderStatus());
        lines.add("");
        lines.add(
                "Items                                      Quantity x Unit price = Subtotal"
                        + " (INR)");
        for (OrderItemResponse item : details.getItems()) {
            lines.add(
                    item.getProductName()
                            + "    "
                            + item.getQuantity()
                            + " x "
                            + item.getUnitPrice().toPlainString()
                            + " = "
                            + item.getSubtotal().toPlainString());
        }
        lines.add("");
        lines.add("Discount: INR " + details.getDiscount().toPlainString());
        lines.add("Total: INR " + details.getTotalAmount().toPlainString());
        return render(lines);
    }

    private byte[] render(List<String> lines) {
        try (PDDocument pdf = new PDDocument();
                ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            PDFont font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            if (!fontPath.isBlank()) font = PDType0Font.load(pdf, new java.io.File(fontPath));
            List<String> rows = new ArrayList<>();
            for (String line : lines) wrap(rows, line, font);
            for (int start = 0; start < rows.size(); start += 39) {
                PDPage page = new PDPage(PDRectangle.A4);
                pdf.addPage(page);
                try (PDPageContentStream text = new PDPageContentStream(pdf, page)) {
                    text.beginText();
                    text.setFont(font, 20);
                    text.newLineAtOffset(45, 790);
                    text.showText("DairyFarm   /   Invoice");
                    text.setFont(font, 11);
                    for (int i = start; i < Math.min(start + 39, rows.size()); i++) {
                        text.newLineAtOffset(0, -18);
                        text.showText(rows.get(i));
                    }
                    text.endText();
                }
            }
            pdf.save(bytes);
            return bytes.toByteArray();
        } catch (IOException ex) {
            throw new ApiException(500, "Invoice could not be generated");
        }
    }

    private void wrap(List<String> rows, String line, PDFont font) throws IOException {
        StringBuilder row = new StringBuilder();
        float width = 0;
        for (int i = 0; i < line.length(); ) {
            int code = line.codePointAt(i);
            i += Character.charCount(code);
            String glyph = Character.isISOControl(code) ? " " : Character.toString(code);
            float glyphWidth;
            try {
                glyphWidth = font.getStringWidth(glyph);
            } catch (IllegalArgumentException unsupported) {
                glyph = "?";
                glyphWidth = font.getStringWidth(glyph);
            }
            if ((width + glyphWidth) * 11 / 1000 > 500) {
                rows.add(row.toString());
                row.setLength(0);
                width = 0;
            }
            row.append(glyph);
            width += glyphWidth;
        }
        rows.add(row.toString());
    }
}
