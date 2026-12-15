package com.splitter.expense;

import com.splitter.common.BadRequestException;
import com.splitter.common.NotFoundException;
import com.splitter.expense.ExpenseDtos.ReceiptView;
import com.splitter.group.ExpenseAccessSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Receipt photos and PDFs, stored in Postgres.
 *
 * Why the database and not a disk or a bucket: the free hosting disk is wiped on every deploy, and a
 * bucket would mean another account and credentials. A 2 MB cap keeps this reasonable for a small app;
 * the service is the only code that touches receipt bytes, so swapping in object storage later means
 * changing this one class.
 *
 * Safety: the file type is decided from the file's own first bytes, never from the name or content type
 * the browser claims, and only JPEG, PNG, WebP and PDF are accepted (no SVG or HTML, which can carry scripts).
 */
@Service
public class ReceiptService {

    public static final long MAX_BYTES = 2L * 1024 * 1024;

    private final ExpenseRepository expenses;
    private final ReceiptRepository receipts;
    private final ReceiptDataRepository receiptData;
    private final ExpenseAccessSupport access;

    public ReceiptService(ExpenseRepository expenses, ReceiptRepository receipts,
                           ReceiptDataRepository receiptData, ExpenseAccessSupport access) {
        this.expenses = expenses;
        this.receipts = receipts;
        this.receiptData = receiptData;
        this.access = access;
    }

    public record ReceiptFile(String contentType, String filename, byte[] bytes) {
    }

    /** Only the payer or a group admin may attach a receipt, the same rule as editing the expense. */
    @Transactional
    public ReceiptView attach(Long expenseId, Long requesterId, MultipartFile file) {
        Expense expense = loadExpense(expenseId);
        access.requireEditor(expense.getGroupId(), requesterId, expense.getPaidBy());

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Choose a file to upload");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("That file is too large. Receipts can be up to 2 MB.");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Could not read the uploaded file");
        }
        String contentType = detectContentType(bytes);
        if (contentType == null) {
            throw new BadRequestException("Receipts must be a JPEG, PNG, WebP or PDF file");
        }

        // Replace in place when there is already a receipt, so the unique (one per expense) rule holds.
        Receipt receipt = receipts.findByExpenseId(expenseId).orElse(null);
        if (receipt == null) {
            receipt = receipts.save(new Receipt(expenseId, contentType, bytes.length, requesterId));
            receiptData.save(new ReceiptData(receipt.getId(), bytes));
        } else {
            receipt.replaceWith(contentType, bytes.length, requesterId);
            Long receiptId = receipt.getId();
            ReceiptData data = receiptData.findById(receiptId)
                    .orElseGet(() -> new ReceiptData(receiptId, bytes));
            data.setData(bytes);
            receiptData.save(data);
        }
        return view(receipt);
    }

    /** Any member of the group may look at a receipt. */
    @Transactional(readOnly = true)
    public ReceiptFile download(Long expenseId, Long requesterId) {
        Expense expense = loadExpense(expenseId);
        access.requireMember(expense.getGroupId(), requesterId);
        Receipt receipt = receipts.findByExpenseId(expenseId)
                .orElseThrow(() -> new NotFoundException("This expense has no receipt"));
        ReceiptData data = receiptData.findById(receipt.getId())
                .orElseThrow(() -> new NotFoundException("This expense has no receipt"));
        // The stored name is made up here from the expense id, so nothing the user typed reaches a header.
        return new ReceiptFile(receipt.getContentType(),
                "receipt-" + expenseId + "." + extensionFor(receipt.getContentType()), data.getData());
    }

    @Transactional
    public void remove(Long expenseId, Long requesterId) {
        Expense expense = loadExpense(expenseId);
        access.requireEditor(expense.getGroupId(), requesterId, expense.getPaidBy());
        Receipt receipt = receipts.findByExpenseId(expenseId)
                .orElseThrow(() -> new NotFoundException("This expense has no receipt"));
        receiptData.deleteById(receipt.getId());
        receipts.delete(receipt);
    }

    /** Returns the real type from the file's magic bytes, or null if it is not an allowed type. */
    static String detectContentType(byte[] d) {
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G'
                && d[4] == 0x0D && d[5] == 0x0A && d[6] == 0x1A && d[7] == 0x0A) {
            return "image/png";
        }
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') {
            return "image/webp";
        }
        if (d.length >= 5 && d[0] == '%' && d[1] == 'P' && d[2] == 'D' && d[3] == 'F' && d[4] == '-') {
            return "application/pdf";
        }
        return null;
    }

    static String extensionFor(String contentType) {
        return switch (contentType) {
            case "image/jpeg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            default -> "pdf";
        };
    }

    private Expense loadExpense(Long id) {
        return expenses.findById(id).orElseThrow(() -> new NotFoundException("Expense not found"));
    }

    private static ReceiptView view(Receipt r) {
        return new ReceiptView(r.getId(), r.getExpenseId(), r.getContentType(), r.getSizeBytes(), r.getCreatedAt());
    }
}
